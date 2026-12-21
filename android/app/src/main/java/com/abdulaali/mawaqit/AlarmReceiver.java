package com.abdulaali.mawaqit;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** عند دخول الوقت: يشغّل خدمة الصوت (تشتغل والجوال مقفل) ثم يضبط التنبيه اللي بعده. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        long at = in.getLongExtra("at", System.currentTimeMillis());
        String title = in.getStringExtra("title");
        if (System.currentTimeMillis() - at < 10 * 60 * 1000 && title != null) {
            Intent s = new Intent(c, AdhanService.class).putExtras(in);
            try {
                c.startForegroundService(s);
            } catch (Exception e) {
                // احتياط: إشعار عادي بنغمة الجوال
                AdhanService.ensureChannel(c);
                Scheduler.createFallback(c);
                Intent full = new Intent(c, AlertActivity.class).putExtras(in).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                PendingIntent fp = PendingIntent.getActivity(c, (int) (at / 1000), full, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                Notification n = new Notification.Builder(c, Scheduler.FALLBACK).setSmallIcon(R.drawable.ic_stat)
                        .setContentTitle(title).setContentText(in.getStringExtra("body"))
                        .setCategory(Notification.CATEGORY_ALARM).setFullScreenIntent(fp, true).setAutoCancel(true).build();
                c.getSystemService(NotificationManager.class).notify((int) (at / 1000), n);
            }
        }
        Scheduler.scheduleNext(c);
    }
}
