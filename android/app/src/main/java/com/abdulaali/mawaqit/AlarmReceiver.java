package com.abdulaali.mawaqit;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** عند دخول الوقت: يظهر الإشعار بصوت المستخدم ويفتح شاشة التنبيه فوق شاشة القفل. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        Scheduler.createChannels(c);
        String title = in.getStringExtra("title");
        String body = in.getStringExtra("body");
        String sound = in.getStringExtra("sound");
        long at = in.getLongExtra("at", System.currentTimeMillis());
        // لا ننبّه على تنبيه فات من زمان (مثلاً بعد تشغيل الجوال)
        if (System.currentTimeMillis() - at < 10 * 60 * 1000 && title != null) {
            Intent full = new Intent(c, AlertActivity.class)
                    .putExtra("title", title).putExtra("body", body)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent fullPi = PendingIntent.getActivity(c, (int) (at / 1000), full,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            PendingIntent open = PendingIntent.getActivity(c, 3, new Intent(c, MainActivity.class),
                    PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(c, Scheduler.channelId(sound == null ? "u_maghrib" : sound))
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setContentIntent(open)
                    .setFullScreenIntent(fullPi, true)
                    .setAutoCancel(true)
                    .setColor(0xFF0B3D2E)
                    .build();
            c.getSystemService(NotificationManager.class).notify((int) (at / 1000), n);
        }
        Scheduler.scheduleNext(c);
    }
}
