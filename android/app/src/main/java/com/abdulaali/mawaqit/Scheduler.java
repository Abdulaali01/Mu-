package com.abdulaali.mawaqit;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;

/** يحفظ قائمة التنبيهات القادمة ويضبط أقرب تنبيه في منبّه النظام. */
public class Scheduler {
    static final String[] SOUNDS = {"u_fajr","u_fajr_s","u_dhuhr","u_dhuhr_s","u_jumuah","u_jumuah_s","u_asr","u_asr_s",
            "u_maghrib","u_maghrib_s","u_isha","u_isha_s","u_pre_5","u_pre_10","u_pre_15","u_pre_30"};

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("mawaqit", Context.MODE_PRIVATE); }

    static void save(Context c, String json) { prefs(c).edit().putString("events", json).apply(); }

    static String channelId(String sound) { return "v2_" + sound; }

    static void createChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        for (String s : SOUNDS) {
            if (nm.getNotificationChannel(channelId(s)) != null) continue;
            String name = s.startsWith("u_pre") ? "تنبيه قبل الصلاة (" + s.substring(6) + " د)" : "تنبيه دخول الوقت - " + s.substring(2);
            NotificationChannel ch = new NotificationChannel(channelId(s), name, NotificationManager.IMPORTANCE_HIGH);
            int res = c.getResources().getIdentifier(s, "raw", c.getPackageName());
            ch.setSound(Uri.parse("android.resource://" + c.getPackageName() + "/" + res), aa);
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 400, 200, 400});
            ch.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
            ch.setBypassDnd(true);
            nm.createNotificationChannel(ch);
        }
    }

    static void scheduleNext(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        Intent i = new Intent(c, AlarmReceiver.class);
        PendingIntent old = PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(old);
        try {
            JSONArray arr = new JSONArray(prefs(c).getString("events", "[]"));
            long now = System.currentTimeMillis();
            JSONObject next = null;
            for (int k = 0; k < arr.length(); k++) {
                JSONObject e = arr.getJSONObject(k);
                long at = e.getLong("at");
                if (at > now + 1000 && (next == null || at < next.getLong("at"))) next = e;
            }
            if (next == null) return;
            long at = next.getLong("at");
            i.putExtra("title", next.optString("title"));
            i.putExtra("body", next.optString("body"));
            i.putExtra("sound", next.optString("sound"));
            i.putExtra("at", at);
            PendingIntent pi = PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
            if (exact) {
                PendingIntent show = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (Exception ignored) { }
    }
}
