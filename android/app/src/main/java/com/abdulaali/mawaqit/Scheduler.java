package com.abdulaali.mawaqit;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.icu.util.IslamicCalendar;
import android.icu.util.ULocale;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import org.json.JSONObject;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** يحسب أقرب تنبيه من الإعدادات المحفوظة ويضبطه في منبّه الجوال — بدون حد للأيام. */
public class Scheduler {
    static final String[] SOUNDS = {"u_fajr","u_fajr_s","u_dhuhr","u_dhuhr_s","u_jumuah","u_jumuah_s","u_asr","u_asr_s",
            "u_maghrib","u_maghrib_s","u_isha","u_isha_s","u_pre_5","u_pre_10","u_pre_15","u_pre_30"};
    static final String[] KEYS = {"fajr", "dhuhr", "asr", "maghrib", "isha"};
    static final int[] IDX = {0, 2, 3, 4, 5}; // مواقعها في نتيجة PrayerCalc
    static final String[] NAMES = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("mawaqit", Context.MODE_PRIVATE); }

    static void saveConfig(Context c, String json) { prefs(c).edit().putString("config", json).apply(); }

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
        if (nm.getNotificationChannel(channelId("iqama")) == null) {
            NotificationChannel ch = new NotificationChannel(channelId("iqama"), "تنبيه الإقامة", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
            ch.enableVibration(true);
            ch.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
    }

    static String hm(int min) {
        int h = min / 60, m = min % 60;
        return (h % 12 == 0 ? 12 : h % 12) + ":" + (m < 10 ? "0" : "") + m + " " + (h < 12 ? "ص" : "م");
    }

    static boolean ramadan(LocalDate d) {
        try {
            IslamicCalendar ic = new IslamicCalendar(ULocale.ROOT);
            ic.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
            ic.set(d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth(), 12, 0);
            ic.setTime(new java.util.Date(d.atTime(12, 0).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()));
            return ic.get(IslamicCalendar.MONTH) == 8;
        } catch (Throwable t) { return false; }
    }

    /** أقرب تنبيه بعد الآن: {at, title, body, sound} أو null */
    static Object[] nextEvent(JSONObject cfg, long now) throws Exception {
        ZoneId zone = ZoneId.of(cfg.optString("zone", "UTC"));
        double lat = cfg.getDouble("lat"), lng = cfg.getDouble("lng");
        double fajr = cfg.getDouble("fajr");
        double isha = cfg.isNull("isha") ? Double.NaN : cfg.getDouble("isha");
        double ishaMin = cfg.optDouble("ishaMin", 0);
        double magh = cfg.isNull("maghrib") ? Double.NaN : cfg.getDouble("maghrib");
        boolean uq = cfg.optBoolean("uq");
        double asrF = cfg.optDouble("asr", 1);
        JSONObject adj = cfg.optJSONObject("adj"), off = cfg.optJSONObject("off"), iqm = cfg.optJSONObject("iqm");
        int pre = cfg.optInt("pre", 0);
        boolean iq = cfg.optBoolean("iq");
        boolean makkah = cfg.optBoolean("makkah");
        String place = cfg.optString("place");
        String preTxt = pre == 5 ? "خمس دقائق" : pre == 10 ? "عشر دقائق" : pre == 15 ? "ربع ساعة" : "نصف ساعة";

        LocalDate today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(1);
        Object[] best = null;
        for (int day = 0; day < 4; day++) {
            LocalDate d = today.plusDays(day);
            ZonedDateTime noon = d.atTime(12, 0).atZone(zone);
            double tz = noon.getOffset().getTotalSeconds() / 3600.0;
            double im = ishaMin;
            if (uq && Double.isNaN(isha) && ramadan(d)) im = 120;
            int[] t = PrayerCalc.compute(d.getYear(), d.getMonthValue(), d.getDayOfMonth(), lat, lng, tz, fajr, isha, im, magh, asrF);
            boolean fri = d.getDayOfWeek() == DayOfWeek.FRIDAY;
            for (int i = 0; i < 5; i++) {
                String k = KEYS[i];
                if (off != null && off.optBoolean(k)) continue;
                int min = t[IDX[i]] + (adj == null ? 0 : adj.optInt(k));
                long at = d.atStartOfDay(zone).toInstant().toEpochMilli() + min * 60000L;
                boolean jum = fri && i == 1;
                String nm = jum ? "الجمعة" : NAMES[i];
                String key = jum ? "jumuah" : k;
                String time = hm(((min % 1440) + 1440) % 1440);
                Object[][] cands = {
                        {at, "حان الآن دخول وقت صلاة " + nm, place + " · " + time, "u_" + key + (makkah ? "" : "_s")},
                        pre > 0 ? new Object[]{at - pre * 60000L, "متبقي " + preTxt + " على دخول وقت صلاة " + nm, place + " · الأذان " + time, "u_pre_" + pre} : null,
                        iq ? new Object[]{at + (iqm == null ? 20 : iqm.optInt(k, 20)) * 60000L, "حان وقت إقامة صلاة " + nm, place, "iqama"} : null
                };
                for (Object[] e : cands) {
                    if (e == null) continue;
                    long ea = (Long) e[0];
                    if (ea > now + 1000 && (best == null || ea < (Long) best[0])) best = e;
                }
            }
        }
        return best;
    }

    static void scheduleNext(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        Intent i = new Intent(c, AlarmReceiver.class);
        am.cancel(PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        try {
            String s = prefs(c).getString("config", null);
            if (s == null) return;
            JSONObject cfg = new JSONObject(s);
            if (!cfg.optBoolean("enabled")) return;
            Object[] e = nextEvent(cfg, System.currentTimeMillis());
            if (e == null) return;
            long at = (Long) e[0];
            i.putExtra("at", at).putExtra("title", (String) e[1]).putExtra("body", (String) e[2]).putExtra("sound", (String) e[3]);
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
