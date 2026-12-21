package com.abdulaali.mawaqit;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import java.io.File;

/** يشغّل صوت التنبيه (تسجيلك أو أذان من المكتبة) كاملاً حتى والجوال مقفل، مع زر إيقاف. */
public class AdhanService extends Service {
    static final String STOP = "com.abdulaali.mawaqit.STOP";
    static final String CH = "adhan_v3";
    static final int ID = 7001;
    private MediaPlayer mp;
    private final Handler h = new Handler(Looper.getMainLooper());
    private String title, body;

    static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "تنبيه الصلاة", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(null, null); // الصوت يشتغل من التطبيق نفسه
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 400, 200, 400});
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            ch.setBypassDnd(true);
            nm.createNotificationChannel(ch);
        }
    }

    /** يجهز مشغّل الصوت من مرجع: u_xxx (مدمج) أو custom:id (مكتبة) أو iqama (نغمة الجوال) */
    static MediaPlayer player(Context c, String ref) throws Exception {
        MediaPlayer m = new MediaPlayer();
        m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        if (ref == null || ref.isEmpty()) ref = "u_maghrib";
        if (ref.startsWith("custom:")) {
            File f = new File(new File(c.getFilesDir(), "sounds"), ref.substring(7));
            if (!f.exists()) throw new Exception("missing");
            m.setDataSource(f.getPath());
        } else if (ref.equals("iqama")) {
            m.setDataSource(c, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
        } else {
            AssetFileDescriptor afd = c.getAssets().openFd("www/voice/" + ref + ".mp3");
            m.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
        }
        m.prepare();
        return m;
    }

    @Override
    public int onStartCommand(Intent in, int flags, int startId) {
        if (in == null || STOP.equals(in.getAction())) { finish(); return START_NOT_STICKY; }
        ensureChannel(this);
        title = in.getStringExtra("title");
        body = in.getStringExtra("body");
        String sound = in.getStringExtra("sound");
        long at = in.getLongExtra("at", System.currentTimeMillis());

        Intent full = new Intent(this, AlertActivity.class).putExtra("title", title).putExtra("body", body)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent fullPi = PendingIntent.getActivity(this, (int) (at / 1000), full, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopPi = PendingIntent.getService(this, 9, new Intent(this, AdhanService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_stat).setColor(0xFF0B3D2E)
                .setContentTitle(title).setContentText(body)
                .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setFullScreenIntent(fullPi, true).setContentIntent(fullPi).setDeleteIntent(stopPi)
                .addAction(new Notification.Action.Builder(null, "إيقاف الصوت", stopPi).build())
                .setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(ID, n);

        stopPlayer();
        try {
            mp = player(this, sound);
        } catch (Exception e) {
            try { mp = player(this, "iqama"); } catch (Exception ignored) { }
        }
        if (mp != null) {
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            mp.setOnCompletionListener(x -> finish());
            mp.start();
        } else finish();
        h.removeCallbacksAndMessages(null);
        h.postDelayed(this::finish, 10 * 60 * 1000); // أقصى مدة 10 دقائق
        return START_NOT_STICKY;
    }

    private void stopPlayer() {
        if (mp != null) { try { mp.stop(); } catch (Exception ignored) { } mp.release(); mp = null; }
    }

    private void finish() {
        h.removeCallbacksAndMessages(null);
        stopPlayer();
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (title != null) { // يبقى إشعار عادي صامت
            Notification n = new Notification.Builder(this, CH).setSmallIcon(R.drawable.ic_stat).setColor(0xFF0B3D2E)
                    .setContentTitle(title).setContentText(body).setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(this, 3, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                    .build();
            getSystemService(NotificationManager.class).notify(ID + 1, n);
            title = null;
        }
        stopSelf();
    }

    @Override public void onDestroy() { stopPlayer(); h.removeCallbacksAndMessages(null); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
