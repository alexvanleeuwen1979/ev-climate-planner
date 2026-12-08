package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;

final class ReadinessChecks {
    static void run(Context context) {
        var prefs = Planner.prefs(context);
        prefs.edit().clear().commit();
        long now = System.currentTimeMillis();
        for (int i = 0; i < 3; i++) {
            long sent = now - (3 - i) * 4 * Schedule.MINUTE;
            prefs.edit().putLong("lastStart", sent).putInt("pendingDuration", 15)
                .putLong("unconfirmedHold", sent + 120000).commit();
            if (!Planner.confirmStart(context, sent, sent + 40000, false)) throw new AssertionError("Confirmation rejected");
            if (Planner.confirmStart(context, sent, sent + 40000, false)) throw new AssertionError("Duplicate confirmed");
            if (prefs.getLong("cycleEnd", 0) != sent + 40000 + 15 * Schedule.MINUTE)
                throw new AssertionError("Timer does not start at confirmation");
            if (i < 2 && DepartureReadiness.lead(prefs) != 0) throw new AssertionError("Learned too early");
        }
        if (prefs.getInt("latencySamples", 0) != 3 || DepartureReadiness.lead(prefs) != 40000)
            throw new AssertionError("Delay estimate incorrect or duplicate counted");
        DepartureReadiness.confirmed(context, now, now - 1);
        DepartureReadiness.confirmed(context, now, now + 6 * Schedule.MINUTE);
        if (prefs.getInt("latencySamples", 0) != 3) throw new AssertionError("Invalid delays learned");
        long start = now + 10 * Schedule.MINUTE, end = start + 45 * Schedule.MINUTE;
        prefs.edit().putLong("onceStart", start).putLong("onceEnd", end).putBoolean("onceReady", true).commit();
        var first = new Schedule.Slot(start, start, end);
        if (Planner.scheduledCommandTime(context, first) != start - 40000)
            throw new AssertionError("Ready-by start not advanced");
        var second = new Schedule.Slot(start + Schedule.INTERVAL, start, end);
        if (Planner.scheduledCommandTime(context, second) != second.time())
            throw new AssertionError("Continuation advanced");
        if (!Planner.stillCurrent(context, first) || Schedule.cycleCount(start, end) != 3)
            throw new AssertionError("Early start invalidated window or cycle count");
        prefs.edit().putBoolean("onceReady", false).commit();
        if (Planner.scheduledCommandTime(context, first) != start) throw new AssertionError("Normal start advanced");
        prefs.edit().putBoolean("onceReady", true).putBoolean("learnStartLatency", false).commit();
        if (Planner.scheduledCommandTime(context, first) != start) throw new AssertionError("Disabled learning applied");
        prefs.edit().putBoolean("learnStartLatency", true).putLong("latencyAverage", 999999).commit();
        if (DepartureReadiness.lead(prefs) != 120000) throw new AssertionError("Lead not bounded");
        prefs.edit().putLong("handled", start).commit();
        if (Planner.scheduledCommandTime(context, first) != start) throw new AssertionError("Handled start advanced");
        prefs.edit().remove("handled").commit();
        DepartureReadiness.schedule(context, first, now + Schedule.MINUTE);
        if (prefs.getLong("readinessCheckedSession", 0) != start)
            throw new AssertionError("Local preflight missing");
        String history = prefs.getString("history", "[]");
        DepartureReadiness.schedule(context, first, now + Schedule.MINUTE);
        if (!history.equals(prefs.getString("history", "[]"))) throw new AssertionError("Repeated preflight warning");
        prefs.edit().clear().commit();
        Planner.schedule(context);
    }
    private ReadinessChecks() {}
}
