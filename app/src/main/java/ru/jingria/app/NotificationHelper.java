package ru.jingria.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.NotificationCompat;

public class NotificationHelper {

    public static final String PREFS_NAME = "ingria_notify_prefs";
    public static final String KEY_ENABLED = "notify_enabled";
    public static final String KEY_NEW_TICKETS = "notify_new_tickets";
    public static final String KEY_STATUS_CHANGE = "notify_status_change";
    public static final String KEY_URGENT_ONLY = "notify_urgent_only";
    public static final String KEY_MODE = "notify_mode"; // "sound_vibe", "vibe_only", "silent"

    public static final String CHANNEL_SOUND_VIBE = "ingria_channel_sound_vibe";
    public static final String CHANNEL_VIBE_ONLY = "ingria_channel_vibe_only";
    public static final String CHANNEL_SILENT = "ingria_channel_silent";

    private final Context context;
    private final SharedPreferences prefs;
    private final NotificationManager manager;

    public NotificationHelper(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.manager = (NotificationManager) this.context.getSystemService(Context.NOTIFICATION_SERVICE);
        createChannels();
    }

    public void createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || manager == null) return;

        Uri defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        AudioAttributes audioAttrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        // 1. Звук + вибрация
        NotificationChannel chSoundVibe = new NotificationChannel(
                CHANNEL_SOUND_VIBE,
                "Заявки: звук и вибрация",
                NotificationManager.IMPORTANCE_HIGH
        );
        chSoundVibe.setDescription("Уведомления со звуковым сигналом и вибрацией");
        chSoundVibe.setSound(defaultSound, audioAttrs);
        chSoundVibe.enableVibration(true);
        chSoundVibe.setVibrationPattern(new long[]{0, 250, 150, 250});
        manager.createNotificationChannel(chSoundVibe);

        // 2. Только вибрация
        NotificationChannel chVibeOnly = new NotificationChannel(
                CHANNEL_VIBE_ONLY,
                "Заявки: только вибрация",
                NotificationManager.IMPORTANCE_HIGH
        );
        chVibeOnly.setDescription("Беззвучные уведомления с вибрацией");
        chVibeOnly.setSound(null, null);
        chVibeOnly.enableVibration(true);
        chVibeOnly.setVibrationPattern(new long[]{0, 300, 150, 300});
        manager.createNotificationChannel(chVibeOnly);

        // 3. Тихий режим (без звука и вибрации)
        NotificationChannel chSilent = new NotificationChannel(
                CHANNEL_SILENT,
                "Заявки: тихий режим",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        chSilent.setDescription("Тихие уведомления в шторке без звука и вибрации");
        chSilent.setSound(null, null);
        chSilent.enableVibration(false);
        manager.createNotificationChannel(chSilent);
    }

    public void saveSettings(boolean enabled, boolean newTickets, boolean statusChange, boolean urgentOnly, String mode) {
        prefs.edit()
                .putBoolean(KEY_ENABLED, enabled)
                .putBoolean(KEY_NEW_TICKETS, newTickets)
                .putBoolean(KEY_STATUS_CHANGE, statusChange)
                .putBoolean(KEY_URGENT_ONLY, urgentOnly)
                .putString(KEY_MODE, mode != null ? mode : "sound_vibe")
                .apply();
    }

    public String getSettingsJson() {
        boolean enabled = prefs.getBoolean(KEY_ENABLED, true);
        boolean newTickets = prefs.getBoolean(KEY_NEW_TICKETS, true);
        boolean statusChange = prefs.getBoolean(KEY_STATUS_CHANGE, true);
        boolean urgentOnly = prefs.getBoolean(KEY_URGENT_ONLY, false);
        String mode = prefs.getString(KEY_MODE, "sound_vibe");

        return String.format(
                "{"enabled":%b,"newTickets":%b,"statusChange":%b,"urgentOnly":%b,"mode":"%s"}",
                enabled, newTickets, statusChange, urgentOnly, mode
        );
    }

    public void showNotification(String title, String body, String category, boolean isUrgent) {
        if (manager == null) return;
        if (!prefs.getBoolean(KEY_ENABLED, true)) return;

        if ("new".equals(category) && !prefs.getBoolean(KEY_NEW_TICKETS, true)) return;
        if ("status".equals(category) && !prefs.getBoolean(KEY_STATUS_CHANGE, true)) return;
        if (prefs.getBoolean(KEY_URGENT_ONLY, false) && !isUrgent) return;

        String mode = prefs.getString(KEY_MODE, "sound_vibe");
        String channelId = CHANNEL_SOUND_VIBE;
        if ("vibe_only".equals(mode)) {
            channelId = CHANNEL_VIBE_ONLY;
        } else if ("silent".equals(mode)) {
            channelId = CHANNEL_SILENT;
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title != null && !title.isEmpty() ? title : "Журнал Ингрия")
                .setContentText(body != null ? body : "Обновление по заявке")
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if ("sound_vibe".equals(mode)) {
                builder.setDefaults(NotificationCompat.DEFAULT_ALL);
            } else if ("vibe_only".equals(mode)) {
                builder.setVibrate(new long[]{0, 300, 150, 300});
            }
        }

        int notifyId = (int) (System.currentTimeMillis() & 0xFFFFFF);
        manager.notify(notifyId, builder.build());
    }

    public void openSystemNotificationSettings() {
        Intent intent = new Intent();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
        } else {
            intent.setAction("android.settings.APP_NOTIFICATION_SETTINGS");
            intent.putExtra("app_package", context.getPackageName());
            intent.putExtra("app_uid", context.getApplicationInfo().uid);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }
}
