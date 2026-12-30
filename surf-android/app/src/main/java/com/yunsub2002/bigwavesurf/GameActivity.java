package com.yunsub2002.bigwavesurf;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Base64;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.window.OnBackInvokedDispatcher;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/** 게임 화면. 게임 파일은 모두 앱 안에 들어 있고, 인터넷 권한 없이 실행된다. */
public final class GameActivity extends Activity {
    /** 실제 인터넷 주소가 아니라 앱 안의 파일을 읽는 자리 이름 */
    private static final String HOST = "appassets.androidplatform.net";
    private static final String HOME = "https://" + HOST + "/index.html";
    private static final String SITE = "https://yunsub2002.github.io/yscomand/surf/";
    private static final Map<String, String> TYPES = new HashMap<>();
    static {
        TYPES.put("html", "text/html");
        TYPES.put("js", "text/javascript");
        TYPES.put("webmanifest", "application/manifest+json");
        TYPES.put("png", "image/png");
        TYPES.put("woff2", "font/woff2");
    }

    private WebView web;
    private SharedPreferences prefs;
    private Vibrator vibrator;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("game", MODE_PRIVATE);
        vibrator = getSystemService(Vibrator.class);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(p);
        }
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) WebView.setWebContentsDebuggingEnabled(true);
        openGame();
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
    }

    private void openGame() {
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(6, 34, 46));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "BWNative");
        web.setWebViewClient(new Client());
        setContentView(web);
        fullScreen();
        // light: 그래픽 장치가 없는 가상 폰 시험에서 화질을 낮춘다
        web.loadUrl(HOME + (getIntent().getBooleanExtra("light", false) ? "?q=0" : ""));
    }

    // ---- 화면 ----

    private void fullScreen() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getDecorView().getWindowInsetsController();
            if (c != null) {
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsets.Type.systemBars());
            }
        } else {
            oldFullScreen();
        }
    }

    @SuppressWarnings("deprecation")
    private void oldFullScreen() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) fullScreen();
    }

    @Override protected void onPause() { web.onPause(); super.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }

    @Override protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    /** 뒤로 가기: 열린 창 닫기 → 경기 중이면 멈춤 → 첫 화면이면 앱을 뒤로 보냄 */
    private void back() {
        web.evaluateJavascript("window.__bwBack?window.__bwBack():'exit'", r -> {
            if ("\"exit\"".equals(r)) moveTaskToBack(true);
        });
    }

    @SuppressWarnings({"deprecation", "MissingSuperCall"})
    @Override public void onBackPressed() { back(); }

    // ---- 게임에 넘기는 값 ----

    /** 게임이 쓰는 다리(window.webkit...bw)를 만들어 준다. */
    private String bootScript() {
        JSONObject info = new JSONObject();
        try {
            info.put("save", prefs.getString("save", ""));
            info.put("keep", new JSONObject().put("slot", prefs.getString("slot", "")).put("old", prefs.getString("old", "")));
            info.put("auto", getIntent().getBooleanExtra("autoplay", false));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        String json = info.toString().replace("<", "\\u003c").replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        return "<script>window.__BW=" + json + ";"
                + "window.webkit={messageHandlers:{bw:{postMessage:function(o){BWNative.post(JSON.stringify(o))}}}};"
                + "window.__bwBack=function(){var d=document,q=function(s){return d.querySelector(s)},s=d.body.dataset.s;"
                + "if(q('#pause.on')){q('#res').click();return'ok'}"
                + "if(q('#end.on')){q('#en-c').click();return'ok'}"
                + "var x=q('.sheet.on [data-close]');if(x){x.click();return'ok'}"
                + "if(s==='play'){q('#pz').click();return'ok'}"
                + "if(s==='over'){q('#home').click();return'ok'}"
                + "return s==='count'?'ok':'exit'};</script>"
                // 안드로이드 앱에는 순위표가 없으므로 단추를 숨긴다
                + "<style>#rc-g{display:none!important}</style>";
    }

    private static byte[] read(InputStream in) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            for (int n; (n = i.read(b)) > 0; ) out.write(b, 0, n);
            return out.toByteArray();
        }
    }

    private final class Client extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if (!HOST.equals(url.getHost())) return null;
            String path = url.getPath() == null || url.getPath().equals("/") ? "/index.html" : url.getPath();
            try {
                byte[] data = read(getAssets().open("web" + path));
                if (path.equals("/index.html")) {
                    data = new String(data, StandardCharsets.UTF_8).replaceFirst("<head>",
                            java.util.regex.Matcher.quoteReplacement("<head>" + bootScript())).getBytes(StandardCharsets.UTF_8);
                }
                String type = TYPES.get(path.substring(path.lastIndexOf('.') + 1));
                boolean text = type != null && type.startsWith("text/");
                return new WebResourceResponse(type != null ? type : "application/octet-stream", text ? "utf-8" : null, 200, "OK",
                        Collections.singletonMap("Cache-Control", "no-cache"), new ByteArrayInputStream(data));
            } catch (IOException e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                        Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
            }
        }

        /** 바깥 링크와 안내 페이지는 이용자의 브라우저로 연다. */
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if (HOST.equals(url.getHost())) {
                String page = url.getLastPathSegment();
                if (page == null || page.equals("index.html")) return false;
                url = Uri.parse(SITE + page);
            }
            if ("https".equals(url.getScheme())) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));
                } catch (ActivityNotFoundException ignored) { }
            }
            return true;
        }

        /** 메모리 부족 등으로 게임 화면이 꺼지면 다시 켠다. */
        @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            if (view == web) {
                view.destroy();
                openGame();
            }
            return true;
        }
    }

    // ---- 게임에서 오는 요청 ----

    private final class Bridge {
        @JavascriptInterface public void post(String text) {
            try {
                JSONObject o = new JSONObject(text);
                switch (o.optString("t")) {
                    case "haptic": vibrate(o.optString("k")); break;
                    case "save": prefs.edit().putString("save", o.optString("v")).apply(); break;
                    case "keep":
                        String k = o.optString("k");
                        if (k.equals("slot") || k.equals("old")) prefs.edit().putString(k, o.optString("v")).apply();
                        break;
                    case "share": share(o.optString("img"), o.optString("text")); break;
                    default: break; // 순위표 점수·업적은 안드로이드에서 쓰지 않는다
                }
            } catch (JSONException ignored) { }
        }
    }

    private void vibrate(String kind) {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        VibrationEffect e;
        switch (kind) {
            case "heavy": e = VibrationEffect.createOneShot(140, 220); break;
            case "medium": case "rigid": e = VibrationEffect.createOneShot(24, 150); break;
            case "success": e = VibrationEffect.createWaveform(new long[] {0, 18, 40, 18}, -1); break;
            case "warning": e = VibrationEffect.createWaveform(new long[] {0, 30, 60, 30}, -1); break;
            case "light": case "soft": case "select": e = VibrationEffect.createOneShot(10, 70); break;
            default: return;
        }
        vibrator.vibrate(e);
    }

    private void share(String dataUrl, String text) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain");
        if (!text.isEmpty()) send.putExtra(Intent.EXTRA_TEXT, text);
        int comma = dataUrl.indexOf(',');
        if (comma > 0) {
            try (FileOutputStream out = new FileOutputStream(CardProvider.file(this))) {
                out.write(Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT));
            } catch (IOException | IllegalArgumentException e) {
                return;
            }
            send.setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, CardProvider.CARD)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("", CardProvider.CARD));
        }
        runOnUiThread(() -> startActivity(Intent.createChooser(send, null)));
    }
}
