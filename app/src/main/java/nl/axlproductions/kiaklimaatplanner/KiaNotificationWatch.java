package nl.axlproductions.kiaklimaatplanner;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Observes the official app's end message without making another Kia request. */
public final class KiaNotificationWatch extends NotificationListenerService {
    private static final String KIA_PACKAGE = "com.kia.oneapp.eu";

    static boolean enabled(Context context) {
        String listeners = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        return listeners != null && listeners.contains(new ComponentName(context, KiaNotificationWatch.class).flattenToString());
    }

    static boolean unavailable(String message) {
        if (message == null) return false;
        String value = message.toLowerCase(java.util.Locale.ROOT);
        return value.contains("klimaatregeling niet beschikbaar")
            || value.contains("klimaat regeling niet beschikbaar")
            || value.contains("climate control not available")
            || value.contains("climate control unavailable")
            || value.contains("klimaregelung nicht verfügbar")
            || value.contains("climatisation indisponible")
            || value.contains("climatización no disponible");
    }

    @Override public void onNotificationPosted(StatusBarNotification posted) {
        if (!KIA_PACKAGE.equals(posted.getPackageName()) || !KiaCloud.linked(this)) return;
        Notification notification = posted.getNotification();
        if (notification == null || notification.extras == null) return;
        String title = String.valueOf(notification.extras.getCharSequence(Notification.EXTRA_TITLE, ""));
        String body = String.valueOf(notification.extras.getCharSequence(Notification.EXTRA_TEXT, ""));
        if (!unavailable(title + " " + body)) return;
        Planner.finishFromKiaNotification(this, posted.getPostTime());
    }
}
