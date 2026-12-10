package pt.meucarro.launcher;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

/**
 * A nossa barra de volume: aparece em baixo ao meio quando se roda o botão do volume,
 * no mesmo sítio da barra azul do rádio (se ficar por cima, tapa-a).
 * Com autorização "mostrar sobre outras apps" aparece em qualquer ecrã; sem ela, só nos ecrãs do Launcher.
 */
public final class VolumeBar {

    private VolumeBar() {
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Activity resumed;
    private static BarView view;
    private static boolean inWindowManager;
    private static ViewGroup inActivity;
    private static final Runnable HIDE = VolumeBar::hide;

    public static boolean enabled(Context c) {
        return c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getBoolean("volume_bar", true);
    }

    public static void setEnabled(Context c, boolean on) {
        c.getSharedPreferences("launcher", Context.MODE_PRIVATE).edit().putBoolean("volume_bar", on).apply();
    }

    public static boolean canOverlay(Context c) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c);
    }

    /** Fica a saber qual é o ecrã do Launcher que está à frente (para mostrar a barra sem autorização). */
    static void track(Context c) {
        try {
            ((Application) c.getApplicationContext()).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityResumed(Activity a) {
                    resumed = a;
                }

                @Override
                public void onActivityPaused(Activity a) {
                    if (resumed == a) resumed = null;
                    if (inActivity != null) hide();
                }

                @Override
                public void onActivityCreated(Activity a, Bundle b) {
                }

                @Override
                public void onActivityStarted(Activity a) {
                }

                @Override
                public void onActivityStopped(Activity a) {
                }

                @Override
                public void onActivitySaveInstanceState(Activity a, Bundle b) {
                }

                @Override
                public void onActivityDestroyed(Activity a) {
                }
            });
        } catch (Exception ignored) {
        }
    }

    /** O volume mudou: mostra a barra durante 2,5 s. */
    public static void show(Context context, int value, int max) {
        if (!enabled(context)) return;
        MAIN.post(() -> {
            Context app = context.getApplicationContext();
            if (view == null) view = new BarView(app);
            view.animate().cancel(); // se estava a desaparecer, fica
            view.set(value, max, Ui.effectiveAccent(app, MediaHub.get(app)));
            try {
                if (canOverlay(app)) {
                    WindowManager wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
                    // Volta a pôr a janela por cima de tudo (por cima da barra do rádio, se der)
                    if (inWindowManager) wm.removeViewImmediate(view);
                    detachFromActivity();
                    float s = app.getResources().getDisplayMetrics().heightPixels / 600f;
                    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                            Math.round(640 * s), Math.round(150 * s),
                            Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                                    : WindowManager.LayoutParams.TYPE_PHONE,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                            PixelFormat.TRANSLUCENT);
                    lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                    view.scale = s;
                    wm.addView(view, lp);
                    inWindowManager = true;
                } else if (resumed != null) {
                    ViewGroup decor = (ViewGroup) resumed.getWindow().getDecorView();
                    if (inActivity != decor) {
                        detachFromActivity();
                        float s = decor.getHeight() / 600f;
                        view.scale = s > 0 ? s : 1f;
                        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(640 * view.scale),
                                Math.round(150 * view.scale), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                        decor.addView(view, lp);
                        inActivity = decor;
                    }
                    view.bringToFront();
                } else {
                    return;
                }
                view.setAlpha(1f);
                MAIN.removeCallbacks(HIDE);
                MAIN.postDelayed(HIDE, 2500);
            } catch (Exception e) {
                AudioLog.add("Barra de volume: " + e);
            }
        });
    }

    private static void detachFromActivity() {
        if (inActivity != null && view != null) {
            try {
                inActivity.removeView(view);
            } catch (Exception ignored) {
            }
        }
        inActivity = null;
    }

    private static void hide() {
        if (view == null) return;
        view.animate().alpha(0f).setDuration(250).withEndAction(() -> {
            try {
                if (inWindowManager) {
                    ((WindowManager) view.getContext().getSystemService(Context.WINDOW_SERVICE)).removeViewImmediate(view);
                }
            } catch (Exception ignored) {
            }
            inWindowManager = false;
            detachFromActivity();
        }).start();
    }

    /** Desenho: painel escuro colado ao fundo, altifalante, barra com a cor da música e o número. */
    private static final class BarView extends View {
        float scale = 1f;
        private int value, max = 30, accent = 0xFF5EEAD4;
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();

        BarView(Context c) {
            super(c);
            bg.setColor(0xF516191F);
            line.setColor(0xFF2C313A);
            line.setStyle(Paint.Style.STROKE);
            track.setColor(0xFF2A2F37);
            num.setTypeface(Ui.font(c, "700"));
            num.setTextAlign(Paint.Align.RIGHT);
            lbl.setTypeface(Ui.font(c, "600"));
            lbl.setColor(0xFF9AA0A6);
            lbl.setLetterSpacing(0.14f);
            icon.setColor(0xFFF2F3F5);
        }

        void set(int v, int m, int a) {
            value = v;
            max = Math.max(1, m);
            accent = a;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = scale, w = getWidth(), h = getHeight();
            // Painel com os cantos de cima redondos, colado ao fundo do ecrã
            float rad = 34 * s;
            path.reset();
            path.addRoundRect(new RectF(0, 0, w, h + rad), rad, rad, Path.Direction.CW);
            c.drawPath(path, bg);
            line.setStrokeWidth(Math.max(1, s));
            c.drawPath(path, line);

            float cy = h * 0.47f;
            lbl.setTextSize(14 * s);
            c.drawText("VOLUME", 40 * s, cy - 30 * s, lbl);
            // Altifalante
            float ix = 40 * s;
            path.reset();
            path.moveTo(ix, cy - 8 * s);
            path.lineTo(ix + 9 * s, cy - 8 * s);
            path.lineTo(ix + 20 * s, cy - 18 * s);
            path.lineTo(ix + 20 * s, cy + 18 * s);
            path.lineTo(ix + 9 * s, cy + 8 * s);
            path.lineTo(ix, cy + 8 * s);
            path.close();
            icon.setStyle(Paint.Style.FILL);
            c.drawPath(path, icon);
            icon.setStyle(Paint.Style.STROKE);
            icon.setStrokeWidth(3 * s);
            icon.setStrokeCap(Paint.Cap.ROUND);
            if (value > 0) {
                r.set(ix + 14 * s, cy - 12 * s, ix + 38 * s, cy + 12 * s);
                c.drawArc(r, -50, 100, false, icon);
            }
            if (value > max / 2) {
                r.set(ix + 10 * s, cy - 20 * s, ix + 50 * s, cy + 20 * s);
                c.drawArc(r, -50, 100, false, icon);
            }
            // Barra
            float x0 = 112 * s, x1 = w - 112 * s, bh = 14 * s;
            r.set(x0, cy - bh / 2, x1, cy + bh / 2);
            c.drawRoundRect(r, bh / 2, bh / 2, track);
            float f = Math.max(0f, Math.min(1f, value / (float) max));
            if (f > 0) {
                fill.setColor(accent);
                r.set(x0, cy - bh / 2, x0 + Math.max(bh, (x1 - x0) * f), cy + bh / 2);
                c.drawRoundRect(r, bh / 2, bh / 2, fill);
            }
            // Número
            num.setColor(accent);
            num.setTextSize(40 * s);
            c.drawText(String.valueOf(value), w - 36 * s, cy + 14 * s, num);
        }
    }
}
