package nl.axlproductions.kiaklimaatplanner;

import static nl.axlproductions.kiaklimaatplanner.AppLanguage.t;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import java.util.ArrayList;

/** Local readiness checks only. This class never calls Kia or wakes the vehicle. */
final class DepartureReadiness {
    private static final String ACTION = "nl.axlproductions.kiaklimaatplanner.PREFLIGHT";
    private static final int ID = 78;
    private static final long MAX_LEAD = 2 * Schedule.MINUTE;

    static String summary(Context context) {
        var problems = new ArrayList<String>();
        if (!KiaCloud.linked(context) || KiaCloud.needsLink(context)
                || !context.getSharedPreferences("kia_session", Context.MODE_PRIVATE).contains("sealed"))
            problems.add(t(R.string.readiness_account));
        if (!online(context)) problems.add(t(R.string.readiness_network));
        if (!Planner.hasAlarmAccess(context)) problems.add(t(R.string.readiness_alarms));
        if (!WindowAlerts.permitted(context)) problems.add(t(R.string.readiness_notifications));
        return problems.isEmpty() ? t(R.string.readiness_ok) : String.join("\n", problems);
    }

    static boolean online(Context context) {
        var manager = context.getSystemService(ConnectivityManager.class);
        var capabilities = manager == null ? null : manager.getNetworkCapabilities(manager.getActiveNetwork());
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    static void schedule(Context context, Schedule.Slot slot, long commandDue) {
        var manager = context.getSystemService(AlarmManager.class);
        var intent = new Intent(context, Planner.class).setAction(ACTION);
        var old = PendingIntent.getBroadcast(context, ID, intent,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
        if (old != null) manager.cancel(old);
        var prefs = Planner.prefs(context);
        if (!prefs.getBoolean("notifyPreflight", true) || slot == null || slot.time() != slot.session()
                || slot.time() <= prefs.getLong("handled", 0) || commandDue <= System.currentTimeMillis()
                || prefs.getLong("readinessCheckedSession", 0) == slot.session()) return;
        long due = commandDue - 5 * Schedule.MINUTE;
        if (due <= System.currentTimeMillis()) {
            check(context, slot);
            return;
        }
        intent.putExtra("time", slot.time()).putExtra("session", slot.session()).putExtra("end", slot.end());
        var pending = PendingIntent.getBroadcast(context, ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // Inexact permission-free fallback also works when exact-alarm permission is missing.
        try {
            if (Planner.hasAlarmAccess(context)) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pending);
            else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pending);
        } catch (SecurityException ignored) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pending);
        }
    }

    static boolean receive(Context context, Intent intent) {
        if (!ACTION.equals(intent.getAction())) return false;
        var slot = new Schedule.Slot(intent.getLongExtra("time", 0), intent.getLongExtra("session", 0),
            intent.getLongExtra("end", 0));
        if (slot.time() > System.currentTimeMillis() && Planner.stillCurrent(context, slot)) check(context, slot);
        return true;
    }

    private static synchronized void check(Context context, Schedule.Slot slot) {
        var prefs = Planner.prefs(context);
        if (!prefs.getBoolean("notifyPreflight", true)
                || prefs.getLong("readinessCheckedSession", 0) == slot.session()) return;
        prefs.edit().putLong("readinessCheckedSession", slot.session()).apply();
        String message = summary(context);
        if (message.equals(t(R.string.readiness_ok))) return;
        Planner.note(context, t(R.string.readiness_title) + ": " + message, slot.session(), slot.end(), false);
        if (!prefs.getBoolean("quietAlerts", false)) WindowAlerts.show(context, ID, t(R.string.readiness_title), message);
    }

    static synchronized void confirmed(Context context, long sentAt, long confirmedAt) {
        var prefs = Planner.prefs(context);
        long sample = confirmedAt - sentAt;
        if (!prefs.getBoolean("learnStartLatency", true) || sentAt <= 0 || sample < 0 || sample > 5 * Schedule.MINUTE
                || sentAt <= prefs.getLong("latencyLastSample", 0)) return;
        int count = Math.max(0, prefs.getInt("latencySamples", 0));
        long previous = prefs.getLong("latencyAverage", 0);
        long bounded = Math.min(MAX_LEAD, sample);
        long average = count == 0 ? bounded : (previous * Math.min(count, 9) + bounded) / (Math.min(count, 9) + 1);
        prefs.edit().putLong("latencyLastSample", sentAt).putLong("latencyAverage", average)
            .putInt("latencySamples", Math.min(10000, count + 1)).apply();
    }

    static long lead(SharedPreferences prefs) {
        return prefs.getBoolean("learnStartLatency", true) && prefs.getInt("latencySamples", 0) >= 3
            ? Math.max(0, Math.min(MAX_LEAD, prefs.getLong("latencyAverage", 0))) : 0;
    }

    static String latencySummary(Context context) {
        var prefs = Planner.prefs(context);
        return String.format(AppLanguage.locale(), t(R.string.readiness_latency_detail),
            (lead(prefs) + 500) / 1000, prefs.getInt("latencySamples", 0));
    }

    private DepartureReadiness() {}
}
