package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class SupportToolsCheck {
    static void run(Context context) throws Exception {
        if (!Build.PRODUCT.contains("sdk_gphone")) throw new AssertionError("Emulator test only");
        check(SupportTools.isNewer("v0.5.11", "0.5.10"), "New patch not detected");
        check(SupportTools.isNewer("v0.10.0", "0.9.9"), "Lexical version comparison");
        check(!SupportTools.isNewer("v0.5.10", "0.5.10"), "Same version offered");
        check(!SupportTools.isNewer("v0.5.9", "0.5.10"), "Downgrade offered");
        check(!SupportTools.isNewer("v0.5.11-beta", "0.5.10"), "Prerelease accepted");
        check(!SupportTools.isNewer("v1.0", "unknown"), "Unknown version treated as upgrade");
        String base = "https://github.com/alexvanleeuwen1979/ev-climate-planner/releases/";
        JSONObject source = new JSONObject().put("tag_name", "v0.5.11").put("html_url", base + "tag/v0.5.11")
            .put("body", "Changelog").put("assets", new JSONArray().put(new JSONObject()
                .put("name", "EV-Climate-Planner.apk").put("browser_download_url", base + "download/v0.5.11/EV-Climate-Planner.apk")));
        var parsed = SupportTools.parseRelease(source);
        check(parsed.version().equals("v0.5.11") && parsed.notes().equals("Changelog") && !parsed.apk().isEmpty(), "Valid release rejected");
        source.getJSONArray("assets").getJSONObject(0).put("browser_download_url", "https://example.com/EV-Climate-Planner.apk");
        check(SupportTools.parseRelease(source).apk().isEmpty(), "External APK link accepted");
        source.put("html_url", "https://github.com/other/project/releases/tag/v0.5.11");
        try { SupportTools.parseRelease(source); throw new AssertionError("External release accepted"); }
        catch (JSONException expected) { }

        var prefs = Planner.prefs(context);
        var previous = prefs.getAll();
        try {
            long now = System.currentTimeMillis();
            String secret = "SENSITIVE-SENTINEL-MUST-NOT-EXPORT";
            var history = new JSONArray()
                .put(new JSONObject().put("time", now - 1000).put("session", now - 5000).put("message", secret).put("cause", "AUTH"))
                .put(new JSONObject().put("time", now - 2000).put("session", 0).put("message", secret).put("cause", secret).put("outcome", secret))
                .put(new JSONObject().put("time", now - Planner.HISTORY_AGE - 1000).put("session", 123).put("confirmed", true));
            prefs.edit().clear().putString("username", secret).putString("password", secret)
                .putString("profile2Name", secret).putString("vin", secret).putString("homeLat", secret)
                .putString("history", history.toString()).putBoolean("notifyExtension", false)
                .putLong("batteryTime", now - 10 * Schedule.MINUTE).commit();
            String report = SupportTools.diagnosticReport(context);
            check(!report.contains(secret), "Sensitive sentinel leaked");
            check(!report.contains("homeLat") && !report.contains("profile2Name") && !report.contains("username"), "Private preference keys leaked");
            JSONObject output = new JSONObject(report);
            check(!output.getJSONObject("settings").getBoolean("notifyExtension"), "Setting missing");
            check(output.getJSONObject("state").getLong("batteryAgeMinutes") == 10, "Freshness missing");
            check(output.getJSONArray("windows").length() == 2, "History retention incorrect");
            check(report.contains("AUTH") && report.contains("WINDOW_EVENT"), "Typed events missing");
            for (int i = 0; i < output.getJSONArray("windows").length(); i++)
                check(output.getJSONArray("windows").getJSONObject(i).getLong("windowStart") != 123, "Expired event leaked");
            prefs.edit().putString("history", "invalid json").commit();
            check(new JSONObject(SupportTools.diagnosticReport(context)).getJSONArray("windows").length() == 0, "Malformed history not handled");
        } finally { restore(prefs, previous); }
    }

    @SuppressWarnings("unchecked")
    private static void restore(SharedPreferences prefs, Map<String, ?> values) {
        var edit = prefs.edit().clear();
        values.forEach((key, value) -> {
            if (value instanceof String text) edit.putString(key, text);
            else if (value instanceof Boolean b) edit.putBoolean(key, b);
            else if (value instanceof Integer n) edit.putInt(key, n);
            else if (value instanceof Long n) edit.putLong(key, n);
            else if (value instanceof Float n) edit.putFloat(key, n);
            else if (value instanceof Set<?>) edit.putStringSet(key, (Set<String>) value);
        });
        edit.commit();
    }

    private static void check(boolean value, String reason) { if (!value) throw new AssertionError(reason); }
}
