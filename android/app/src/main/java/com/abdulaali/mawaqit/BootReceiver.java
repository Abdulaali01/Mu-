package com.abdulaali.mawaqit;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** بعد إعادة تشغيل الجوال أو تغيير الوقت: يرجع يضبط التنبيه القادم. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        Scheduler.createChannels(c);
        Scheduler.scheduleNext(c);
    }
}
