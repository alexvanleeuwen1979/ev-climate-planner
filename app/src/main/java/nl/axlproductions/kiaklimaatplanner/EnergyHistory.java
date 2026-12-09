package nl.axlproductions.kiaklimaatplanner;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

final class EnergyHistory extends SQLiteOpenHelper {
    private static EnergyHistory instance;

    record Point(long time, double value) {}
    record Day(LocalDate date, double energy, long duration) {}
    record Cycle(long start, long end, double energy, long duration) {}
    record Session(long id, long plannedStart, long plannedEnd, long firstConfirmed, long lastEnd,
                   double energy, long duration, int cycles, int confirmations, String outcome,
                   String reason, JSONObject context, boolean legacy) {}
    record Quality(int recordedCycles, int learnedCycles, int provisionalCycles, int unknownCycles) {}
    record Totals(double energy, long duration, int cycles, int activeDays) {}

    Totals totals(long from, long until) {
        until = Math.min(until, System.currentTimeMillis());
        if (from >= until) return new Totals(0, 0, 0, 0);
        double energy = 0;
        long duration = 0;
        var cycles = new java.util.HashSet<Long>();
        var days = new java.util.HashSet<String>();
        try (var rows = getReadableDatabase().rawQuery(
                "SELECT cycle,day,begin,end,energy,duration FROM cycle_day WHERE begin<? AND end>?",
                new String[]{Long.toString(until), Long.toString(from)})) {
            while (rows.moveToNext()) {
                long begin = rows.getLong(2), end = rows.getLong(3);
                long intersection = Math.min(end, until) - Math.max(begin, from);
                if (intersection <= 0 || end <= begin) continue;
                energy += rows.getDouble(4) * intersection / (end - begin);
                duration += Math.round(rows.getLong(5) * (double) intersection / (end - begin));
                cycles.add(rows.getLong(0)); days.add(rows.getString(1));
            }
        }
        return new Totals(energy, duration, cycles.size(), days.size());
    }


    List<Session> sessions(LocalDate first, LocalDate end) {
        return ReportSessions.list(this, first, end, ZoneId.systemDefault());
    }

    Quality quality(LocalDate first, LocalDate end) {
        int total = 0, learned = 0, provisional = 0;
        try (var rows = getReadableDatabase().rawQuery(
                "SELECT DISTINCT d.cycle, m.context FROM cycle_day d LEFT JOIN cycle_meta m ON m.cycle=d.cycle WHERE d.day>=? AND d.day<?",
                new String[]{first.toString(), end.toString()})) {
            while (rows.moveToNext()) {
                total++;
                JSONObject data = ReportSessions.json(rows.getString(1));
                if (data.has("learned")) { if (data.optBoolean("learned")) learned++; else provisional++; }
            }
        }
        return new Quality(total, learned, provisional, total - learned - provisional);
    }

    List<Cycle> cycles(LocalDate first, LocalDate end) {
        var result = new ArrayList<Cycle>();
        try (var rows = getReadableDatabase().rawQuery(
                "SELECT MIN(begin), MAX(end), SUM(energy), SUM(duration) FROM cycle_day WHERE day >= ? AND day < ? GROUP BY cycle ORDER BY MIN(begin)",
                new String[]{first.toString(), end.toString()})) {
            while (rows.moveToNext()) result.add(new Cycle(rows.getLong(0), rows.getLong(1), rows.getDouble(2), rows.getLong(3)));
        }
        return result;
    }

    private EnergyHistory(Context context) {
        super(context, "climate_history.db", null, 2);
    }

    static synchronized EnergyHistory open(Context context) {
        if (instance == null) instance = new EnergyHistory(context.getApplicationContext());
        return instance;
    }

    @Override public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE battery (time INTEGER PRIMARY KEY, percentage REAL NOT NULL)");
        database.execSQL("CREATE TABLE cycle_day (cycle INTEGER NOT NULL, day TEXT NOT NULL, begin INTEGER NOT NULL, "
            + "end INTEGER NOT NULL, energy REAL NOT NULL, duration INTEGER NOT NULL, PRIMARY KEY(cycle, day))");
        database.execSQL("CREATE INDEX cycle_day_date ON cycle_day(day, begin)");
        ReportSessions.create(database);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) ReportSessions.create(db);
    }

    static void captureBattery(Context context, JSONObject reading) {
        try {
            var store = open(context);
            store.battery(reading.optLong("time"), reading.optDouble("percentage"), System.currentTimeMillis());
            ReportSessions.batteryContext(store.getWritableDatabase(), reading);
        } catch (android.database.sqlite.SQLiteException ignored) {
            // History is independent of reading the vehicle status.
        }
    }

    static void captureCycle(Context context, JSONObject entry) {
        try {
            open(context).cycle(entry, ZoneId.systemDefault());
        } catch (android.database.sqlite.SQLiteException ignored) {
            // The cycle stays available in the existing per-cycle log for a later import.
            Planner.prefs(context).edit().putBoolean("energyHistoryImported", false).apply();
        }
    }

    void battery(long time, double percentage, long now) {
        if (time <= 0 || time > now + 5_000 || !Double.isFinite(percentage) || percentage < 0 || percentage > 100) return;
        var values = new ContentValues();
        values.put("time", time);
        values.put("percentage", percentage);
        getWritableDatabase().insertWithOnConflict("battery", null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    void cycle(JSONObject data, ZoneId zone) {
        long start = data.optLong("start");
        long duration = data.optLong("elapsed");
        double kwh = data.optDouble("estimate");
        if (start <= 0 || duration <= 0 || duration > Schedule.INTERVAL + Schedule.MINUTE || !Double.isFinite(kwh) || kwh < 0) return;
        var database = getWritableDatabase();
        database.beginTransaction();
        try {
            ReportSessions.cycleContext(database, data);
            try (var known = database.rawQuery("SELECT 1 FROM cycle_day WHERE cycle = ? LIMIT 1",
                    new String[]{Long.toString(start)})) {
                if (known.moveToFirst()) {
                    database.setTransactionSuccessful();
                    return;
                }
            }
            long end = start + duration;
            for (long cursor = start; cursor < end;) {
                LocalDate day = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate();
                long afterMidnight = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
                long cut = Math.min(end, afterMidnight);
                var values = new ContentValues();
                values.put("cycle", start);
                values.put("day", day.toString());
                values.put("begin", cursor);
                values.put("end", cut);
                values.put("energy", kwh * (cut - cursor) / duration);
                values.put("duration", cut - cursor);
                database.insertOrThrow("cycle_day", null, values);
                cursor = cut;
            }
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
    }

    void inherit(Context context) {
        var prefs = Planner.prefs(context);
        battery(prefs.getLong("batteryTime", 0), prefs.getInt("battery", -1), System.currentTimeMillis());
        if (prefs.getBoolean("energyHistoryImported", false) && prefs.getBoolean("energyContextImportedV2", false)) return;
        var records = ClimateEnergy.log(context);
        var zone = ZoneId.systemDefault();
        for (int index = 0; index < records.length(); index++) {
            var current = records.optJSONObject(index);
            if (current != null) cycle(current, zone);
        }
        prefs.edit().putBoolean("energyHistoryImported", true).putBoolean("energyContextImportedV2", true).apply();
    }

    List<Point> batteryChart(LocalDate day, ZoneId zone) {
        return batteryChart(day, day.plusDays(1), zone);
    }

    List<Point> batteryChart(LocalDate first, LocalDate until, ZoneId zone) {
        var points = new ArrayList<Point>();
        long start = first.atStartOfDay(zone).toInstant().toEpochMilli();
        long end = until.atStartOfDay(zone).toInstant().toEpochMilli();
        try (var cursor = getReadableDatabase().rawQuery(
                "SELECT time, percentage FROM battery WHERE time >= ? AND time < ? ORDER BY time",
                new String[]{Long.toString(start), Long.toString(end)})) {
            while (cursor.moveToNext()) points.add(new Point(cursor.getLong(0), cursor.getDouble(1)));
        }
        return points;
    }

    List<Point> cumulativeChart(LocalDate day, ZoneId zone, long now) {
        var points = new ArrayList<Point>();
        long from = day.atStartOfDay(zone).toInstant().toEpochMilli();
        long until = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        points.add(new Point(from, 0));
        double total = 0;
        try (var cursor = getReadableDatabase().rawQuery(
                "SELECT begin, end, energy FROM cycle_day WHERE day = ? ORDER BY begin",
                new String[]{day.toString()})) {
            while (cursor.moveToNext()) {
                points.add(new Point(cursor.getLong(0), total));
                total += cursor.getDouble(2);
                points.add(new Point(cursor.getLong(1), total));
            }
        }
        points.add(new Point(Math.max(points.get(points.size() - 1).time(), Math.min(now, until)), total));
        return points;
    }

    List<Day> days(LocalDate first, LocalDate end) {
        var days = new ArrayList<Day>();
        try (var cursor = getReadableDatabase().rawQuery(
                "SELECT day, SUM(energy), SUM(duration) FROM cycle_day WHERE day >= ? AND day < ? GROUP BY day ORDER BY day",
                new String[]{first.toString(), end.toString()})) {
            boolean hasRecord = cursor.moveToFirst();
            for (LocalDate date = first; date.isBefore(end); date = date.plusDays(1)) {
                if (hasRecord && date.toString().equals(cursor.getString(0))) {
                    days.add(new Day(date, cursor.getDouble(1), cursor.getLong(2)));
                    hasRecord = cursor.moveToNext();
                } else {
                    days.add(new Day(date, 0, 0));
                }
            }
        }
        return days;
    }
}
