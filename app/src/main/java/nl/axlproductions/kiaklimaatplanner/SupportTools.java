package nl.axlproductions.kiaklimaatplanner;

import static nl.axlproductions.kiaklimaatplanner.AppLanguage.t;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Optional support tools. No Kia requests and no automatic diagnostic uploads. */
final class SupportTools {
    private static final String REPOSITORY = "https://github.com/alexvanleeuwen1979/ev-climate-planner";
    private static final String LATEST = REPOSITORY + "/releases/latest";
    private static final java.util.concurrent.ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean CHECKING = new AtomicBoolean();

    record Release(String version, String notes, String page, String apk) {}

    static void checkForUpdates(Activity activity) {
        if (!CHECKING.compareAndSet(false, true)) return;
        Toast.makeText(activity, t(R.string.support_checking), Toast.LENGTH_SHORT).show();
        WORKER.execute(() -> {
            try {
                Release release = fetchRelease();
                String installed = version(activity);
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    boolean newer = isNewer(release.version(), installed);
                    String message = String.format(AppLanguage.locale(), t(R.string.support_versions), installed, release.version())
                        + "\n\n" + (newer ? t(R.string.support_new_available) : t(R.string.support_up_to_date))
                        + "\n\n" + release.notes();
                    var dialog = new AlertDialog.Builder(activity).setTitle(t(R.string.support_updates)).setMessage(message)
                        .setNegativeButton(t(R.string.close), null)
                        .setNeutralButton(t(R.string.support_release_notes), (d, w) -> open(activity, release.page()));
                    if (newer && !release.apk().isEmpty()) dialog.setPositiveButton(t(R.string.support_download),
                        (d, w) -> open(activity, release.apk()));
                    dialog.show();
                });
            } catch (Exception error) {
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    new AlertDialog.Builder(activity).setTitle(t(R.string.support_updates))
                        .setMessage(t(R.string.support_update_failed)).setNegativeButton(t(R.string.close), null)
                        .setPositiveButton(t(R.string.support_release_notes), (d, w) -> open(activity, LATEST)).show();
                });
            } finally {
                CHECKING.set(false);
            }
        });
    }

    private static void open(Activity activity, String url) {
        try { activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (android.content.ActivityNotFoundException ignored) {
            Toast.makeText(activity, t(R.string.support_browser_missing), Toast.LENGTH_LONG).show();
        }
    }

    private static Release fetchRelease() throws Exception {
        var connection = (HttpURLConnection) new URL("https://api.github.com/repos/alexvanleeuwen1979/ev-climate-planner/releases/latest").openConnection();
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(10_000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("User-Agent", "EV-Climate-Planner-Update-Check");
        try {
            if (connection.getResponseCode() != 200) throw new java.io.IOException("Release unavailable");
            try (var input = connection.getInputStream(); var output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                for (int count; (count = input.read(buffer)) != -1;) {
                    if (output.size() + count > 512_000) throw new java.io.IOException("Response too large");
                    output.write(buffer, 0, count);
                }
                return parseRelease(new JSONObject(output.toString(StandardCharsets.UTF_8.name())));
            }
        } finally { connection.disconnect(); }
    }

    static Release parseRelease(JSONObject value) throws JSONException {
        String version = value.getString("tag_name");
        if (!version.matches("v?[0-9]+(?:\\.[0-9]+){1,3}")) throw new JSONException("Unexpected version");
        if (value.optBoolean("draft") || value.optBoolean("prerelease")) throw new JSONException("Not a stable release");
        String page = value.optString("html_url");
        if (!page.equals(REPOSITORY + "/releases/tag/" + version)) throw new JSONException("Unexpected release URL");
        String apk = "";
        JSONArray assets = value.optJSONArray("assets");
        if (assets != null) for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null || !"EV-Climate-Planner.apk".equals(asset.optString("name"))) continue;
            String candidate = asset.optString("browser_download_url");
            if (candidate.equals(REPOSITORY + "/releases/download/" + version + "/EV-Climate-Planner.apk")) apk = candidate;
        }
        String notes = value.optString("body", "");
        if (notes.length() > 16_000) notes = notes.substring(0, 16_000) + "…";
        return new Release(version, notes, page, apk);
    }

    static boolean isNewer(String offered, String installed) {
        if (!offered.matches("v?[0-9]+(?:\\.[0-9]+){1,3}") || !installed.matches("v?[0-9]+(?:\\.[0-9]+){1,3}")) return false;
        String[] left = offered.replaceFirst("^v", "").split("\\.");
        String[] right = installed.replaceFirst("^v", "").split("\\.");
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            java.math.BigInteger a = new java.math.BigInteger(i < left.length ? left[i] : "0");
            java.math.BigInteger b = new java.math.BigInteger(i < right.length ? right[i] : "0");
            int comparison = a.compareTo(b);
            if (comparison != 0) return comparison > 0;
        }
        return false;
    }

    static String version(Context context) {
        try { return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException ignored) { return "unknown"; }
    }

    /** Strict allowlist: never serialize arbitrary preference keys, log text, profile names or account data. */
    static String diagnosticReport(Context context) throws JSONException {
        var p = Planner.prefs(context);
        long now = System.currentTimeMillis();
        var settings = new JSONObject()
            .put("weeklyEnabled", p.getBoolean("enabled", false))
            .put("notifyExtension", p.getBoolean("notifyExtension", true))
            .put("notifyWindowEnd", p.getBoolean("notifyWindowEnd", true))
            .put("skipMild", p.getBoolean("skipMild", false))
            .put("seasonalProfile", p.getBoolean("seasonalProfile", false))
            .put("temperatureC", Planner.temperatureHalves(p) / 2.0)
            .put("heatingOptions", Planner.defaultHeat(p))
            .put("minimumUnpluggedBattery", Math.max(0, Math.min(100, p.getInt("minimumUnpluggedBattery", 0))))
            .put("exactAlarmsAllowed", Planner.hasAlarmAccess(context))
            .put("notificationsAllowed", WindowAlerts.permitted(context));
        var state = new JSONObject()
            .put("confirmedCycles", p.getInt("activeConfirmedCycles", 0))
            .put("batteryAgeMinutes", ageMinutes(now, p.getLong("batteryTime", 0)))
            .put("vehicleStatusAgeMinutes", ageMinutes(now, p.getLong("lastClimateSample", 0)));
        JSONArray history;
        try { history = new JSONArray(p.getString("history", "[]")); }
        catch (JSONException ignored) { history = new JSONArray(); }
        var recent = new JSONArray();
        var sessions = new LinkedHashSet<Long>();
        for (int i = 0; i < history.length(); i++) {
            JSONObject item = history.optJSONObject(i);
            if (item == null || item.optLong("time") < now - Planner.HISTORY_AGE || item.optLong("time") > now) continue;
            recent.put(item);
            sessions.add(item.optLong("session"));
        }
        var windows = new JSONArray();
        for (long session : sessions) windows.put(new JSONObject(StartLedger.safeExport(context, recent, session)));
        return new JSONObject().put("format", "EV Climate Planner diagnostic").put("schemaVersion", 1)
            .put("appVersion", version(context)).put("androidApi", Build.VERSION.SDK_INT)
            .put("generatedAt", now).put("settings", settings).put("state", state).put("windows", windows).toString(2);
    }

    private static long ageMinutes(long now, long time) { return time <= 0 ? -1 : Math.max(0, now - time) / Schedule.MINUTE; }

    private SupportTools() {}
}
