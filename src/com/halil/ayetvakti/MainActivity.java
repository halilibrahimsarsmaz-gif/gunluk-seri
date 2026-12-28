package com.halil.ayetvakti;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private float dp;
    private ScrollView scroll;
    private ImageView preview;
    private TextView title, subtitle, status, mainBtn, prevBtn, shareBtn, nextBtn, mixBtn, upBtn, downBtn, posLabel, modeBtn, keepBtn, notifyBtn, batteryBtn, themeLabel, note;
    private LinearLayout chips;
    private int previewSeq = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        buildUi();
        refresh();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            boolean fresh = Engine.refreshData(app, true);
            if (fresh) {
                ui.post(this::refresh);
                if (Engine.isActive(app)) {
                    try { Engine.applyNow(app); } catch (Throwable ignored) {}
                }
            }
        }).start();
    }

    private void buildUi() {
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(px(22), px(36), px(22), px(28));
        scroll.addView(root, new FrameLayout.LayoutParams(-1, -2));

        title = text("Ayet Vakti", 30, true);
        title.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        root.addView(title);

        subtitle = text("Kilit ekranında ayet, siyer ve sahabe hayatı,\nBursa namaz vakitleri ve hava durumu.", 15, false);
        subtitle.setPadding(0, px(6), 0, px(22));
        root.addView(subtitle);

        Point s = Engine.screenSize(this);
        int pw = (int) (getResources().getDisplayMetrics().widthPixels * 0.62f);
        int ph = (int) (pw * (s.y / (float) s.x));
        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_XY);
        preview.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(26));
            }
        });
        preview.setClipToOutline(true);
        preview.setElevation(px(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(pw, ph);
        lp.bottomMargin = px(18);
        root.addView(preview, lp);

        status = text("", 14, false);
        status.setPadding(0, 0, 0, px(16));
        root.addView(status);

        mainBtn = button();
        mainBtn.setOnClickListener(v -> toggle());
        root.addView(mainBtn, btnLp(0));

        prevBtn = small("‹ Önceki", v -> step(-1));
        shareBtn = small("Paylaş", v -> share());
        nextBtn = small("Sonraki ›", v -> step(1));
        root.addView(row(prevBtn, shareBtn, nextBtn), btnLp(10));

        posLabel = text("Yazının yeri: saatin hemen altına gelsin", 13, false);
        posLabel.setPadding(0, px(18), 0, px(2));
        root.addView(posLabel);
        upBtn = small("▲ Yukarı", v -> shift(-Engine.TOP_STEP));
        downBtn = small("▼ Aşağı", v -> shift(Engine.TOP_STEP));
        root.addView(row(upBtn, downBtn), btnLp(6));

        mixBtn = button();
        mixBtn.setTextSize(14);
        mixBtn.setOnClickListener(v -> cycleMix());
        root.addView(mixBtn, btnLp(18));

        modeBtn = button();
        modeBtn.setTextSize(14);
        modeBtn.setOnClickListener(v -> toggleMode());
        root.addView(modeBtn, btnLp(10));

        keepBtn = button();
        keepBtn.setTextSize(14);
        keepBtn.setOnClickListener(v -> cycleKeep());
        root.addView(keepBtn, btnLp(10));

        notifyBtn = button();
        notifyBtn.setTextSize(14);
        notifyBtn.setOnClickListener(v -> toggleNotify());
        root.addView(notifyBtn, btnLp(10));

        themeLabel = text("Tema", 13, true);
        themeLabel.setLetterSpacing(0.2f);
        themeLabel.setPadding(0, px(26), 0, px(10));
        root.addView(themeLabel);

        chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        for (int i = 0; i < Renderer.THEMES.length; i++) {
            final int idx = i;
            View chip = new View(this);
            chip.setContentDescription(Renderer.THEME_NAMES[i]);
            chip.setOnClickListener(v -> setThemeIdx(idx));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(px(44), px(44));
            cp.leftMargin = px(7);
            cp.rightMargin = px(7);
            chips.addView(chip, cp);
        }
        root.addView(chips);

        batteryBtn = button();
        batteryBtn.setText("Pil kısıtlamasını kaldır (önerilir)");
        batteryBtn.setOnClickListener(v -> askBattery());
        root.addView(batteryBtn, btnLp(28));

        note = text("Yazılar yalnızca kilit ekranı duvar kâğıdına yazılır; ana ekranınız değişmez. "
                + "Toplam " + AyetData.ALL.length + " ayet, " + SiyerData.SIYER.length + " siyer ve "
                + SiyerData.SAHABE.length + " sahabe bilgisi var; bir liste bitmeden aynısı tekrar gelmez.\n\n"
                + "Önizlemedeki soluk saat yalnızca örnektir. Telefonun saatini küçültmek için kilit ekranına basılı tutun, saate dokunup boyutunu küçültün.\n\n"
                + "Namaz vakitleri Diyanet'in Bursa (merkez) vakitleridir; ayda bir internetten alınır. "
                + "Hava durumu saatte bir yenilenir (Open-Meteo).\n\n"
                + "Samsung'da: Ayarlar › Kilit ekranı'nda \"Dinamik kilit ekranı\" veya \"Kilit ekranı duvar kâğıdı servisleri\" açıksa kapatın; yoksa ayetin üstüne yazabilir.\n\n"
                + "Mealler ve tırnak içindeki sözler anlam aktarımıdır; bazı ayetlerin yalnızca bir bölümü verilmiştir.", 12.5f, false);
        note.setPadding(px(6), px(22), px(6), 0);
        note.setLineSpacing(0, 1.15f);
        root.addView(note);

        setContentView(scroll);
    }

    private void refresh() {
        int th = Engine.theme(this);
        int[] t = Renderer.THEMES[th];
        boolean light = Renderer.isLight(th);
        boolean active = Engine.isActive(this);

        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{t[0], t[1]});
        scroll.setBackground(bg);
        Window w = getWindow();
        w.setStatusBarColor(t[0]);
        w.setNavigationBarColor(t[1]);
        int sysFlags = 0;
        if (light) sysFlags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(sysFlags);

        title.setTextColor(t[3]);
        subtitle.setTextColor(Renderer.alpha(t[3], 190));
        status.setTextColor(Renderer.alpha(t[3], 220));
        themeLabel.setTextColor(t[2]);
        note.setTextColor(Renderer.alpha(t[3], 150));

        if (active) {
            if (Engine.onScreen(this)) {
                status.setText("● Açık  ·  ekranı her açışınızda yeni yazı");
            } else {
                String at = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(Engine.nextHour()));
                status.setText("● Açık  ·  sıradaki yazı " + at + "'de");
            }
            mainBtn.setText("Durdur");
            styleSecondary(mainBtn, t);
        } else {
            status.setText("○ Kapalı");
            mainBtn.setText("Kilit ekranına uygula ve başlat");
            stylePrimary(mainBtn, t);
        }
        for (TextView b : new TextView[]{prevBtn, shareBtn, nextBtn, upBtn, downBtn, mixBtn}) styleSecondary(b, t);
        posLabel.setTextColor(Renderer.alpha(t[3], 190));
        int mix = Engine.mix(this);
        mixBtn.setText("İçerik: " + (mix == 0 ? "ayet, siyer ve sahabe" : mix == 1 ? "yalnız ayet" : "yalnız siyer ve sahabe") + "  (dokun: değiştir)");
        styleSecondary(modeBtn, t);
        styleSecondary(keepBtn, t);
        styleSecondary(notifyBtn, t);
        notifyBtn.setText(Engine.notify(this)
                ? "Vakit bildirimleri: açık ✓  (girişte ve çıkışa " + Engine.WARN_MIN + " dk kala)"
                : "Vakit bildirimleri: kapalı  (dokun: aç)");
        int ks = Engine.keepSeconds(this);
        keepBtn.setText(ks > 0
                ? "Okuma süresi: ekran " + ks + " sn açık kalır  (dokun: değiştir)"
                : "Okuma süresi: telefonun kendi ayarı  (dokun: değiştir)");
        modeBtn.setText(Engine.onScreen(this)
                ? "Değişim: her ekran açılışında ✓  (dokun: sadece saat başı)"
                : "Değişim: sadece saat başı ✓  (dokun: her ekran açılışında)");
        styleSecondary(batteryBtn, t);
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        batteryBtn.setVisibility(pm.isIgnoringBatteryOptimizations(getPackageName()) ? View.GONE : View.VISIBLE);

        for (int i = 0; i < chips.getChildCount(); i++) {
            int[] c = Renderer.THEMES[i];
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c[0], c[1]});
            g.setShape(GradientDrawable.OVAL);
            g.setStroke(px(i == th ? 3 : 1), i == th ? t[2] : Renderer.alpha(t[3], 70));
            chips.getChildAt(i).setBackground(g);
        }
        renderPreview();
    }

    private void renderPreview() {
        final int seq = ++previewSeq;
        final AyetData.Ayet a = Engine.current(this);
        final int th = Engine.theme(this);
        final Point s = Engine.screenSize(this);
        final float top = Engine.top(this) / 1000f;
        new Thread(() -> {
            final Bitmap bmp = Renderer.render(a, th, s.x / 2, s.y / 2, Data.now(getApplicationContext()), top, true);
            ui.post(() -> {
                if (seq == previewSeq) preview.setImageBitmap(bmp);
            });
        }).start();
    }

    private void toggle() {
        if (Engine.isActive(this)) {
            Engine.prefs(this).edit().putBoolean("active", false).apply();
            Engine.cancel(this);
            Engine.syncService(this);
            toast("Durduruldu. Kilit ekranındaki son yazı yerinde kalır.");
            refresh();
        } else {
            Engine.prefs(this).edit().putBoolean("active", true).apply();
            Engine.syncService(this);
            applyInBackground("Kilit ekranı güncellendi. Ekranı kapatıp açınca yeni yazı gelecek.");
            refresh();
        }
    }

    private void step(int d) {
        Engine.move(this, d);
        refresh();
        applySoon();
    }

    private void shift(int d) {
        int v = Math.max(Engine.TOP_MIN, Math.min(Engine.TOP_MAX, Engine.top(this) + d));
        Engine.prefs(this).edit().putInt("top", v).apply();
        refresh();
        applySoon();
    }

    private void cycleMix() {
        Engine.prefs(this).edit().putInt("mix", (Engine.mix(this) + 1) % 3).apply();
        refresh();
        applySoon();
    }

    private void share() {
        AyetData.Ayet a = Engine.current(this);
        String body = (a.kind == 0 ? "\u201C" + a.text + "\u201D" : a.text) + "\n\n" + a.ref;
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body);
        startActivity(Intent.createChooser(i, "Paylaş"));
    }

    /** Art arda dokunuşlarda duvar kâğıdını tek seferde günceller. */
    private final Runnable applyTask = () -> {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            try { Engine.applyNow(app); } catch (Throwable ignored) {}
        }).start();
    };

    private void applySoon() {
        ui.removeCallbacks(applyTask);
        if (Engine.isActive(this)) ui.postDelayed(applyTask, 700);
    }

    private void cycleKeep() {
        int cur = Engine.keepSeconds(this);
        int[] o = Engine.KEEP_OPTIONS;
        int next = o[0];
        for (int i = 0; i < o.length; i++) if (o[i] == cur) { next = o[(i + 1) % o.length]; break; }
        Engine.prefs(this).edit().putInt("keepSec", next).apply();
        refresh();
        toast(next > 0 ? "Kilit ekranı " + next + " saniye açık kalacak." : "Telefonun kendi ekran süresi kullanılacak.");
    }

    private void toggleNotify() {
        boolean on = !Engine.notify(this);
        Engine.prefs(this).edit().putBoolean("notify", on).apply();
        refresh();
        toast(on ? "Vakit girince ve çıkmasına " + Engine.WARN_MIN + " dk kala haber verilecek." : "Vakit bildirimleri kapatıldı.");
    }

    private void toggleMode() {
        boolean on = !Engine.onScreen(this);
        Engine.prefs(this).edit().putBoolean("onScreen", on).apply();
        Engine.syncService(this);
        refresh();
        toast(on ? "Ekranı her açışınızda yeni yazı gelecek." : "Yazı sadece saat başı değişecek.");
    }

    private void setThemeIdx(int i) {
        if (i == Engine.theme(this)) return;
        Engine.prefs(this).edit().putInt("theme", i).apply();
        refresh();
        if (Engine.isActive(this)) applyInBackground("Tema: " + Renderer.THEME_NAMES[i]);
    }

    private void applyInBackground(final String okMsg) {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            String msg = okMsg;
            try {
                Engine.refreshData(app, true);
                Engine.applyNow(app);
                Engine.scheduleNext(app);
                Engine.scheduleVakit(app);
            } catch (Throwable e) {
                msg = "Duvar kâğıdı ayarlanamadı: " + e.getMessage();
            }
            final String m = msg;
            ui.post(() -> toast(m));
        }).start();
    }

    private void askBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (ActivityNotFoundException ignored) {
                toast("Ayarlar › Uygulamalar › Ayet Vakti › Pil › Kısıtlanmamış");
            }
        }
    }

    // --- küçük yardımcılar ---

    private TextView text(String s, float sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setGravity(Gravity.CENTER);
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return tv;
    }

    private TextView button() {
        TextView b = new TextView(this);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(16);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setPadding(px(18), px(15), px(18), px(15));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    private TextView small(String s, View.OnClickListener l) {
        TextView b = button();
        b.setText(s);
        b.setTextSize(15);
        b.setPadding(px(6), px(13), px(6), px(13));
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout row(View... vs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < vs.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) p.leftMargin = px(8);
            r.addView(vs[i], p);
        }
        return r;
    }

    private LinearLayout.LayoutParams btnLp(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(topDp);
        return lp;
    }

    private void stylePrimary(TextView b, int[] t) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(30));
        g.setColor(t[2]);
        b.setBackground(g);
        b.setTextColor(t[0]);
    }

    private void styleSecondary(TextView b, int[] t) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(30));
        g.setColor(Renderer.alpha(t[3], 18));
        g.setStroke(px(1), Renderer.alpha(t[2], 150));
        b.setBackground(g);
        b.setTextColor(t[3]);
    }

    private int px(float v) { return Math.round(v * dp); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
