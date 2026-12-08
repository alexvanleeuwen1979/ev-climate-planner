package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;
import com.chaquo.python.Python;
import org.json.JSONObject;

final class BatteryGuardCheck {
    static void run(Context context) throws Exception {
        var prefs = Planner.prefs(context);
        KiaCloud.module(context);
        var py = Python.getInstance().getBuiltins();
        var scope = py.callAttr("dict");
        try {
            py.callAttr("exec", """
                import kia_mobile, json, time, requests
                original_request = requests.sessions.Session.request
                def forbidden(*args, **kwargs):
                    raise AssertionError('No real network allowed')
                requests.sessions.Session.request = forbidden
                calls = []
                value = 20
                stale = False
                plugged = False
                fail = False
                kia_mobile.prepare_start = lambda s: (None, None, s)
                def battery(prepared, force):
                    calls.append('force' if force else 'cached')
                    if fail: raise RuntimeError('No internet')
                    return json.dumps({'percentage':value,'plugged':plugged,'climate':False,
                        'time':int(time.time()*1000)-(600000 if stale else 0)})
                kia_mobile.battery = battery
                kia_mobile.climate_environment = lambda p: '{}'
                kia_mobile.start = lambda *a: calls.append('start') or 'mock-action'
                kia_mobile.result = lambda *a: 'FAILED'
                """, scope);
            prefs.edit().clear().putString("kiaModel", "Test").putInt("minimumUnpluggedBattery", 25)
                .putBoolean("notifyStartFailure", false).commit();
            KiaSessionStore.save(context, "test-only");
            py.callAttr("exec", """
                from threading import Event
                entered, release = Event(), Event()
                def slow_battery(*args):
                    entered.set()
                    assert release.wait(10)
                    raise RuntimeError('No internet')
                kia_mobile.battery = slow_battery
                """, scope);
            var inFlight = KiaCloud.WORKER.submit(() -> KiaCloud.start(context, null, true));
            try {
                if (!scope.callAttr("__getitem__", "entered").callAttr("wait", 5).toBoolean()
                        || prefs.getLong("startCheckAt", 0) <= 0 || Planner.cycleEnd(context) != 0)
                    throw new AssertionError("Battery-check stage must be visible without starting a timer");
            } finally { scope.callAttr("__getitem__", "release").callAttr("set"); }
            inFlight.get(10, java.util.concurrent.TimeUnit.SECONDS);
            if (prefs.contains("startCheckAt")) throw new AssertionError("Failed check left progress active");
            py.callAttr("exec", "kia_mobile.battery = battery", scope);
            for (String scenario : new String[]{"low", "equal", "stale", "missing", "network", "safe"}) {
                prefs.edit().clear().putString("kiaModel", "Test").putInt("minimumUnpluggedBattery", 25)
                    .putBoolean("notifyStartFailure", false).commit();
                KiaSessionStore.save(context, "test-only");
                py.callAttr("exec", "calls.clear(); value=40; stale=False; fail=False\n" + switch (scenario) {
                    case "low" -> "value=20";
                    case "equal" -> "value=25";
                    case "stale" -> "stale=True";
                    case "missing" -> "value=None";
                    case "network" -> "fail=True";
                    default -> "pass";
                }, scope);
                KiaCloud.start(context, null, true);
                String calls = scope.callAttr("__getitem__", "calls").toString();
                String expected = scenario.equals("safe") ? "['force', 'start']" : "['force']";
                if (!calls.equals(expected) || Planner.cycleEnd(context) != 0 || prefs.contains("startCheckAt"))
                    throw new AssertionError(scenario + ": " + calls);
            }
            long now = System.currentTimeMillis();
            JSONObject sample = new JSONObject().put("time", now).put("percentage", 20).put("plugged", true);
            if (ClimateRules.batteryGuard(prefs, sample, now) != null) throw new AssertionError("Plugged exception lost");
            sample.remove("plugged");
            if (ClimateRules.batteryGuard(prefs, sample, now) != ClimateRules.Reason.BATTERY_UNKNOWN)
                throw new AssertionError("Unknown plug status allowed");
            prefs.edit().clear().putString("kiaModel", "Test").commit();
            py.callAttr("exec", "calls.clear(); fail=False; value=40; stale=False", scope);
            KiaCloud.refreshDashboard(context, false);
            KiaCloud.refreshDashboard(context, true);
            if (prefs.contains("batteryFetchAt")) throw new AssertionError("Refresh progress did not finish");
            if (!scope.callAttr("__getitem__", "calls").toString().equals("['cached', 'force']"))
                throw new AssertionError("Cached read blocked forced refresh");
            long sent = prefs.getLong("lastManualKiaRequest", 0);
            if (KiaCloud.refreshDashboard(context, true) == null || prefs.getLong("lastManualKiaRequest", 0) != sent)
                throw new AssertionError("Repeated tap shifted refresh deadline");
            prefs.edit().putLong("lastManualKiaRequest", now - 61_000).commit();
            KiaCloud.refreshDashboard(context, true);
            if (!scope.callAttr("__getitem__", "calls").toString().equals("['cached', 'force', 'force']"))
                throw new AssertionError("Refresh did not resume after minute");
        } finally {
            py.callAttr("exec", "requests.sessions.Session.request=original_request\nimport importlib\nimportlib.reload(kia_mobile)", scope);
            prefs.edit().clear().commit(); KiaSessionStore.clear(context);
            Planner.schedule(context); VehicleWatch.schedule(context);
        }
    }
}
