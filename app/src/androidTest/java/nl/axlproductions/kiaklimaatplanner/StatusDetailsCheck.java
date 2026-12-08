package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;
import android.os.Build;
import org.json.JSONObject;

final class StatusDetailsCheck {
    static void run(Context context) throws Exception {
        if (!Build.PRODUCT.contains("sdk_gphone")) throw new AssertionError("Emulator only");
        var p = Planner.prefs(context);
        p.edit().clear().putString("kiaModel", "TEST").commit();
        long now = System.currentTimeMillis();
        StatusDetails.captureVehicle(context, new JSONObject().put("time", now).put("locked", true));
        if (!p.getBoolean("doorsLocked", false) || p.getLong("doorsMeasuredAt", 0) != now)
            throw new AssertionError("Actual door sample not recorded");
        StatusDetails.captureVehicle(context, new JSONObject().put("time", now - 60_000).put("locked", false));
        StatusDetails.captureVehicle(context, new JSONObject().put("time", now + 60_000).put("locked", false));
        StatusDetails.captureVehicle(context, new JSONObject().put("time", now).put("locked", JSONObject.NULL));
        if (!p.getBoolean("doorsLocked", false) || p.getLong("doorsMeasuredAt", 0) != now)
            throw new AssertionError("Older, future or unknown sample replaced door status");
        StatusDetails.captureLocation(context, new JSONObject().put("locationTime", now)
            .put("weatherLocation", "52.123456,4.123456"));
        if (p.getLong("locationMeasuredAt", 0) != now) throw new AssertionError("Location timestamp missing");
        if (StatusDetails.freshness(context).contains("52.123456")) throw new AssertionError("Coordinates leaked");
        if (p.contains("lastDashboardKiaRequest")) throw new AssertionError("Freshness requested network refresh");
        StartLedger.record(context, now, StartLedger.Kind.FAILED, StartLedger.Cause.NETWORK);
        if (!StatusDetails.latestStart(context).contains(StartLedger.Cause.NETWORK.label()))
            throw new AssertionError("Typed failure reason missing");
        StartLedger.record(context, now + 1, StartLedger.Kind.CONFIRMED, null);
        if (StatusDetails.latestStart(context).contains(StartLedger.Cause.NETWORK.label()))
            throw new AssertionError("Old failure shown after success");
        StartLedger.record(context, now + 2, StartLedger.Kind.SKIPPED, StartLedger.Cause.USER);
        StartLedger.removeUserSkip(context, now + 2);
        if (p.contains("latestStartOutcome")) throw new AssertionError("Undone skip remains latest outcome");
        p.edit().clear().commit();
    }
}
