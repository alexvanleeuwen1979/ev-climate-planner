package nl.axlproductions.kiaklimaatplanner;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.chaquo.python.Python;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.ZoneId;
import org.json.JSONArray;
import org.json.JSONObject;

/** Emulator-only fixtures for screenshots of the real native UI with explicitly synthetic data. */
final class CockpitUiCheck {
    static void run(Instrumentation test, Context context) throws Exception {
        if (!Build.PRODUCT.contains("sdk_gphone")) throw new AssertionError("Emulator screenshots only");
        AppLanguage.select(context, 1);
        var p = Planner.prefs(context);
        p.edit().clear().commit();
        context.getSharedPreferences("climate_energy", Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("start_ledger", Context.MODE_PRIVATE).edit().clear().commit();
        KiaSessionStore.save(context, "screenshot-fixture-not-a-real-account");
        KiaCloud.module(context);
        var builtins = Python.getInstance().getBuiltins();
        var scope = builtins.callAttr("dict");
        // Both HTTP transport and control calls are blocked. Only these in-memory observations exist.
        builtins.callAttr("exec", """
            import json, time, kia_mobile, requests
            def prohibited(*args, **kwargs):
                raise AssertionError('Network/control forbidden during screenshot fixture')
            original_request = requests.sessions.Session.request
            requests.sessions.Session.request = prohibited
            kia_mobile.prepare_start = lambda session: (None, None, session)
            kia_mobile.start = prohibited
            kia_mobile.stop = prohibited
            kia_mobile.result = prohibited
            kia_mobile.vehicle_in_use = lambda prepared: False
            active_climate = True
            def snapshot(*args):
                return json.dumps({'percentage':64,'time':int(time.time()*1000),
                    'climate':active_climate,'locked':True,'inUse':False,'plugged':True})
            kia_mobile.battery = snapshot
            kia_mobile.cached_climate = snapshot
            kia_mobile.force_climate_snapshot = snapshot
            kia_mobile.observed_heating = lambda prepared: json.dumps({'time':int(time.time()*1000),
                'windshield':True,'wheel':True,'rear':True,'mirrors':True})
            kia_mobile.climate_environment = lambda prepared: json.dumps({'time':int(time.time()*1000),
                'outside':4,'target':22})
            """, scope);
        MainActivity activity = null;
        try {
            long now = System.currentTimeMillis();
            long start = now - 12 * Schedule.MINUTE, end = start + 45 * Schedule.MINUTE;
            var energy = EnergyHistory.open(context);
            energy.getWritableDatabase().delete("battery", null, null);
            energy.getWritableDatabase().delete("cycle_day", null, null);
            long midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            for (int i = 0; i <= 8; i++) energy.battery(midnight + (now - midnight) * i / 8, 72 - i, now);
            energy.cycle(new JSONObject().put("start", now - 2 * Schedule.INTERVAL)
                .put("elapsed", Schedule.INTERVAL).put("estimate", 0.35), ZoneId.systemDefault());
            var history = new JSONArray().put(new JSONObject().put("time", start).put("session", start)
                .put("end", end).put("confirmed", true).put("message", "Kia confirmed climate start (demo data)."));
            var edit = p.edit().putString("kiaModel", "Demo e-Niro").putBoolean("askedAlerts", true)
                .putBoolean("enabled", false).putInt("days", 127).putBoolean("notifyPreflight", false)
                .putBoolean("notifyExtension", false).putBoolean("notifyWindowEnd", false)
                .putInt("temperatureHalves", 44).putInt("manualTemperature", 44)
                .putLong("manualFirst", start).putLong("manualStart", start).putLong("manualEnd", end)
                .putLong("activeSession", start).putLong("activeEnd", end).putLong("activeRunEnd", end)
                .putLong("monitoringStart", start).putLong("lastStart", start).putLong("confirmedStart", start)
                .putLong("cycleEnd", start + Schedule.INTERVAL).putInt("activeConfirmedCycles", 1)
                .putLong("handled", start).putLong("lastClimateSample", now).putBoolean("observedClimateOn", true)
                .putLong("lastDashboardKiaRequest", now).putInt("battery", 64).putLong("batteryTime", now)
                .putFloat("climateLastOutdoor", 4).putLong("climateLastOutdoorTime", now)
                .putFloat("climateOutside", 4).putLong("climateEnvironmentTime", now)
                .putFloat("climateVehicleTarget", 22).putBoolean(ClimateIndicator.WEATHER_ENABLED, false)
                .putBoolean("heatWheel", true).putBoolean("heatMirrors", true).putBoolean("heatWindshield", true)
                .putString("history", history.toString());
            for (int day = 0; day < 7; day++) {
                edit.putBoolean("dayEnabled" + day, day < 5);
                for (int slot = 0; slot < 2; slot++) edit.putBoolean("slotEnabled" + day + "_" + slot, true)
                    .putInt("start" + day + "_" + slot, slot == 0 ? 450 : 1050)
                    .putInt("duration" + day + "_" + slot, 45);
            }
            edit.commit();
            activity = (MainActivity)test.startActivitySync(new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            MainActivity screen = activity;
            test.runOnMainSync(() -> LaunchIntro.removeFrom((FrameLayout)field(screen, "root")));
            settle(test);
            test.runOnMainSync(() -> {
                if (!((View)field(screen, "stopButton")).isShown()) throw new AssertionError("Stop missing from running dashboard");
                if (((TextView)field(screen, "windowClock")).getText().length() == 0) throw new AssertionError("Window clock missing");
                if (((TextView)field(screen, "cycleClock")).getText().length() == 0) throw new AssertionError("Cycle clock missing");
                if (((Object[])field(screen, "tabs")).length != 4) throw new AssertionError("Navigation lost a section");
            });
            if (Schedule.cycleCount(p.getLong("activeSession", 0), p.getLong("activeEnd", 0)) != 3)
                throw new AssertionError("Screenshot fixture must contain exactly three cycles");
            capture(test, context, "cockpit-dashboard");
            int activeGaugeHeight = ((View)field(screen, "gauge")).getHeight();
            test.runOnMainSync(() -> {
                ((View)field(screen, "modeOnce")).performClick();
                invoke(screen, "refresh");
                if (!((View)field(screen, "onceButton")).isShown() || ((View)field(screen, "manualButton")).isShown()
                        || !((View)field(screen, "stopButton")).isShown())
                    throw new AssertionError("One-time mode lost its action or running stop control");
                ((View)field(screen, "modeWeek")).performClick();
                invoke(screen, "refresh");
                if (!((View)field(screen, "weeklyAction")).isShown()) throw new AssertionError("Weekly mode lacks action");
                ((View)field(screen, "modeManual")).performClick();
            });
            builtins.callAttr("exec", "active_climate = False", scope);
            var clear = p.edit().putBoolean("enabled", false).putBoolean("observedClimateOn", false);
            for (String key : new String[]{"manualFirst", "manualStart", "manualEnd", "activeSession", "activeEnd", "activeRunEnd",
                    "activeConfirmedCycles", "monitoringStart", "cycleEnd", "lastStart", "confirmedStart", "handled",
                    "externalClimateSeen", "externalClimateChecked", "monitoredContinuation", "observedOffFor", "status"}) clear.remove(key);
            clear.commit();
            p.edit().putLong("onceStart", now + 60 * Schedule.MINUTE)
                .putLong("onceEnd", now + 105 * Schedule.MINUTE).commit();
            test.runOnMainSync(() -> { invoke(screen, "refresh"); invoke(screen, "refreshWindows"); invoke(screen, "showSection", 0); });
            settle(test);
            if (((View)field(screen, "gauge")).getHeight() >= activeGaugeHeight)
                throw new AssertionError("Idle instrument did not become compact");
            capture(test, context, "cockpit-idle");
            test.runOnMainSync(() -> {
                if (!((View)field(screen, "skipNext")).isShown()) throw new AssertionError("Future one-time start has no skip action");
                if (((TextView)field(screen, "latestActivity")).getText().length() == 0)
                    throw new AssertionError("Latest activity missing");
                ((View)field(screen, "skipNext")).performClick();
            });
            settle(test);
            test.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
            settle(test);
            if (p.getLong("onceStart", 0) != now + 60 * Schedule.MINUTE)
                throw new AssertionError("Cancelling skip changed the appointment");
            p.edit().putLong("startCheckAt", System.currentTimeMillis()).commit();
            test.runOnMainSync(() -> invoke(screen, "refresh"));
            settle(test);
            test.runOnMainSync(() -> {
                if (!((TextView)field(screen, "liveStep")).getText().toString().contains(AppLanguage.t(R.string.cockpit_checking_battery))
                        || ((View)field(screen, "clocks")).isShown())
                    throw new AssertionError("Checking stage must be visible without countdown");
            });
            capture(test, context, "cockpit-checking");
            p.edit().remove("startCheckAt").putLong("confirmationDeadline", System.currentTimeMillis() + 60_000).commit();
            test.runOnMainSync(() -> invoke(screen, "refresh"));
            settle(test);
            if (((View)field(screen, "clocks")).isShown()) throw new AssertionError("Waiting for Kia showed a countdown");
            capture(test, context, "cockpit-waiting");
            p.edit().remove("confirmationDeadline").commit();
            test.runOnMainSync(() -> invoke(screen, "planOnce"));
            settle(test);
            test.runOnMainSync(() -> {
                invoke(screen, "refresh");
                if (!((View)field(screen, "modeOnce")).isSelected()
                        || ((View)field(screen, "modeManual")).isSelected())
                    throw new AssertionError("One-time selection must remain highlighted after refresh");
            });
            capture(test, context, "cockpit-once");
            test.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
            settle(test);
            p.edit().putBoolean("enabled", true).commit();
            test.runOnMainSync(() -> { ((android.widget.Switch)field(screen, "enabled")).setChecked(true); invoke(screen, "refreshWindows"); invoke(screen, "showSection", 1); });
            settle(test);
            int selected = (int)field(screen, "selectedDay");
            test.runOnMainSync(() -> {
                var selectors = (android.widget.Button[])field(screen, "daySelectors");
                selectors[(selected + 1) % 7].performClick();
                if ((int)field(screen, "selectedDay") != (selected + 1) % 7) throw new AssertionError("Day selector failed");
                selectors[selected].performClick();
            });
            settle(test);
            capture(test, context, "cockpit-weekly");
            test.runOnMainSync(()->{
                ((android.widget.Switch)field(screen,"enabled")).setChecked(false);
                invoke(screen,"refreshWindows");
                var selectors=(android.widget.Button[])field(screen,"daySelectors");
                if(Build.VERSION.SDK_INT>=30 && !selectors[selected].getStateDescription().toString().contains(AppLanguage.t(R.string.audit_paused_slots)))
                    throw new AssertionError("Configured paused day has no accessible paused state");
            });
            settle(test);capture(test,context,"cockpit-weekly-paused");
            test.runOnMainSync(()->((android.widget.Switch)field(screen,"enabled")).setChecked(true));
            test.runOnMainSync(() -> ((android.widget.Button[][])field(screen, "windowButtons"))[selected][0].performClick());
            settle(test);
            capture(test,context,"cockpit-slot-editor");
            test.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
            settle(test);
            test.runOnMainSync(() -> {
                var day = ((android.widget.LinearLayout[])field(screen, "dayCards"))[selected];
                View delete = findDescription(day, AppLanguage.t(R.string.delete_time_slot) + " 1");
                if (delete == null || !delete.hasOnClickListeners()) throw new AssertionError("Delete action missing");
                delete.performClick();
            });
            settle(test);
            test.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
            settle(test);
            if (p.getInt("duration" + selected + "_0", 0) != 45) throw new AssertionError("Cancelled editor or deletion changed schedule");
            test.runOnMainSync(() -> invoke(screen, "showSection", 2));
            settle(test);
            capture(test, context, "cockpit-settings");
            test.runOnMainSync(() -> {
                View settings = ((android.widget.LinearLayout[])field(screen, "sections"))[2];
                assertAccordion(screen, settings, R.string.climate_profiles, R.string.manage_profiles);
                assertAccordion(screen, settings, R.string.standard_heating, R.string.steering_wheel_heating);
                assertAccordion(screen, settings, R.string.notifications, R.string.watch_test_setting);
            });
            test.runOnMainSync(() -> invoke(screen, "showSection", 3));
            settle(test);
            capture(test, context, "cockpit-insight");
            test.runOnMainSync(() -> {
                try {
                    var constructor = LaunchIntro.class.getDeclaredConstructor(Context.class);
                    constructor.setAccessible(true);
                    var intro = constructor.newInstance(screen);
                    ((FrameLayout)field(screen, "root")).addView(intro, new FrameLayout.LayoutParams(-1, -1));
                } catch (Exception error) { throw new RuntimeException(error); }
            });
            settle(test);
            capture(test, context, "cockpit-intro");
            test.runOnMainSync(() -> LaunchIntro.removeFrom((FrameLayout)field(screen, "root")));
        } finally {
            if (activity != null) { MainActivity screen = activity; test.runOnMainSync(screen::finish); }
            KiaCloud.WORKER.submit(() -> {}).get(10, java.util.concurrent.TimeUnit.SECONDS);
            p.edit().clear().commit(); KiaSessionStore.clear(context); Planner.schedule(context); VehicleWatch.schedule(context);
            builtins.callAttr("exec", "requests.sessions.Session.request = original_request\nimport importlib\nimportlib.reload(kia_mobile)", scope);
        }
    }

    private static void settle(Instrumentation test) { test.waitForIdleSync(); SystemClock.sleep(650); }
    private static Object field(Object owner, String name) {
        try { Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (Exception error) { throw new RuntimeException(error); }
    }
    private static void assertAccordion(MainActivity screen, View parent, int heading, int child) {
        View button = findText(parent, AppLanguage.t(heading) + "  ›", true);
        if (button == null) throw new AssertionError("Missing settings heading " + AppLanguage.t(heading));
        button.performClick();
        var bodies = (java.util.Map<?, ?>)field(screen, "settingsBodies");
        View control = findText((View)bodies.get(AppLanguage.t(heading)), AppLanguage.t(child), false);
        if (control == null || !control.isShown()) throw new AssertionError("Hidden settings control " + AppLanguage.t(child));
        button.performClick();
        if (control.isShown()) throw new AssertionError("Accordion failed to close");
    }
    private static View findText(View view, String text, boolean exact) {
        if (view instanceof TextView label && (exact ? label.getText().toString().equals(text) : label.getText().toString().contains(text))) return view;
        if (view instanceof android.view.ViewGroup group) for (int i = 0; i < group.getChildCount(); i++) {
            View match = findText(group.getChildAt(i), text, exact); if (match != null) return match;
        }
        return null;
    }
    private static View findDescription(View view, String text) {
        if (text.contentEquals(view.getContentDescription() == null ? "" : view.getContentDescription())) return view;
        if (view instanceof android.view.ViewGroup group) for (int i = 0; i < group.getChildCount(); i++) {
            View match = findDescription(group.getChildAt(i), text); if (match != null) return match;
        }
        return null;
    }
    private static void invoke(MainActivity activity, String name) {
        try { Method method = MainActivity.class.getDeclaredMethod(name); method.setAccessible(true); method.invoke(activity); }
        catch (Exception error) { throw new RuntimeException(error); }
    }
    private static void invoke(MainActivity activity, String name, int argument) {
        try { Method method = MainActivity.class.getDeclaredMethod(name, int.class); method.setAccessible(true); method.invoke(activity, argument); }
        catch (Exception error) { throw new RuntimeException(error); }
    }
    private static void capture(Instrumentation test, Context context, String name) throws Exception {
        Bitmap shot = test.getUiAutomation().takeScreenshot();
        if (shot == null) throw new AssertionError("Screenshot unavailable");
        try (var out = new FileOutputStream(new File(context.getExternalFilesDir(null), name + ".png"))) {
            if (!shot.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new AssertionError("Screenshot not saved");
        } finally { shot.recycle(); }
    }
    private CockpitUiCheck() { }
}
