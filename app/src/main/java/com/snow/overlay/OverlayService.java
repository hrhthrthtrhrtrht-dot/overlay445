package com.snow.overlay;

import android.app.Service;
import android.app.usage.*;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Random;

public class OverlayService extends Service {
    static final String GAME = "com.axlebolt.standoff2";
    WindowManager wm;
    Visuals visuals;
    TextView button;
    LinearLayout menu;
    boolean cross = true, snow = true, inGame = false, menuOpen = false;
    int style = 0, color = 0;
    final int[] colors = {Color.GREEN, Color.RED, Color.CYAN, Color.YELLOW, Color.MAGENTA, Color.WHITE};
    long lastCheck = System.currentTimeMillis() - 3600000;
    final Handler handler = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        visuals = new Visuals();
        WindowManager.LayoutParams full = params(-1, -1, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        full.alpha = 0.8f; // потрібно, щоб дотики проходили в гру на Android 12+
        if (Build.VERSION.SDK_INT >= 28) full.layoutInDisplayCutoutMode = 1;
        wm.addView(visuals, full);

        button = item("❄", v -> { menuOpen = true; refresh(); });
        WindowManager.LayoutParams b = params(-2, -2, 0);
        b.gravity = Gravity.TOP | Gravity.LEFT;
        b.y = 150;
        wm.addView(button, b);

        menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(24, 24, 24, 24);
        menu.setBackground(box(0xEE10141F));
        menu.addView(item("Приціл: вкл / викл", v -> cross = !cross));
        menu.addView(item("Сніг: вкл / викл", v -> snow = !snow));
        menu.addView(item("Форма прицілу", v -> style = (style + 1) % 3));
        menu.addView(item("Колір прицілу", v -> color = (color + 1) % colors.length));
        menu.addView(item("Закрити меню", v -> { menuOpen = false; refresh(); }));
        menu.addView(item("Вимкнути програму", v -> stopSelf()));
        wm.addView(menu, params(-2, -2, 0));

        refresh();
        handler.post(frame);
        handler.post(watch);
    }

    WindowManager.LayoutParams params(int w, int h, int extra) {
        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        return new WindowManager.LayoutParams(w, h, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | extra, PixelFormat.TRANSLUCENT);
    }

    GradientDrawable box(int c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(c);
        d.setCornerRadius(24);
        d.setStroke(2, 0xFF5AC8FA);
        return d;
    }

    TextView item(String text, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(16);
        t.setGravity(Gravity.CENTER);
        t.setPadding(32, 18, 32, 18);
        t.setBackground(box(0xDD1C2436));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, 6, 0, 6);
        t.setLayoutParams(p);
        t.setOnClickListener(l);
        return t;
    }

    void refresh() {
        visuals.setVisibility(inGame ? View.VISIBLE : View.GONE);
        button.setVisibility(inGame && !menuOpen ? View.VISIBLE : View.GONE);
        menu.setVisibility(inGame && menuOpen ? View.VISIBLE : View.GONE);
    }

    final Runnable frame = new Runnable() {
        public void run() {
            if (inGame) visuals.invalidate();
            handler.postDelayed(this, 33);
        }
    };

    // показує оверлей тільки коли відкритий Standoff 2
    final Runnable watch = new Runnable() {
        public void run() {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            UsageEvents events = usm.queryEvents(lastCheck, now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) inGame = GAME.equals(e.getPackageName());
            }
            lastCheck = now;
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    class Visuals extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Random r = new Random();
        final float[][] flakes = new float[100][4];

        Visuals() {
            super(OverlayService.this);
            for (float[] f : flakes) {
                f[0] = r.nextFloat(); f[1] = r.nextFloat();
                f[2] = 2 + r.nextFloat() * 3; f[3] = .002f + r.nextFloat() * .004f;
            }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = w / 2, y = h / 2;
            if (snow) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.WHITE);
                for (float[] f : flakes) {
                    f[1] += f[3];
                    if (f[1] > 1) { f[1] = 0; f[0] = r.nextFloat(); }
                    c.drawCircle(f[0] * w, f[1] * h, f[2], p);
                }
            }
            if (!cross) return;
            p.setColor(colors[color]);
            p.setStrokeWidth(3);
            if (style == 1) { p.setStyle(Paint.Style.FILL); c.drawCircle(x, y, 5, p); return; }
            c.drawLine(x - 18, y, x - 6, y, p);
            c.drawLine(x + 6, y, x + 18, y, p);
            c.drawLine(x, y - 18, x, y - 6, p);
            c.drawLine(x, y + 6, x, y + 18, p);
            if (style == 2) { p.setStyle(Paint.Style.STROKE); c.drawCircle(x, y, 14, p); }
        }
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        wm.removeView(visuals);
        wm.removeView(button);
        wm.removeView(menu);
        super.onDestroy();
    }
}
