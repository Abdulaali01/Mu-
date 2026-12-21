package com.abdulaali.mawaqit;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** شاشة التنبيه: تظهر فوق شاشة القفل وتشغّل الشاشة. */
public class AlertActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(Color.parseColor("#0B3D2E"));
        int p = (int) (28 * getResources().getDisplayMetrics().density);
        box.setPadding(p, p, p, p);

        TextView moon = new TextView(this);
        moon.setText("☾");
        moon.setTextSize(64);
        moon.setTextColor(Color.parseColor("#D9A441"));
        moon.setGravity(Gravity.CENTER);

        TextView t = new TextView(this);
        t.setText(getIntent().getStringExtra("title"));
        t.setTextSize(30);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.parseColor("#F4EFE2"));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, p / 2, 0, p / 3);

        TextView s = new TextView(this);
        s.setText(getIntent().getStringExtra("body"));
        s.setTextSize(18);
        s.setTextColor(Color.parseColor("#D9A441"));
        s.setGravity(Gravity.CENTER);

        Button ok = new Button(this);
        ok.setText("إيقاف الصوت");
        ok.setTextSize(20);
        ok.setOnClickListener(v -> { startService(new android.content.Intent(this, AdhanService.class).setAction(AdhanService.STOP)); finish(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = p * 2;

        box.addView(moon);
        box.addView(t);
        box.addView(s);
        box.addView(ok, lp);
        setContentView(box);
    }
}
