package com.abdulaali.mawaqit;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.media.MediaPlayer;
import android.util.Base64;
import android.webkit.GeolocationPermissions;
import android.webkit.ValueCallback;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;

public class MainActivity extends Activity {
    private WebView web;
    private GeolocationPermissions.Callback geoCb;
    private String geoOrigin;
    private ValueCallback<Uri[]> fileCb;
    private MediaPlayer preview;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Scheduler.createChannels(this);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("appassets.androidplatform.net".equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try { startActivityForResult(p.createIntent(), 5); } catch (Exception e) { fileCb = null; return false; }
                return true;
            }
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    cb.invoke(origin, true, false);
                } else {
                    geoCb = cb; geoOrigin = origin;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 2);
                }
            }
        });
        s.setGeolocationEnabled(true);
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        setContentView(web);
        web.loadUrl("https://appassets.androidplatform.net/assets/www/index.html");

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        Scheduler.scheduleNext(this);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    /** الجسر بين الصفحة والتطبيق */
    class Bridge {
        @JavascriptInterface
        public void configure(String json) {
            Scheduler.saveConfig(MainActivity.this, json);
            Scheduler.scheduleNext(MainActivity.this);
        }

        @JavascriptInterface
        public String listSounds() { return lib().toString(); }

        @JavascriptInterface
        public String saveSound(String id, String name, String b64) {
            try {
                if (!id.matches("[A-Za-z0-9_]+")) return "bad";
                File dir = new File(getFilesDir(), "sounds");
                dir.mkdirs();
                try (FileOutputStream o = new FileOutputStream(new File(dir, id))) { o.write(Base64.decode(b64, Base64.DEFAULT)); }
                JSONArray a = lib();
                a.put(new JSONObject().put("id", id).put("name", name));
                Scheduler.prefs(MainActivity.this).edit().putString("lib", a.toString()).apply();
                return "ok";
            } catch (Exception e) { return "err"; }
        }

        @JavascriptInterface
        public void download(String url, String id, String name, String src) {
            new Thread(() -> {
                boolean ok = false;
                try {
                    if (!url.startsWith("https://raw.githubusercontent.com/") || !id.matches("[A-Za-z0-9_]+")) throw new Exception("bad");
                    File dir = new File(getFilesDir(), "sounds");
                    dir.mkdirs();
                    File out = new File(dir, id);
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    if (c.getResponseCode() != 200) throw new Exception("http");
                    try (InputStream in = c.getInputStream(); FileOutputStream o = new FileOutputStream(out)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
                    }
                    synchronized (MainActivity.this) {
                        JSONArray a = lib();
                        a.put(new JSONObject().put("id", id).put("name", name).put("src", src));
                        Scheduler.prefs(MainActivity.this).edit().putString("lib", a.toString()).commit();
                    }
                    ok = true;
                } catch (Exception e) {
                    new File(new File(getFilesDir(), "sounds"), id).delete();
                }
                final String js = "window.onSoundSaved&&onSoundSaved(" + JSONObject.quote(id) + "," + ok + "," + JSONObject.quote(src) + ")";
                runOnUiThread(() -> web.evaluateJavascript(js, null));
            }).start();
        }

        @JavascriptInterface
        public void deleteSound(String id) {
            JSONArray a = lib(), b = new JSONArray();
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && !id.equals(o.optString("id"))) b.put(o); }
            Scheduler.prefs(MainActivity.this).edit().putString("lib", b.toString()).apply();
            if (id.matches("[A-Za-z0-9_]+")) new File(new File(getFilesDir(), "sounds"), id).delete();
        }

        @JavascriptInterface
        public void preview(String ref) {
            runOnUiThread(() -> {
                stopPrev();
                try { preview = AdhanService.player(MainActivity.this, ref); preview.setOnCompletionListener(x -> stopPrev()); preview.start(); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void stopPreview() { runOnUiThread(MainActivity.this::stopPrev); }

        @JavascriptInterface
        public String status() {
            boolean notif = getSystemService(NotificationManager.class).areNotificationsEnabled();
            boolean exact = Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager.class).canScheduleExactAlarms();
            boolean full = Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager.class).canUseFullScreenIntent();
            boolean battery = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            boolean bgloc = checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
            return "{\"notif\":" + notif + ",\"exact\":" + exact + ",\"full\":" + full + ",\"battery\":" + battery + ",\"bgloc\":" + bgloc + "}";
        }

        @JavascriptInterface
        public void openSetting(String which) {
            runOnUiThread(() -> {
                try {
                    Intent i;
                    String pkg = getPackageName();
                    switch (which) {
                        case "bgloc":
                            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                                    && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 3);
                                return;
                            }
                            requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 4);
                            return;
                        case "battery":
                            i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + pkg));
                            break;
                        case "full":
                            i = Build.VERSION.SDK_INT >= 34
                                    ? new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + pkg))
                                    : new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
                            break;
                        case "exact":
                            i = Build.VERSION.SDK_INT >= 31
                                    ? new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + pkg))
                                    : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
                            break;
                        case "notif":
                            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                                return;
                            }
                            i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
                            break;
                        default:
                            i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
                    }
                    startActivity(i);
                } catch (Exception e) {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (code == 5 && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCb = null;
        }
    }

    private JSONArray lib() {
        try { return new JSONArray(Scheduler.prefs(this).getString("lib", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 2 && geoCb != null) {
            boolean ok = false;
            for (int r : res) ok |= r == PackageManager.PERMISSION_GRANTED;
            geoCb.invoke(geoOrigin, ok, false);
            geoCb = null;
        }
    }

    private void stopPrev() {
        if (preview != null) { try { preview.stop(); } catch (Exception ignored) { } preview.release(); preview = null; }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.evaluateJavascript("window.onNativeResume&&window.onNativeResume()", null);
    }
}
