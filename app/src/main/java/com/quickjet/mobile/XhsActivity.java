package com.quickjet.mobile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONTokener;

import java.util.ArrayList;

/**
 * 小红书抓取窗口：用 App 自己的内置浏览器打开笔记页，
 * 从页面里读出视频真实地址，回传给主界面下载。
 * 只读页面里看得到的东西，不碰别人 App 的加密流量。
 */
public class XhsActivity extends Activity {

    static final String UA = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private final Handler ui = new Handler(Looper.getMainLooper());

    private WebView web;
    private TextView tip;
    private boolean grabbed = false;
    private int tries = 0;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);

        String url = getIntent() == null ? null : getIntent().getStringExtra("url");
        if (url == null || !url.startsWith("http")) url = "https://www.xiaohongshu.com/explore";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#12213F"));
        bar.setPadding(dp(14), dp(12), dp(14), dp(10));

        TextView title = new TextView(this);
        title.setText("小红书抓取");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(title);

        tip = new TextView(this);
        tip.setText("页面加载中… 能看到的笔记就能下；抓不到就点「重抓」");
        tip.setTextColor(Color.parseColor("#9FB4D9"));
        tip.setTextSize(11);
        tip.setPadding(0, dp(5), 0, dp(8));
        bar.addView(tip);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);

        Button again = new Button(this);
        again.setText("重抓");
        again.setTextSize(13);
        again.setAllCaps(false);
        btns.addView(again, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button close = new Button(this);
        close.setText("关闭");
        close.setTextSize(13);
        close.setAllCaps(false);
        LinearLayout.LayoutParams lpClose = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpClose.leftMargin = dp(8);
        btns.addView(close, lpClose);
        bar.addView(btns);

        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUserAgentString(UA);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url == null) return true;
                // 拦掉跳小红书 App 的自定义 scheme，别让它把窗口顶掉
                return !(url.startsWith("http://") || url.startsWith("https://"));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                ui.postDelayed(XhsActivity.this::grab, 2500);
                ui.postDelayed(XhsActivity.this::grab, 6000);
            }
        });

        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        again.setOnClickListener(v -> {
            grabbed = false;
            tries = 0;
            tip.setText("再抓一次…");
            grab();
        });
        close.setOnClickListener(v -> finish());

        web.loadUrl(url);
    }

    private void setTip(String t) {
        tip.setText(t);
    }

    /** 从当前页面里找视频直链：masterUrl / backupUrls / video 标签。 */
    private void grab() {
        if (grabbed || web == null) return;
        tries++;
        web.evaluateJavascript(JS_GRAB, value -> {
            if (grabbed) return;
            String body = decode(value);
            if (body == null) return;
            if (body.startsWith("ERR")) {
                if (tries >= 3) setTip("抓取出错：" + body);
                return;
            }
            String[] parts = body.split("\\|");
            ArrayList<String> urls = new ArrayList<>();
            for (String p : parts) {
                String u = p.trim();
                if (u.startsWith("http") && !urls.contains(u)) urls.add(u);
            }
            if (urls.isEmpty()) {
                if (tries >= 3) {
                    setTip("没抓到视频地址：可能是图文笔记（没有视频），或者需要先登录。");
                }
                return;
            }
            grabbed = true;
            setTip("抓到 " + urls.size() + " 个地址，回去下载…");
            Intent out = new Intent();
            out.putStringArrayListExtra("urls", urls);
            setResult(RESULT_OK, out);
            Toast.makeText(this, "抓到视频地址，开始下载", Toast.LENGTH_SHORT).show();
            ui.postDelayed(this::finish, 700);
        });
    }

    /** evaluateJavascript 回来的是 JSON 字面量，解一层转义。 */
    private String decode(String value) {
        if (value == null) return null;
        if ("null".equals(value)) return null;
        try {
            Object o = new JSONTokener(value).nextValue();
            return o == null ? null : String.valueOf(o);
        } catch (Throwable t) {
            if (value.length() > 2 && value.startsWith("\"") && value.endsWith("\"")) {
                return value.substring(1, value.length() - 1);
            }
            return value;
        }
    }

    /**
     * 抓取脚本：全程不写反斜杠和字面双引号，
     * 用 String.fromCharCode 拼，省掉 Java 侧的转义地狱。
     */
    private static final String JS_GRAB =
            "(function(){try{"
            + "var h=document.documentElement.innerHTML;"
            + "var BS=String.fromCharCode(92);"
            + "var Q=String.fromCharCode(34);"
            + "var out=[];var i=0,j=0,seg;"
            + "var key=Q+'masterUrl'+Q+':';i=0;"
            + "while((i=h.indexOf(key,i))>=0){i+=key.length;j=h.indexOf(Q,i);"
            + "if(j>i){out.push(h.substring(i,j));}}"
            + "var key2=Q+'backupUrls'+Q+':';i=0;"
            + "while((i=h.indexOf(key2,i))>=0){var st=h.indexOf('[',i);var en=h.indexOf(']',st);"
            + "if(st>0&&en>st){seg=h.substring(st,en);var k=0,a=0,b=0;"
            + "while((a=seg.indexOf('http',k))>=0){b=a;"
            + "while(b<seg.length()){var ch=seg.charAt(b);"
            + "if(ch===Q||ch===' '||ch===','||ch===BS)break;b++;}"
            + "out.push(seg.substring(a,b));k=b;}}"
            + "i+=key2.length;}"
            + "var vs=document.getElementsByTagName('video');"
            + "for(var m=0;m<vs.length;m++){var src=vs[m].currentSrc||vs[m].src;"
            + "if(src&&src.indexOf('http')===0){out.push(src);}}"
            + "var seen={},res=[];"
            + "for(var n=0;n<out.length;n++){var u=out[n];"
            + "u=u.split(BS+'u002F').join('/');"
            + "u=u.split(BS+'/').join('/');"
            + "u=u.split('&amp;').join('&');"
            + "if(u.indexOf('http')!==0)continue;"
            + "if(seen[u])continue;seen[u]=1;res.push(u);}"
            + "return res.slice(0,8).join('|');"
            + "}catch(e){return 'ERR:'+e;}})()";

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (web != null) {
                web.stopLoading();
                web.loadUrl("about:blank");
                web.destroy();
                web = null;
            }
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }
}
