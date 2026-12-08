package nl.axlproductions.kiaklimaatplanner;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

final class WatchChecks {
    static void run(Context context) throws Exception {
        var p = Planner.prefs(context);
        p.edit().clear().commit();
        long now = System.currentTimeMillis();
        long start = now - 40 * Schedule.MINUTE, end = start + 45 * Schedule.MINUTE;
        p.edit().putLong("activeSession", start).putLong("activeEnd", end)
            .putLong("activeRunEnd", end).putLong("cycleEnd", end)
            .putLong("confirmedStart", now - 10 * Schedule.MINUTE).putLong("lastStart", now - 10 * Schedule.MINUTE)
            .putInt("activeConfirmedCycles", 3).putLong("manualFirst", start).putLong("manualEnd", end).commit();
        var manager = context.getSystemService(NotificationManager.class);
        ExtensionReminder.schedule(context);
        android.os.SystemClock.sleep(300);
        var control = java.util.Arrays.stream(manager.getActiveNotifications()).filter(n -> n.getId() == 75).findFirst();
        if (control.isEmpty() || control.get().getNotification().actions.length != 1)
            throw new AssertionError("Missing stop control");
        ExtensionReminder.test(context);
        android.os.SystemClock.sleep(300);
        var test = java.util.Arrays.stream(manager.getActiveNotifications()).filter(n -> n.getId() == 76).findFirst().orElseThrow();
        if (test.getNotification().actions.length != 3) throw new AssertionError("Missing test extension actions");
        String token = p.getString("watchTestToken", "");
        ExtensionReminder.receive(context, new Intent().setAction("nl.axlproductions.kiaklimaatplanner.WATCH_TEST").putExtra("token", token));
        if (p.getLong("activeEnd", 0) != end || p.getLong("lastStart", 0) != now - 10 * Schedule.MINUTE || p.contains("watchStopPending"))
            throw new AssertionError("Test changed climate session");
        if (p.contains("watchTestToken")) throw new AssertionError("Test action not consumed");
        ExtensionReminder.receive(context, new Intent().setAction("nl.axlproductions.kiaklimaatplanner.WATCH_STOP").putExtra("token", "expired"));
        if (Planner.manuallyStopped(p) || p.contains("watchStopPending")) throw new AssertionError("Stale stop accepted");
        String realToken = start + "/" + end + "/" + end;
        var extend = new Intent().setAction("nl.axlproductions.kiaklimaatplanner.EXTEND_WINDOW").putExtra("token", realToken).putExtra("minutes", 15);
        ExtensionReminder.receive(context, extend);
        if (p.getLong("activeEnd", 0) != end + Schedule.INTERVAL) throw new AssertionError("Extension not applied");
        ExtensionReminder.receive(context, extend);
        if (p.getLong("activeEnd", 0) != end + Schedule.INTERVAL) throw new AssertionError("Duplicate extension accepted");
        android.os.SystemClock.sleep(300);
        if (java.util.Arrays.stream(manager.getActiveNotifications()).noneMatch(n -> n.getId() == 77)) throw new AssertionError("Missing extension feedback");
        p.edit().putBoolean("watchStopPending", true).commit();
        ExtensionReminder.stopResult(context, false);
        if (p.contains("watchStopPending")) throw new AssertionError("Failure pending retained");
        p.edit().putBoolean("watchStopPending", true).commit();
        Planner.confirmStop(context);
        if (p.contains("watchStopPending") || p.contains("cycleEnd")) throw new AssertionError("Confirmed stop not processed");
        manager.cancelAll(); p.edit().clear().commit(); Planner.schedule(context);
    }
}
