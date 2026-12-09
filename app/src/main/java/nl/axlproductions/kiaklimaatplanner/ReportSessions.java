package nl.axlproductions.kiaklimaatplanner;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** Durable, local reporting metadata. Failures must never influence climate control. */
final class ReportSessions {
    static void create(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS cycle_meta (cycle INTEGER PRIMARY KEY, session INTEGER NOT NULL DEFAULT 0, context TEXT NOT NULL DEFAULT '{}')");
        db.execSQL("CREATE INDEX IF NOT EXISTS cycle_meta_session ON cycle_meta(session)");
        db.execSQL("CREATE TABLE IF NOT EXISTS report_session (id INTEGER PRIMARY KEY, planned_start INTEGER NOT NULL DEFAULT 0, planned_end INTEGER NOT NULL DEFAULT 0, first_confirmed INTEGER NOT NULL DEFAULT 0, last_end INTEGER NOT NULL DEFAULT 0, outcome TEXT NOT NULL DEFAULT 'UNKNOWN', reason TEXT NOT NULL DEFAULT '', context TEXT NOT NULL DEFAULT '{}', has_plan INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS report_event (session INTEGER NOT NULL, time INTEGER NOT NULL, kind TEXT NOT NULL, reason TEXT NOT NULL DEFAULT '', PRIMARY KEY(session,time,kind))");
        db.execSQL("CREATE TABLE IF NOT EXISTS battery_context (time INTEGER PRIMARY KEY, context TEXT NOT NULL DEFAULT '{}')");
    }

    static void planned(Context context, long session, long start, long end, JSONObject metadata) {
        if (session <= 0 || start <= 0 || end <= start) return;
        safely(context, db -> {
            ensure(db, session);
            JSONObject combined = readContext(db, "report_session", "id", session);
            // Session context describes its first recorded setup; each cycle retains later changes.
            mergeMissing(combined, clean(metadata));
            ContentValues values = new ContentValues();
            values.put("context", combined.toString());
            values.put("has_plan", 1);
            db.update("report_session", values, "id=?", args(session));
            db.execSQL("UPDATE report_session SET planned_start=CASE WHEN planned_start=0 OR planned_start>? THEN ? ELSE planned_start END, planned_end=MAX(planned_end,?) WHERE id=?",
                new Object[]{start, start, end, session});
        });
    }

    static void confirmed(Context context, long session, long at) {
        if (session <= 0 || at <= 0) return;
        safely(context, db -> {
            ensure(db, session);
            db.execSQL("UPDATE report_session SET first_confirmed=CASE WHEN first_confirmed=0 OR first_confirmed>? THEN ? ELSE first_confirmed END, outcome=CASE WHEN last_end=0 OR last_end<? THEN 'RUNNING' ELSE outcome END, last_end=CASE WHEN last_end<? THEN 0 ELSE last_end END WHERE id=?",
                new Object[]{at, at, at, at, session});
            insertEvent(db, session, at, "CONFIRMED", "");
        });
    }

    static void finished(Context context, long session, long at, String outcome, String reason) {
        if (session <= 0 || at <= 0) return;
        safely(context, db -> {
            ensure(db, session);
            ContentValues values = new ContentValues();
            values.put("last_end", at);
            values.put("outcome", code(outcome));
            values.put("reason", code(reason));
            db.update("report_session", values, "id=? AND last_end<=?", new String[]{Long.toString(session), Long.toString(at)});
            insertEvent(db, session, at, "END_" + code(outcome), code(reason));
        });
    }

    static void event(Context context, long session, long at, String kind, String reason) {
        if (session <= 0 || at <= 0) return;
        safely(context, db -> { ensure(db, session); insertEvent(db, session, at, code(kind), code(reason)); });
    }

    private static void insertEvent(SQLiteDatabase db, long session, long at, String kind, String reason) {
        ContentValues values = new ContentValues();
        values.put("session", session); values.put("time", at); values.put("kind", kind); values.put("reason", reason);
        db.insertWithOnConflict("report_event", null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    static void cycleContext(SQLiteDatabase db, JSONObject entry) {
        long cycle = entry.optLong("start"), session = entry.optLong("session");
        if (cycle <= 0) return;
        JSONObject merged = readContext(db, "cycle_meta", "cycle", cycle);
        // Original estimate methodology is immutable; only enrich absent metadata during migration.
        mergeMissing(merged, clean(entry));
        ContentValues values = new ContentValues();
        values.put("cycle", cycle); values.put("session", Math.max(0, session)); values.put("context", merged.toString());
        try (var old = db.rawQuery("SELECT session FROM cycle_meta WHERE cycle=?", args(cycle))) {
            if (old.moveToFirst() && old.getLong(0) > 0) values.put("session", old.getLong(0));
        }
        db.insertWithOnConflict("cycle_meta", null, values, SQLiteDatabase.CONFLICT_REPLACE);
        if (session > 0) {
            ensure(db, session);
            JSONObject sessionContext = readContext(db, "report_session", "id", session);
            mergeMissing(sessionContext, clean(entry));
            ContentValues sessionValues = new ContentValues(); sessionValues.put("context", sessionContext.toString());
            db.update("report_session", sessionValues, "id=?", args(session));
            // A ClimateEnergy record begins only after vehicle confirmation, but its plan may be unknown.
            db.execSQL("UPDATE report_session SET first_confirmed=CASE WHEN first_confirmed=0 OR first_confirmed>? THEN ? ELSE first_confirmed END WHERE id=?", new Object[]{cycle, cycle, session});
            insertEvent(db, session, cycle, "CONFIRMED", "");
        }
    }

    static void batteryContext(SQLiteDatabase db, JSONObject reading) {
        long time = reading.optLong("time");
        if (time <= 0) return;
        // Only attach context to an accepted reading, never create a second unsanitized telemetry log.
        try (var row = db.rawQuery("SELECT 1 FROM battery WHERE time=?", args(time))) { if (!row.moveToFirst()) return; }
        var values = new ContentValues(); values.put("time", time); values.put("context", clean(reading).toString());
        db.insertWithOnConflict("battery_context", null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    static List<EnergyHistory.Session> list(EnergyHistory store, LocalDate first, LocalDate until, ZoneId zone) {
        if (!first.isBefore(until)) return List.of();
        var result = new ArrayList<EnergyHistory.Session>();
        long from = first.atStartOfDay(zone).toInstant().toEpochMilli();
        long end = until.atStartOfDay(zone).toInstant().toEpochMilli();
        var db = store.getReadableDatabase();
        String sums = "SELECT m.session AS sid,SUM(d.energy) AS energy,SUM(d.duration) AS duration,COUNT(DISTINCT d.cycle) AS cycles FROM cycle_day d JOIN cycle_meta m ON m.cycle=d.cycle WHERE d.day>=? AND d.day<? AND m.session>0 GROUP BY m.session";
        String sql = "SELECT s.id,s.planned_start,s.planned_end,s.first_confirmed,s.last_end,s.outcome,s.reason,s.context,s.has_plan,COALESCE(a.energy,0),COALESCE(a.duration,0),COALESCE(a.cycles,0),(SELECT COUNT(*) FROM report_event e WHERE e.session=s.id AND e.kind='CONFIRMED') FROM report_session s LEFT JOIN (" + sums + ") a ON a.sid=s.id WHERE a.sid IS NOT NULL OR (COALESCE(NULLIF(s.planned_start,0),NULLIF(s.first_confirmed,0),s.id)<CAST(? AS INTEGER) AND MAX(s.planned_end,s.last_end,s.first_confirmed+1,s.id+1)>CAST(? AS INTEGER)) ORDER BY COALESCE(NULLIF(s.planned_start,0),NULLIF(s.first_confirmed,0),s.id) DESC";
        try (var rows = db.rawQuery(sql, new String[]{first.toString(), until.toString(), Long.toString(end), Long.toString(from)})) {
            while (rows.moveToNext()) result.add(new EnergyHistory.Session(rows.getLong(0), rows.getLong(1), rows.getLong(2), rows.getLong(3), rows.getLong(4), rows.getDouble(9), rows.getLong(10), rows.getInt(11), rows.getInt(12), rows.getString(5), rows.getString(6), json(rows.getString(7)), rows.getInt(8) == 0));
        }
        // Preserve old cycles without inventing their session membership or planned duration.
        try (var rows = db.rawQuery("SELECT d.cycle,MIN(d.begin),MAX(d.end),SUM(d.energy),SUM(d.duration),m.context FROM cycle_day d LEFT JOIN cycle_meta m ON m.cycle=d.cycle WHERE d.day>=? AND d.day<? AND COALESCE(m.session,0)=0 GROUP BY d.cycle ORDER BY d.cycle DESC", new String[]{first.toString(), until.toString()})) {
            while (rows.moveToNext()) result.add(new EnergyHistory.Session(rows.getLong(0), 0, 0, rows.getLong(1), rows.getLong(2), rows.getDouble(3), rows.getLong(4), 1, 0, "LEGACY", "", json(rows.getString(5)), true));
        }
        result.sort((a,b) -> Long.compare(Math.max(b.id(), b.plannedStart()), Math.max(a.id(), a.plannedStart())));
        return result;
    }

    private static void ensure(SQLiteDatabase db, long session) {
        var values = new ContentValues(); values.put("id", session);
        db.insertWithOnConflict("report_session", null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }
    private static JSONObject readContext(SQLiteDatabase db, String table, String key, long id) {
        try (var row = db.rawQuery("SELECT context FROM " + table + " WHERE " + key + "=?", args(id))) {
            return row.moveToFirst() ? json(row.getString(0)) : new JSONObject();
        }
    }
    static JSONObject json(String raw) {
        try { return raw == null ? new JSONObject() : new JSONObject(raw); }
        catch (org.json.JSONException ignored) { return new JSONObject(); }
    }
    private static JSONObject clean(JSONObject source) {
        var clean = new JSONObject();
        if (source == null) return clean;
        JSONObject nested = source.optJSONObject("context");
        if (nested != null) merge(clean, clean(nested));
        for (String key : new String[]{"vehicleKey", "source", "profile", "estimateMethod", "reason", "quality"}) {
            Object value = source.opt(key);
            if (value instanceof String text && !text.trim().isEmpty()) put(clean, key, text.substring(0, Math.min(160, text.length())));
        }
        for (String key : new String[]{"targetTemperature", "outsideTemperature", "capacityKwh", "power", "before", "after", "temperature", "heat", "profileId", "batteryChangeKwh", "calibrationDuration", "measuredAt", "odometer"}) {
            Object value = source.opt(key);
            if (value instanceof Number number && Double.isFinite(number.doubleValue())) put(clean, key, value);
        }
        for (String key : new String[]{"plugged", "charging", "ignition", "inUse", "learned", "eligible", "capacityConfirmed"}) {
            Object value = source.opt(key); if (value instanceof Boolean) put(clean, key, value);
        }
        return clean;
    }
    private static void merge(JSONObject target, JSONObject source) { source.keys().forEachRemaining(key -> put(target,key,source.opt(key))); }
    private static void mergeMissing(JSONObject target, JSONObject source) { source.keys().forEachRemaining(key -> { if (!target.has(key)) put(target,key,source.opt(key)); }); }
    private static void put(JSONObject target,String key,Object value) { try { target.put(key,value); } catch(org.json.JSONException ignored) {} }
    private static String code(String value) { return value != null && value.matches("[A-Z0-9_]{1,60}") ? value : "UNKNOWN"; }
    private static String[] args(long value) { return new String[]{Long.toString(value)}; }
    private interface Write { void run(SQLiteDatabase db); }
    private static void safely(Context context, Write write) {
        try {
            var db = EnergyHistory.open(context).getWritableDatabase();
            db.beginTransaction();
            try { write.run(db); db.setTransactionSuccessful(); } finally { db.endTransaction(); }
        } catch (android.database.sqlite.SQLiteException ignored) { /* Reporting cannot block a command. */ }
    }
    private ReportSessions() {}
}
