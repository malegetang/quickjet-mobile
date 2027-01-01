package com.quickjet.mobile;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Locale;

import kotlin.Unit;
import kotlin.jvm.functions.Function3;

/**
 * 快捷下载 · 手机独立版。
 * 手机自己跑 yt-dlp，不依赖电脑。
 */
public class MainActivity extends Activity {

    private static final String OUT_DIR = "快捷下载";
    private static final String PROCESS_ID = "quickjet-job";
    private static final int REQ_XHS = 21;
    static final String UA_MOBILE = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
    private static final String BG_DARK = "#12213F";
    private static final String BG_PAGE = "#F2F4F8";
    private static final String TXT_MAIN = "#1A2233";
    private static final String TXT_SUB = "#6B7A93";

    private final Handler ui = new Handler(Looper.getMainLooper());

    private EditText input;
    private Button btnPaste, btnStart, btnCancel, btnUpdate, btnXhs;
    private ProgressBar bar;
    private TextView status, percent, log;

    private volatile boolean ready = false;
    private volatile boolean busy = false;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        buildUi();
        fromShare(getIntent());
        askStorageIfOld();
        startInit();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        fromShare(intent);
    }

    // ---------------- 界面 ----------------

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(BG_PAGE));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackgroundColor(Color.parseColor(BG_DARK));
        head.setPadding(dp(20), dp(26), dp(20), dp(18));

        TextView title = new TextView(this);
        title.setText("快捷下载");
        title.setTextColor(Color.WHITE);
        title.setTextSize(23);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title);

        status = new TextView(this);
        status.setText("正在启动…");
        status.setTextColor(Color.parseColor("#9FB4D9"));
        status.setTextSize(12);
        status.setPadding(0, dp(6), 0, 0);
        head.addView(status);
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);

        input = new EditText(this);
        input.setHint("粘贴视频链接");
        input.setHintTextColor(Color.parseColor("#A7B4C9"));
        input.setTextColor(Color.parseColor(TXT_MAIN));
        input.setTextSize(14);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        row1.addView(input, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnPaste = new Button(this);
        btnPaste.setText("粘贴");
        btnPaste.setTextSize(13);
        row1.addView(btnPaste, new LinearLayout.LayoutParams(dp(66),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = dp(10);

        btnStart = new Button(this);
        btnStart.setText("开始下载");
        btnStart.setTextSize(15);
        btnStart.setAllCaps(false);
        row2.addView(btnStart, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnCancel = new Button(this);
        btnCancel.setText("取消");
        btnCancel.setTextSize(14);
        btnCancel.setAllCaps(false);
        btnCancel.setVisibility(View.GONE);
        LinearLayout.LayoutParams lpCancel = new LinearLayout.LayoutParams(dp(70),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lpCancel.leftMargin = dp(8);
        row2.addView(btnCancel, lpCancel);

        btnXhs = new Button(this);
        btnXhs.setText("小红书");
        btnXhs.setTextSize(14);
        btnXhs.setAllCaps(false);
        LinearLayout.LayoutParams lpXhs = new LinearLayout.LayoutParams(dp(88),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lpXhs.leftMargin = dp(8);
        row2.addView(btnXhs, lpXhs);

        body.addView(row2, lp2);

        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        row3.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp3.topMargin = dp(12);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        row3.addView(bar, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        percent = new TextView(this);
        percent.setText("0%");
        percent.setTextSize(13);
        percent.setTextColor(Color.parseColor(TXT_SUB));
        percent.setPadding(dp(10), 0, 0, 0);
        row3.addView(percent);
        body.addView(row3, lp3);

        TextView logTitle = new TextView(this);
        logTitle.setText("运行记录");
        logTitle.setTextSize(12);
        logTitle.setTextColor(Color.parseColor(TXT_SUB));
        LinearLayout.LayoutParams lpLogTitle = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpLogTitle.topMargin = dp(14);
        lpLogTitle.bottomMargin = dp(6);
        body.addView(logTitle, lpLogTitle);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.WHITE);
        scroll.setPadding(dp(10), dp(10), dp(10), dp(10));

        log = new TextView(this);
        log.setText("");
        log.setTextSize(11);
        log.setTextColor(Color.parseColor("#40506B"));
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        scroll.addView(log);

        body.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        btnUpdate = new Button(this);
        btnUpdate.setText("更新下载引擎");
        btnUpdate.setTextSize(13);
        btnUpdate.setAllCaps(false);
        LinearLayout.LayoutParams lpUpdate = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpUpdate.topMargin = dp(10);
        body.addView(btnUpdate, lpUpdate);

        TextView foot = new TextView(this);
        foot.setText("文件存到：手机存储 / Download / 快捷下载");
        foot.setTextSize(11);
        foot.setTextColor(Color.parseColor(TXT_SUB));
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(8), 0, 0);
        body.addView(foot);

        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        btnPaste.setOnClickListener(v -> doPaste());
        btnStart.setOnClickListener(v -> doDownload());
        btnCancel.setOnClickListener(v -> doCancel());
        btnUpdate.setOnClickListener(v -> doUpdate());
        btnXhs.setOnClickListener(v -> openXhs());
    }

    private void setStatus(String text, boolean ok) {
        status.setText(text);
        status.setTextColor(Color.parseColor(ok ? "#7EE0A6" : "#FFB4A8"));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void appendLog(String line) {
        String cur = log.getText().toString();
        String next = cur.isEmpty() ? line : cur + "\n" + line;
        String[] arr = next.split("\n");
        if (arr.length > 220) {
            StringBuilder sb = new StringBuilder();
            for (int i = arr.length - 200; i < arr.length; i++) {
                sb.append(arr[i]).append('\n');
            }
            next = sb.toString();
        }
        log.setText(next);
    }

    // ---------------- 引擎 ----------------

    private void startInit() {
        setStatus("正在准备下载引擎（第一次要十几秒）…", false);
        new Thread(() -> {
            try {
                prepareFFmpeg();
                YoutubeDL.INSTANCE.init(getApplicationContext());
                String v = null;
                try {
                    v = YoutubeDL.INSTANCE.versionName(getApplicationContext());
                } catch (Throwable ignored) {
                }
                if (v == null || v.trim().isEmpty()) v = "未知";
                final String fv = v;
                ready = true;
                ui.post(() -> {
                    setStatus("已就绪 · 下载引擎 " + fv, true);
                    appendLog("引擎就绪，贴链接就能下");
                });
            } catch (final Throwable t) {
                ui.post(() -> {
                    setStatus("引擎启动失败", false);
                    appendLog("初始化失败：" + msg(t));
                });
            }
        }, "init").start();
    }

    private void doPaste() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData cd = cm.getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0) {
                    CharSequence s = cd.getItemAt(0).coerceToText(this);
                    if (s != null && s.length() > 0) {
                        String t = extractUrl(s.toString());
                        input.setText(t);
                        input.setSelection(t.length());
                        return;
                    }
                }
            }
            toast("剪贴板里没有链接");
        } catch (Throwable t) {
            toast("读剪贴板失败");
        }
    }

    /** 从一段分享文案里挑出第一条 http 链接。 */
    private String extractUrl(String raw) {
        int i = raw.indexOf("http");
        if (i < 0) return raw.trim();
        int j = i;
        while (j < raw.length()) {
            char c = raw.charAt(j);
            if (c == ' ' || c == '\n' || c == '\t' || c == '"' || c == '\uFF0C' || c == '\u3002') break;
            j++;
        }
        return raw.substring(i, j);
    }

    private void fromShare(Intent intent) {
        try {
            if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
                String s = intent.getStringExtra(Intent.EXTRA_TEXT);
                if (s != null && s.length() > 0) {
                    String u = extractUrl(s);
                    input.setText(u);
                    input.setSelection(u.length());
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private File outDir() {
        File base = getExternalFilesDir(null);
        if (base == null) base = getFilesDir();
        File dir = new File(base, OUT_DIR);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /**
     * 库只自己解压 python，不解压 ffmpeg 包（libffmpeg.zip.so）。
     * 而 libffmpeg.so 动态链接到 libav* 和 libsw* 那一堆，所以要把包解开到
     * noBackupFilesDir/youtubedl-android/packages/ffmpeg，库设的
     * LD_LIBRARY_PATH 才找得到；否则高清合并会失败、只能下单文件。
     */
    private void prepareFFmpeg() {
        try {
            File pkg = new File(getNoBackupFilesDir(), "youtubedl-android/packages/ffmpeg");
            File libDir = new File(pkg, "usr/lib");
            File[] have = libDir.listFiles();
            if (have != null && have.length > 20) return;
            libDir.mkdirs();

            File zip = new File(getApplicationInfo().nativeLibraryDir, "libffmpeg.zip.so");
            if (!zip.exists()) return;

            byte[] buf = new byte[64 * 1024];
            java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(
                    new java.io.BufferedInputStream(new FileInputStream(zip)));
            java.util.zip.ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String name = e.getName();
                if (name.endsWith("/")) continue;
                File out = new File(pkg, name);
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                OutputStream os = new FileOutputStream(out);
                try {
                    int n;
                    while ((n = zin.read(buf)) > 0) os.write(buf, 0, n);
                } finally {
                    os.close();
                }
                out.setReadable(true, false);
                out.setExecutable(true, false);
            }
            zin.close();

            // zip 里 libavcodec.so.61 这类是符号链接占位（内容就是目标文件名），换成真文件
            File[] libs = libDir.listFiles();
            if (libs != null) {
                for (File f : libs) {
                    if (!f.isFile() || f.length() <= 0 || f.length() >= 80) continue;
                    String txt = readSmall(f);
                    if (txt == null) continue;
                    txt = txt.trim();
                    if (txt.length() == 0 || txt.indexOf('\u0000') >= 0 || !txt.contains(".so")) continue;
                    File target = new File(libDir, new File(txt).getName());
                    if (target.exists() && target.length() > 80 && !target.equals(f)) {
                        copyFile(target, f);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private String readSmall(File f) {
        try {
            InputStream in = new FileInputStream(f);
            byte[] b = new byte[80];
            int n;
            try {
                n = in.read(b);
            } finally {
                in.close();
            }
            if (n <= 0) return null;
            return new String(b, 0, n, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private void copyFile(File src, File dst) {
        try {
            InputStream in = new FileInputStream(src);
            OutputStream os = new FileOutputStream(dst);
            try {
                copyStream(in, os);
            } finally {
                in.close();
                os.close();
            }
        } catch (Throwable ignored) {
        }
    }

    // ---------------- 小红书 ----------------

    /** 开抓取窗口：把输入框里的链接带进去，没有就用探索页。 */
    private void openXhs() {
        if (!ready) {
            toast("引擎还在准备，稍等一下");
            return;
        }
        if (busy) {
            toast("这单还没完");
            return;
        }
        String cur = input.getText().toString().trim();
        Intent it = new Intent(this, XhsActivity.class);
        if (cur.startsWith("http")) it.putExtra("url", cur);
        startActivityForResult(it, REQ_XHS);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_XHS || res != RESULT_OK || data == null) return;
        ArrayList<String> urls = data.getStringArrayListExtra("urls");
        if (urls == null || urls.isEmpty()) return;
        input.setText(urls.get(0));
        input.setSelection(urls.get(0).length());
        beginXhs(urls);
    }

    /** 小红书直链：逐个试，成功一个就停。 */
    private void beginXhs(final ArrayList<String> urls) {
        busy = true;
        btnStart.setEnabled(false);
        btnCancel.setVisibility(View.VISIBLE);
        bar.setProgress(0);
        percent.setText("0%");
        appendLog("----------");
        appendLog("小红书直链：" + urls.size() + " 个候选");

        final String template = new File(outDir(), "%(title).80s.%(ext)s").getAbsolutePath();
        final long before = System.currentTimeMillis();

        new Thread(() -> {
            File got = null;
            for (String u : urls) {
                if (got != null) break;
                final String one = u;
                ui.post(() -> appendLog("试：" + one));
                try {
                    got = runDirect(one, template, before);
                } catch (final Throwable t) {
                    ui.post(() -> appendLog("这个地址不行：" + msg(t)));
                }
            }
            if (got != null) {
                final File f = got;
                ui.post(() -> appendLog("下载完成：" + f.getName()));
                exportToDownloads(f);
            } else {
                ui.post(() -> appendLog("候选地址全失败，回抓取窗口再试一次"));
            }
            final boolean ok = got != null;
            busy = false;
            ui.post(() -> {
                btnStart.setEnabled(true);
                btnCancel.setVisibility(View.GONE);
                if (ok) bar.setProgress(100);
            });
        }, "xhs").start();
    }

    /** 直接下 http 直链（带 Referer，小红书 CDN 才给）。 */
    private File runDirect(String url, String template, long before) throws Throwable {
        YoutubeDLRequest req = new YoutubeDLRequest(url);
        req.addOption("-o", template);
        req.addOption("--no-mtime");
        req.addOption("--newline");
        req.addOption("--add-header", "Referer:https://www.xiaohongshu.com/");
        req.addOption("--add-header", "User-Agent:" + UA_MOBILE);
        req.addOption("--retries", 5);
        req.addOption("--fragment-retries", 5);
        YoutubeDL.INSTANCE.execute(req, PROCESS_ID, progressCb());
        return newest(outDir(), before);
    }

    private void doDownload() {
        if (!ready) {
            toast("引擎还在准备，稍等一下");
            return;
        }
        if (busy) {
            toast("这单还没完");
            return;
        }
        String url = input.getText().toString().trim();
        if (url.isEmpty()) {
            toast("先粘贴一个链接");
            return;
        }
        if (!url.startsWith("http")) {
            toast("链接要以 http 开头");
            return;
        }

        busy = true;
        btnStart.setEnabled(false);
        btnCancel.setVisibility(View.VISIBLE);
        bar.setProgress(0);
        percent.setText("0%");
        appendLog("----------");
        appendLog("开始：" + url);

        final File dir = outDir();
        final String template = new File(dir, "%(title).80s.%(ext)s").getAbsolutePath();
        final long before = System.currentTimeMillis();

        new Thread(() -> {
            File result = null;
            try {
                result = runOnce(url, dir, template, before, true);
            } catch (final Throwable t) {
                ui.post(() -> appendLog("高清合并没成功：" + msg(t)));
            }

            if (result == null) {
                ui.post(() -> appendLog("改用单文件格式再试一次…"));
                try {
                    result = runOnce(url, dir, template, before, false);
                } catch (final Throwable t2) {
                    ui.post(() -> {
                        appendLog("还是不行：" + msg(t2));
                        appendLog("补救：点「更新下载引擎」后再试");
                    });
                }
            }

            if (result != null) {
                final File f = result;
                ui.post(() -> appendLog("下载完成：" + f.getName()));
                exportToDownloads(f);
            } else {
                ui.post(() -> appendLog("没下到文件，可能是这个链接不支持"));
            }

            final boolean got = (result != null);
            busy = false;
            ui.post(() -> {
                btnStart.setEnabled(true);
                btnCancel.setVisibility(View.GONE);
                if (got) bar.setProgress(100);
            });
        }, "download").start();
    }

    /** 跑一次 yt-dlp：highQuality 优先分离流并合并，false 退到单文件。 */
    private File runOnce(String url, File dir, String template, long before,
                         boolean highQuality) throws Throwable {
        YoutubeDLRequest req = new YoutubeDLRequest(url);
        req.addOption("-o", template);
        req.addOption("--no-mtime");
        req.addOption("--newline");
        req.addOption("--no-playlist");
        if (highQuality) {
            req.addOption("-f", "bv*+ba/b");
            req.addOption("--merge-output-format", "mp4");
        } else {
            req.addOption("-f", "b");
        }
        req.addOption("--retries", 5);
        req.addOption("--fragment-retries", 5);

        YoutubeDL.INSTANCE.execute(req, PROCESS_ID, progressCb());
        return newest(dir, before);
    }

    /** 进度与日志回调（Kotlin 的函数类型，Java 侧用 Function3）。 */
    private Function3<Float, Long, String, Unit> progressCb() {
        return new Function3<Float, Long, String, Unit>() {
            @Override
            public Unit invoke(Float progress, Long eta, String line) {
                if (progress != null && progress >= 0f) {
                    final int p = (int) (progress * 100f);
                    ui.post(() -> {
                        bar.setProgress(p);
                        percent.setText(p + "%");
                    });
                }
                if (line != null && line.trim().length() > 0) {
                    final String l = line.trim();
                    ui.post(() -> appendLog(l));
                }
                return Unit.INSTANCE;
            }
        };
    }

    private void doCancel() {
        try {
            boolean ok = YoutubeDL.INSTANCE.destroyProcessById(PROCESS_ID);
            appendLog(ok ? "已取消" : "没找到在跑的任务");
        } catch (Throwable t) {
            appendLog("取消失败：" + msg(t));
        }
    }

    private void doUpdate() {
        if (busy) {
            toast("等这单下完再更新");
            return;
        }
        if (!ready) {
            toast("引擎还没准备好");
            return;
        }
        btnUpdate.setEnabled(false);
        appendLog("----------");
        appendLog("检查引擎更新…");
        new Thread(() -> {
            try {
                YoutubeDL.UpdateStatus st = YoutubeDL.INSTANCE.updateYoutubeDL(
                        getApplicationContext(), YoutubeDL.UpdateChannel._STABLE);
                String v = null;
                try {
                    v = YoutubeDL.INSTANCE.versionName(getApplicationContext());
                } catch (Throwable ignored) {
                }
                if (v == null || v.trim().isEmpty()) v = "未知";
                final String fv = v;
                final boolean uptodate = st == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE;
                ui.post(() -> {
                    appendLog(uptodate ? ("已是最新版 · " + fv) : ("更新完成 · " + fv));
                    setStatus("已就绪 · 下载引擎 " + fv, true);
                });
            } catch (final Throwable t) {
                ui.post(() -> appendLog("更新失败：" + msg(t)));
            } finally {
                ui.post(() -> btnUpdate.setEnabled(true));
            }
        }, "update").start();
    }

    // ---------------- 落盘 ----------------

    private File newest(File dir, long after) {
        File[] files = dir.listFiles();
        if (files == null) return null;
        File best = null;
        for (File f : files) {
            if (!f.isFile()) continue;
            if (f.lastModified() < after - 2000L) continue;
            if (f.length() <= 0) continue;
            if (best == null || f.lastModified() > best.lastModified()) best = f;
        }
        return best;
    }

    private void exportToDownloads(File src) {
        final String name = src.getName();
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mimeOf(name));
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH,
                        Environment.DIRECTORY_DOWNLOADS + "/" + OUT_DIR);
                Uri uri = getContentResolver()
                        .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new IllegalStateException("系统没给下载目录的写入位置");
                try (OutputStream os = getContentResolver().openOutputStream(uri);
                     InputStream in = new FileInputStream(src)) {
                    copyStream(in, os);
                }
                ui.post(() -> appendLog("已保存：手机存储/Download/" + OUT_DIR + "/" + name));
            } else {
                File destDir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS), OUT_DIR);
                if (!destDir.exists()) destDir.mkdirs();
                File dest = new File(destDir, name);
                try (InputStream in = new FileInputStream(src);
                     OutputStream os = new FileOutputStream(dest)) {
                    copyStream(in, os);
                }
                MediaScannerConnection.scanFile(this, new String[]{dest.getAbsolutePath()},
                        new String[]{mimeOf(name)}, null);
                ui.post(() -> appendLog("已保存：" + dest.getAbsolutePath()));
            }
        } catch (final Throwable t) {
            ui.post(() -> {
                appendLog("转存到下载目录失败：" + msg(t));
                appendLog("原文件在 App 私有目录：" + src.getAbsolutePath());
            });
        }
    }

    private void copyStream(InputStream in, OutputStream os) throws Exception {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        os.flush();
    }

    private String mimeOf(String n) {
        String s = n.toLowerCase(Locale.US);
        if (s.endsWith(".mp4") || s.endsWith(".m4v")) return "video/mp4";
        if (s.endsWith(".webm")) return "video/webm";
        if (s.endsWith(".mkv")) return "video/x-matroska";
        if (s.endsWith(".mov")) return "video/quicktime";
        if (s.endsWith(".mp3")) return "audio/mpeg";
        if (s.endsWith(".m4a")) return "audio/mp4";
        if (s.endsWith(".jpg") || s.endsWith(".jpeg")) return "image/jpeg";
        if (s.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    private void askStorageIfOld() {
        try {
            if (Build.VERSION.SDK_INT < 29
                    && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 7);
            }
        } catch (Throwable ignored) {
        }
    }

    private String msg(Throwable t) {
        String m = t.getMessage();
        if (m == null || m.isEmpty()) m = t.toString();
        if (m.length() > 500) m = m.substring(0, 500) + "…";
        return m;
    }
}
