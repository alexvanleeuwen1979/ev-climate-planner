package nl.axlproductions.kiaklimaatplanner;

import static nl.axlproductions.kiaklimaatplanner.AppLanguage.t;

import android.content.Context;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.json.JSONObject;

/** Read-only presentation of cached data. Opening this panel never contacts Kia. */
final class StatusDetails {
    static void captureVehicle(Context context, JSONObject reading) {
        if (!KiaCloud.linked(context)) return;
        var p = Planner.prefs(context);
        long time = reading.optLong("time", 0);
        if (time <= 0 || time > System.currentTimeMillis() + 5_000
                || time < p.getLong("doorsMeasuredAt", 0)) return;
        Boolean climate = KiaCloud.climateActive(reading);
        if (climate != null && time >= p.getLong("climateObservedAt", 0))
            p.edit().putBoolean("climateObservedOn", climate).putLong("climateObservedAt", time).apply();
        if (reading.opt("locked") instanceof Boolean locked)
            p.edit().putBoolean("doorsLocked", locked).putLong("doorsMeasuredAt", time).apply();
    }

    static void captureLocation(Context context, JSONObject environment) {
        if (!KiaCloud.linked(context)) return;
        var p = Planner.prefs(context);
        long time = environment.optLong("locationTime", 0);
        String location = environment.optString("weatherLocation", "");
        if (time > 0 && time <= System.currentTimeMillis() + 5_000
                && time >= p.getLong("locationMeasuredAt", 0)
                && location.matches("-?\\d{1,3}\\.\\d+,-?\\d{1,3}\\.\\d+"))
            p.edit().putLong("locationMeasuredAt", time).apply();
    }

    static String freshness(Context context) {
        var p = Planner.prefs(context);
        long now = System.currentTimeMillis();
        if (!KiaCloud.linked(context)) return t(R.string.kia_account_relink);
        String battery = p.contains("battery") ? p.getInt("battery", -1) + "%" : t(R.string.status_details_unknown);
        long doorsTime = p.getLong("doorsMeasuredAt", 0);
        String doors = doorsTime <= 0 ? t(R.string.status_details_unknown)
            : t(p.getBoolean("doorsLocked", false) ? R.string.status_details_locked : R.string.status_details_unlocked);
        return t(R.string.status_details_battery) + ": " + battery + "\n"
            + measured(p.getLong("batteryTime", 0), now)
            + "\n\n" + t(R.string.status_details_doors) + ": " + doors + "\n" + measured(doorsTime, now)
            + "\n\n" + t(R.string.status_details_location) + "\n" + measured(p.getLong("locationMeasuredAt", 0), now)
            + "\n\n" + t(R.string.status_details_cached);
    }

    static String measured(long time, long now) {
        if (time <= 0 || time > now + 5_000) return t(R.string.status_details_unknown);
        long ageMinutes = Math.max(0, now - time) / Schedule.MINUTE;
        String stamp = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", AppLanguage.locale())
            .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(time));
        return stamp + " · " + String.format(AppLanguage.locale(), t(R.string.status_details_age), ageMinutes);
    }

    static String latestStart(Context context) {
        try {
            var record = new JSONObject(Planner.prefs(context).getString("latestStartOutcome", "{}"));
            long time = record.optLong("time", 0);
            if (time <= 0) return latestHistory(context);
            var kind = StartLedger.Kind.valueOf(record.getString("kind"));
            String result = switch (kind) {
                case CONFIRMED -> t(R.string.status_details_start_confirmed);
                case FAILED -> t(R.string.status_details_start_failed);
                case SKIPPED -> t(R.string.status_details_start_skipped);
            };
            String cause = record.optString("cause", "");
            if (!cause.isEmpty()) result += "\n" + StartLedger.Cause.valueOf(cause).label();
            return result + "\n\n" + measured(time, System.currentTimeMillis());
        } catch (Exception ignored) {
            return latestHistory(context);
        }
    }

    private static String latestHistory(Context context) {
        // Older versions already recorded typed causes. Never infer a cause from free text.
        try {
            var history = new org.json.JSONArray(Planner.prefs(context).getString("history", "[]"));
            JSONObject latest = null;
            for (int i = 0; i < history.length(); i++) {
                var item = history.optJSONObject(i);
                if (item == null || item.optString("cause").isEmpty()) continue;
                try { StartLedger.Cause.valueOf(item.getString("cause")); }
                catch (Exception unknown) { continue; }
                if (latest == null || item.optLong("time") > latest.optLong("time")) latest = item;
            }
            if (latest != null) return t(R.string.status_details_last_reason) + "\n"
                + StartLedger.Cause.valueOf(latest.getString("cause")).label()
                + "\n\n" + measured(latest.optLong("time"), System.currentTimeMillis());
        } catch (Exception ignored) {}
        return t(R.string.status_details_no_result);
    }

    private StatusDetails() {}
}
