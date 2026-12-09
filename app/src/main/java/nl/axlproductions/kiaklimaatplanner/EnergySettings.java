package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.JSONObject;

/** Local, per-vehicle assumptions. No raw vehicle identifiers enter report history. */
final class EnergySettings {
    static String vehicleKey(Context context) {
        try {
            var session=new JSONObject(KiaSessionStore.read(context));
            String vehicle=session.optString("vehicle");
            if(!vehicle.isEmpty()) {
                byte[] digest=MessageDigest.getInstance("SHA-256").digest(vehicle.getBytes(StandardCharsets.UTF_8));
                var result=new StringBuilder();for(byte value:digest)result.append(String.format(java.util.Locale.ROOT,"%02x",value&255));
                return result.toString();
            }
        } catch(Exception ignored) {}
        return "legacy";
    }
    static double capacity(Context context) {
        double value = context.getSharedPreferences("energy_settings",0).getFloat("capacity_"+vehicleKey(context),64f);
        return Double.isFinite(value) && value >= 10 && value <= 200 ? value : 64;
    }
    static boolean confirmedCapacity(Context context) {
        return context.getSharedPreferences("energy_settings",0).contains("capacity_"+vehicleKey(context));
    }
    static void setCapacity(Context context,double value) {
        if(!Double.isFinite(value)||value<10||value>200)throw new IllegalArgumentException("10–200 kWh");
        context.getSharedPreferences("energy_settings",0).edit().putFloat("capacity_"+vehicleKey(context),(float)value).apply();
        // Calibration is filtered by vehicle and frozen capacity; history and running cycles stay intact.
    }
    private EnergySettings(){}
}
