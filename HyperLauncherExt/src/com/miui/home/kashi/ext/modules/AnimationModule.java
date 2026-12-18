package com.miui.home.kashi.ext.modules;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.miui.home.kashi.ext.L;
import com.miui.home.kashi.ext.prefs.Host;
import com.miui.home.kashi.ext.prefs.PrefItem;
import com.miui.home.kashi.ext.prefs.SettingsStore;
import com.miui.home.kashi.ext.ui.Ui;

/**
 * Launcher open/close spring curve preview, presets, and reset (ported from HyperChanger).
 */
public final class AnimationModule {

    private static final String[] PRESET_KEYS = {
            "anim_preset_ios26", "anim_preset_ios_spring", "anim_preset_ios_jelly",
            "anim_preset_snappy", "anim_preset_smooth", "anim_preset_system"
    };
    // {sysSpring, damping%, responseMs, velocity%, maxDurMs, tiltOn, tiltDeg, tiltPower%, cornerScale%, bounce%, speed%}
    private static final int[][] PRESETS = {
            {0,  82, 260, 135, 460, 1, 7, 78, 120, 40, 100}, // iOS 26 Fast & Dynamic
            {0,  86, 340, 100, 560, 1, 5, 85, 100, 35, 100}, // iOS Dynamic Spring
            {0,  78, 400, 115, 640, 1, 6, 82, 108, 60,  95}, // iOS Soft Jelly
            {0,  95, 240, 120, 420, 1, 3, 90, 100, 15, 115}, // Snappy
            {0, 100, 360, 100, 520, 1, 4, 80, 110,  5,  90}, // Silky
            {1,  94, 340, 100, 460, 0, 0, 78, 100, 35, 100}, // System
    };

    public static final Action PREVIEW = new Action() {
        @Override public String value(Host host, PrefItem item) { return null; }
        @Override public void run(Host host, PrefItem item) { showPreview(host); }
    };

    private static final String PREF_CUSTOM = "anim_presets";
    private static final String KEY_ACTIVE_NAME = "anim_preset_name";
    private static final String[] ANIM_VALUE_KEYS = {
            "kashi_anim_sys_spring", "kashi_anim_damping", "kashi_anim_response",
            "kashi_anim_velocity", "kashi_anim_max_dur", "kashi_anim_tilt_on",
            "kashi_anim_tilt_deg", "kashi_anim_tilt_power", "kashi_anim_corner_scale",
            "kashi_anim_bounce", "kashi_anim_speed"
    };

    public static void onSettingChanged(Host host, String key) {
        if (key != null && key.startsWith("kashi_anim_") && !"kashi_anim_enable".equals(key)) {
            host.activity().getSharedPreferences("app", Context.MODE_PRIVATE)
                    .edit().putString(KEY_ACTIVE_NAME, L.s(host.activity(), "anim_preset_custom")).apply();
        }
    }

    public static final Action PRESET = new Action() {
        @Override public String value(Host host, PrefItem item) {
            Context c = host.activity();
            String cur = c.getSharedPreferences("app", Context.MODE_PRIVATE).getString(KEY_ACTIVE_NAME, null);
            return cur != null ? cur : L.s(c, "anim_preset_ios26");
        }

        @Override public void run(Host host, PrefItem item) {
            Context c = host.activity();
            String active = value(host, item);
            List<String> names = new ArrayList<>();
            List<int[]> vals = new ArrayList<>();
            for (int i = 0; i < PRESET_KEYS.length; i++) {
                names.add(L.s(c, PRESET_KEYS[i]));
                vals.add(PRESETS[i]);
            }
            android.content.SharedPreferences cp = c.getSharedPreferences(PREF_CUSTOM, Context.MODE_PRIVATE);
            List<String> customNames = new ArrayList<>(cp.getAll().keySet());
            Collections.sort(customNames, String::compareToIgnoreCase);
            for (String cn : customNames) {
                int[] parsed = parsePreset(cp.getString(cn, null));
                if (parsed != null) { names.add(cn); vals.add(parsed); }
            }
            int sel = names.indexOf(active);
            host.ui().sheet(L.s(c, "m_anim_preset"), names.toArray(new String[0]), null, null, sel, idx -> {
                int[] p = vals.get(idx);
                SettingsStore st = host.store();
                for (int k = 0; k < ANIM_VALUE_KEYS.length; k++) st.put(ANIM_VALUE_KEYS[k], p[k]);
                c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putString(KEY_ACTIVE_NAME, names.get(idx)).apply();
                host.markDirty();
                host.reloadPage();
            }).show();
        }
    };

    public static final Action SAVE_PRESET = new Action() {
        @Override public String value(Host host, PrefItem item) { return null; }
        @Override public void run(Host host, PrefItem item) {
            Context c = host.activity();
            Ui ui = host.ui();
            Dialog d = new Dialog(c);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout root = new LinearLayout(c);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(16));
            root.setBackground(ui.round(ui.card, 22));

            TextView title = ui.label(L.s(c, "m_anim_save_preset"), 18, ui.text, true);
            title.setPadding(0, 0, 0, ui.dp(12));
            root.addView(title);

            EditText et = new EditText(c);
            et.setHint(L.s(c, "anim_save_hint"));
            et.setHintTextColor(ui.summary);
            et.setTextColor(ui.text);
            et.setInputType(InputType.TYPE_CLASS_TEXT);
            et.setSingleLine(true);
            et.setBackground(ui.round(ui.bg, 14));
            et.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
            root.addView(et, new LinearLayout.LayoutParams(-1, -2));

            LinearLayout btns = new LinearLayout(c);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setGravity(Gravity.END);
            btns.setPadding(0, ui.dp(16), 0, 0);
            TextView cancel = ui.label(L.s(c, "cancel"), 15, ui.summary, true);
            cancel.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10));
            cancel.setOnClickListener(v -> d.dismiss());
            TextView ok = ui.label(L.s(c, "ok"), 15, ui.primary, true);
            ok.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10));
            ok.setOnClickListener(v -> {
                String name = et.getText().toString().trim();
                if (name.isEmpty()) return;
                SettingsStore st = host.store();
                int[] defs = PRESETS[0];
                StringBuilder sb = new StringBuilder();
                for (int k = 0; k < ANIM_VALUE_KEYS.length; k++) {
                    if (k > 0) sb.append(',');
                    sb.append(st.get(ANIM_VALUE_KEYS[k], defs[k]));
                }
                c.getSharedPreferences(PREF_CUSTOM, Context.MODE_PRIVATE).edit().putString(name, sb.toString()).apply();
                c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putString(KEY_ACTIVE_NAME, name).apply();
                d.dismiss();
                host.toast(L.s(c, "anim_saved", name));
                host.reloadPage();
            });
            btns.addView(cancel);
            btns.addView(ok);
            root.addView(btns);
            d.setContentView(root);
            Window w = d.getWindow();
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (c.getResources().getDisplayMetrics().widthPixels * 0.88f), -2);
            d.show();
        }
    };

    private static int[] parsePreset(String csv) {
        if (csv == null) return null;
        String[] parts = csv.split(",");
        if (parts.length != ANIM_VALUE_KEYS.length) return null;
        int[] out = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i].trim());
            return out;
        } catch (Exception e) { return null; }
    }

    public static final Action RESET = new Action() {
        @Override public String value(Host host, PrefItem item) { return null; }
        @Override public void run(Host host, PrefItem item) {
            SettingsStore st = host.store();
            st.put("kashi_anim_enable", 0);
            st.put("kashi_anim_sys_spring", 0);
            st.put("kashi_anim_damping", 82);
            st.put("kashi_anim_response", 260);
            st.put("kashi_anim_velocity", 135);
            st.put("kashi_anim_max_dur", 460);
            st.put("kashi_anim_tilt_on", 1);
            st.put("kashi_anim_tilt_deg", 6);
            st.put("kashi_anim_tilt_power", 78);
            st.put("kashi_anim_corner_scale", 120);
            st.put("kashi_anim_bounce", 35);
            st.put("kashi_anim_speed", 100);
            host.activity().getSharedPreferences("app", Context.MODE_PRIVATE)
                    .edit().putString(KEY_ACTIVE_NAME, L.s(host.activity(), "anim_preset_ios26")).apply();
            host.markDirty();
            host.toast(L.s(host.activity(), "params_reset"));
            host.reloadPage();
        }
    };

    /** Exact HyperChanger spring displacement evaluator. */
    static float evaluateSpring(float tSec, float damping, float responseSec, float velocityBoost) {
        if (tSec <= 0f) return 0f;
        float d = Math.max(0.40f, Math.min(1.40f, damping));
        float r = Math.max(0.14f, Math.min(0.80f, responseSec));
        double omega0 = 2.0 * Math.PI / r;
        double v0 = (Math.max(0.50f, Math.min(2.20f, velocityBoost)) - 1.0) * 0.25 * omega0;
        double t = tSec;
        double disp;
        if (d < 0.999f) {
            double omegaD = omega0 * Math.sqrt(Math.max(1.0 - d * d, 1e-5));
            double decay = Math.exp(-d * omega0 * t);
            double c2 = (v0 - d * omega0) / omegaD;
            disp = decay * (-Math.cos(omegaD * t) + c2 * Math.sin(omegaD * t));
        } else if (d <= 1.001f) {
            double decay = Math.exp(-omega0 * t);
            disp = decay * (-1.0 + (v0 - omega0) * t);
        } else {
            double root = Math.sqrt(Math.max(d * d - 1.0, 1e-5));
            double r1 = -omega0 * (d - root);
            double r2 = -omega0 * (d + root);
            double c2 = (v0 + r1) / (r2 - r1);
            double c1 = -1.0 - c2;
            disp = c1 * Math.exp(r1 * t) + c2 * Math.exp(r2 * t);
        }
        return (float) Math.max(0.0, Math.min(1.35, 1.0 + disp));
    }

    private static void showPreview(Host host) {
        Context c = host.activity();
        Ui ui = host.ui();
        SettingsStore st = host.store();
        boolean sys = st.get("kashi_anim_sys_spring", 0) != 0;
        float bounce = Math.max(0f, Math.min(1f, st.get("kashi_anim_bounce", 35) / 100f));
        float speed = Math.max(0.50f, Math.min(2.00f, st.get("kashi_anim_speed", 100) / 100f));
        float damping = sys ? 0.94f : Math.max(0.40f, Math.min(1.40f, (st.get("kashi_anim_damping", 82) / 100f) * (1.12f - 0.28f * bounce)));
        float response = sys ? 0.34f : Math.max(0.14f, Math.min(0.80f, (st.get("kashi_anim_response", 260) / 1000f) / speed));
        float velocity = sys ? 1.00f : Math.max(0.50f, Math.min(2.20f, (st.get("kashi_anim_velocity", 135) / 100f) * (0.85f + 0.40f * bounce)));
        int maxMs = Math.max(180, Math.round(st.get("kashi_anim_max_dur", 460) / speed));
        float maxSec = maxMs / 1000f;
        boolean tiltOn = st.get("kashi_anim_tilt_on", 1) != 0;
        int tiltDeg = tiltOn ? st.get("kashi_anim_tilt_deg", 6) : 0;
        float tiltPower = st.get("kashi_anim_tilt_power", 78) / 100f;
        float cornerScale = st.get("kashi_anim_corner_scale", 120) / 100f;

        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.dp(16), ui.dp(20), ui.dp(16), ui.dp(20));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.bg);
        float rad = ui.dp(28);
        bg.setCornerRadii(new float[] {rad, rad, rad, rad, 0, 0, 0, 0});
        root.setBackground(bg);

        TextView title = ui.label(L.s(c, "m_anim_preview"), 18, ui.text, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, ui.dp(6));
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        String info = String.format(java.util.Locale.US, "%.2f · %d ms · %d%% · %d° · %d%%",
                damping, Math.round(response * 1000), Math.round(velocity * 100), tiltDeg, Math.round(cornerScale * 100));
        TextView sub = ui.label(info, 13, ui.summary, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, ui.dp(14));
        root.addView(sub, new LinearLayout.LayoutParams(-1, -2));

        CurveView curve = new CurveView(c, ui, damping, response, velocity, maxSec, tiltDeg, tiltPower, cornerScale);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, ui.dp(190));
        clp.bottomMargin = ui.dp(14);
        root.addView(curve, clp);

        TextView replay = ui.label(L.s(c, "anim_replay"), 15, Color.WHITE, true);
        replay.setGravity(Gravity.CENTER);
        replay.setPadding(0, ui.dp(12), 0, ui.dp(12));
        replay.setBackground(ui.round(ui.primary, 14));
        replay.setOnClickListener(v -> curve.replay());
        root.addView(replay, new LinearLayout.LayoutParams(-1, -2));

        d.setContentView(root);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        w.setDimAmount(0.3f);
        d.setOnDismissListener(x -> curve.stop());
        d.show();
        curve.replay();
    }

    private static final class CurveView extends View {
        private final Ui ui;
        private final float damping, response, velocity, maxSec, tiltDeg, tiltPower, cornerScale;
        private final Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cardP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator anim;
        private float frac = 1f;

        CurveView(Context c, Ui ui, float damping, float response, float velocity, float maxSec,
                  float tiltDeg, float tiltPower, float cornerScale) {
            super(c);
            this.ui = ui;
            this.damping = damping;
            this.response = response;
            this.velocity = velocity;
            this.maxSec = maxSec;
            this.tiltDeg = tiltDeg;
            this.tiltPower = tiltPower;
            this.cornerScale = cornerScale;
            setBackground(ui.round(ui.card, 16));
            lineP.setStyle(Paint.Style.STROKE);
            lineP.setStrokeWidth(ui.dp(3));
            lineP.setStrokeCap(Paint.Cap.ROUND);
            lineP.setColor(ui.primary);

            gridP.setStyle(Paint.Style.STROKE);
            gridP.setStrokeWidth(ui.dp(1));
            gridP.setColor(ui.track);
            gridP.setPathEffect(new DashPathEffect(new float[] {ui.dp(4), ui.dp(4)}, 0));

            dotP.setColor(ui.primary);
            cardP.setColor(ui.primary);
            cardP.setAlpha(42);
        }

        void replay() {
            stop();
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration((long) (maxSec * 1000));
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> { frac = (float) a.getAnimatedValue(); invalidate(); });
            anim.start();
        }

        void stop() { if (anim != null) { anim.cancel(); anim = null; } }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            float pad = ui.dp(18);
            float rightReserve = ui.dp(74);
            float gw = Math.max(1f, w - pad * 2 - rightReserve);
            float gh = Math.max(1f, h - pad * 2);
            float baseY = pad + gh * 0.80f;
            float targetY = pad + gh * 0.18f;

            // 1.0 target reference line
            cv.drawLine(pad, targetY, pad + gw, targetY, gridP);
            cv.drawLine(pad, baseY, pad + gw, baseY, gridP);

            Path path = new Path();
            int steps = 80;
            for (int i = 0; i <= steps; i++) {
                float f = i / (float) steps;
                float v = evaluateSpring(f * maxSec, damping, response, velocity);
                float x = pad + f * gw;
                float y = baseY - v * (baseY - targetY);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            cv.drawPath(path, lineP);

            float curV = evaluateSpring(frac * maxSec, damping, response, velocity);
            float dx = pad + frac * gw;
            float dy = baseY - curV * (baseY - targetY);
            cv.drawCircle(dx, dy, ui.dp(6), dotP);

            // Mini animated app card on the right reflecting scale, cornerScale, and 3D tilt
            float cx = w - pad - rightReserve * 0.5f;
            float cy = h * 0.5f;
            float s = 0.35f + 0.65f * curV;
            float bw = ui.dp(24) * s, bh = ui.dp(34) * s;
            float u = Math.max(0f, Math.min(1f, curV));
            float env = (float) Math.sin(Math.PI * Math.pow(u, Math.max(0.2f, tiltPower)));
            float skew = (tiltDeg / 20f) * 0.14f * env;
            float cr = Math.min(bw, ui.dp(8) * s * cornerScale);
            cv.save();
            cv.skew(0f, -skew);
            cv.drawRoundRect(new RectF(cx - bw, cy - bh, cx + bw, cy + bh), cr, cr, cardP);
            cv.restore();
        }
    }

    private AnimationModule() { }
}
