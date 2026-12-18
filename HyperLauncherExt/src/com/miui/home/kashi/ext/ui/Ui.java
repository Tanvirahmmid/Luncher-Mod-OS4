package com.miui.home.kashi.ext.ui;

import android.animation.LayoutTransition;
import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** Small HyperOS / miuix-style widget kit built on plain views (cards, switches, sliders, dropdowns). */
public final class Ui {
    public final Context ctx;
    public final boolean dark;
    public final int bg, card, text, summary, section, primary, primaryContainer, onPrimaryContainer, track, outline, pressed;

    public Ui(Context ctx) {
        this.ctx = ctx;
        dark = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (Build.VERSION.SDK_INT >= 31) {
            bg = ctx.getColor(dark ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_50);
            card = ctx.getColor(dark ? android.R.color.system_neutral1_800 : android.R.color.system_neutral1_10);
            text = ctx.getColor(dark ? android.R.color.system_neutral1_50 : android.R.color.system_neutral1_900);
            summary = ctx.getColor(dark ? android.R.color.system_neutral2_300 : android.R.color.system_neutral2_600);
            primary = ctx.getColor(dark ? android.R.color.system_accent1_300 : android.R.color.system_accent1_600);
            primaryContainer = ctx.getColor(dark ? android.R.color.system_accent1_700 : android.R.color.system_accent1_100);
            onPrimaryContainer = ctx.getColor(dark ? android.R.color.system_accent1_100 : android.R.color.system_accent1_900);
            section = primary;
            track = ctx.getColor(dark ? android.R.color.system_neutral2_700 : android.R.color.system_neutral2_100);
            outline = ctx.getColor(dark ? android.R.color.system_neutral2_500 : android.R.color.system_neutral2_400);
        } else {
            bg = dark ? 0xFF0E1014 : 0xFFF4F6FA;
            card = dark ? 0xFF1C1F26 : 0xFFFFFFFF;
            text = dark ? 0xFFE8EAED : 0xFF1A1C1E;
            summary = dark ? 0xFF9AA0A6 : 0xFF5F6368;
            primary = dark ? 0xFF8AB4F8 : 0xFF1A73E8;
            primaryContainer = dark ? 0xFF1E3A5F : 0xFFD2E3FC;
            onPrimaryContainer = dark ? 0xFFD2E3FC : 0xFF041E49;
            section = primary;
            track = dark ? 0xFF2D313B : 0xFFE3E7EE;
            outline = dark ? 0xFF5F6368 : 0xFF9AA0A6;
        }
        pressed = dark ? 0x1FFFFFFF : 0x0F000000;
    }

    public int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics())); }

    public GradientDrawable round(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    public TextView label(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    /** A titled group: Monet-tinted collapsible header + 22dp rounded card. Children go into the returned card. */
    public LinearLayout group(LinearLayout page, String title) {
        return group(page, title, title != null);
    }

    public LinearLayout group(LinearLayout page, String title, boolean startCollapsed) {
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(card, 22));
        c.setClipToOutline(true);
        c.setLayoutTransition(new LayoutTransition());
        if (title != null) {
            LinearLayout hdr = new LinearLayout(ctx);
            hdr.setOrientation(LinearLayout.HORIZONTAL);
            hdr.setGravity(Gravity.CENTER_VERTICAL);
            hdr.setPadding(dp(26), dp(14), dp(22), dp(8));
            hdr.setBackground(new RippleDrawable(ColorStateList.valueOf(pressed), null, new ColorDrawable(Color.WHITE)));
            TextView t = label(title, 13, section, true);
            hdr.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            Chevron ch = new Chevron(this, false);
            ch.setRotation(startCollapsed ? 0f : 90f);
            hdr.addView(ch, new LinearLayout.LayoutParams(dp(12), dp(12)));
            if (startCollapsed) {
                c.setVisibility(View.GONE);
                c.setTag("collapsed");
            }
            hdr.setOnClickListener(v -> {
                boolean show = c.getVisibility() != View.VISIBLE;
                c.setTag(show ? null : "collapsed");
                c.setVisibility(show ? View.VISIBLE : View.GONE);
                if (show) {
                    c.setAlpha(0f);
                    c.animate().alpha(1f).setDuration(220).setInterpolator(EASE).start();
                }
                ch.animate().rotation(show ? 90f : 0f).setDuration(220).setInterpolator(EASE).start();
            });
            page.addView(hdr, new LinearLayout.LayoutParams(-1, -2));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(14), title == null ? dp(12) : 0, dp(14), 0);
        page.addView(c, lp);
        return c;
    }

    private LinearLayout row(LinearLayout parent, String title, String sum, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(ctx);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(66));
        r.setPadding(dp(18), dp(14), dp(18), dp(14));
        if (click != null) {
            r.setBackground(new RippleDrawable(ColorStateList.valueOf(pressed), null, new ColorDrawable(Color.WHITE)));
            r.setOnClickListener(click);
            pressScale(r);
        }
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = label(title, 16, text, true);
        texts.addView(t);
        if (sum != null) {
            TextView s = label(sum, 13, summary, false);
            s.setPadding(0, dp(2), 0, 0);
            s.setTag("summary");
            texts.addView(s);
        }
        r.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        parent.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    public static final android.view.animation.PathInterpolator EASE = new android.view.animation.PathInterpolator(0.25f, 1f, 0.5f, 1f);

    /** Subtle press feedback: the row shrinks a little while touched (HyperOS list style). */
    public static void pressScale(View v) {
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: view.animate().scaleX(.97f).scaleY(.97f).setDuration(120).setInterpolator(EASE).start(); break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: view.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new android.view.animation.OvershootInterpolator(2f)).start(); break;
            }
            return false;
        });
    }

    public static void setSummary(View row, String s) {
        View v = row.findViewWithTag("summary");
        if (v instanceof TextView) ((TextView) v).setText(s);
    }

    public Toggle switchRow(LinearLayout parent, String title, String sum, boolean on, Toggle.Listener l) {
        Toggle tg = new Toggle(this);
        LinearLayout r = row(parent, title, sum, v -> tg.toggle());
        tg.setChecked(on, false);
        tg.listener = l;
        r.addView(tg, new LinearLayout.LayoutParams(dp(52), dp(30)));
        tg.row = r;
        return tg;
    }

    public View arrowRow(LinearLayout parent, String title, String sum, String value, View.OnClickListener click) {
        return arrowRow(parent, title, sum, value, null, click);
    }

    public View arrowRow(LinearLayout parent, String title, String sum, String value, String iconKind, View.OnClickListener click) {
        LinearLayout r = row(parent, title, sum, click);
        if (iconKind != null && !iconKind.isEmpty()) {
            BadgeIcon badge = new BadgeIcon(this, iconKind);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(40), dp(40));
            blp.setMarginEnd(dp(14));
            r.addView(badge, 0, blp);
        }
        if (value != null) {
            TextView v = label(value, 14, summary, false);
            v.setTag("value");
            v.setMaxWidth(dp(140));
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.END);
            v.setPadding(dp(8), 0, dp(4), 0);
            r.addView(v);
        }
        r.addView(new Chevron(this, false), new LinearLayout.LayoutParams(dp(14), dp(14)));
        return r;
    }

    public static void setValue(View row, String s) {
        View v = row.findViewWithTag("value");
        if (v instanceof TextView) ((TextView) v).setText(s);
    }

    /** miuix OverlayDropdownPreference: value on the right, popup list anchored to the row. */
    public View dropdownRow(LinearLayout parent, String title, String sum, String[] items, int selected, IntConsumer onSelect) {
        final int[] sel = {selected};
        final LinearLayout[] holder = new LinearLayout[1];
        LinearLayout r = row(parent, title, sum, v -> showPopup(holder[0], items, sel[0], i -> {
            sel[0] = i;
            setValue(holder[0], items[i]);
            onSelect.accept(i);
        }));
        holder[0] = r;
        TextView v = label(items[Math.max(0, Math.min(items.length - 1, selected))], 14, summary, false);
        v.setTag("value");
        v.setPadding(dp(8), 0, dp(6), 0);
        r.addView(v);
        r.addView(new Chevron(this, true), new LinearLayout.LayoutParams(dp(10), dp(16)));
        return r;
    }

    public void showPopup(View anchor, String[] items, int selected, IntConsumer onSelect) {
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(8), 0, dp(8));
        list.setBackground(round(card, 18));
        list.setElevation(dp(12));
        PopupWindow pw = new PopupWindow(list, dp(200), -2, true);
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView t = label(items[i], 16, i == selected ? primary : text, i == selected);
            t.setPadding(dp(20), dp(14), dp(20), dp(14));
            t.setBackground(new RippleDrawable(ColorStateList.valueOf(pressed), null, new ColorDrawable(Color.WHITE)));
            t.setOnClickListener(v -> { pw.dismiss(); onSelect.accept(idx); });
            list.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        pw.setElevation(dp(12));
        pw.setOutsideTouchable(true);
        pw.setAnimationStyle(0);
        pw.showAsDropDown(anchor, anchor.getWidth() - dp(212), -dp(8), Gravity.NO_GRAVITY);
        list.setPivotX(dp(200)); list.setPivotY(0);
        list.setScaleX(.8f); list.setScaleY(.8f); list.setAlpha(0f);
        list.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260).setInterpolator(EASE).start();
    }

    /** miuix ParameterIntSlide: title + value on one line, thick rounded slider below. */
    public Slider sliderRow(LinearLayout parent, String title, int min, int max, int value, String unit, IntConsumer onDone) {
        return sliderRow(parent, title, min, max, value, Integer.MIN_VALUE, unit, onDone);
    }

    /** Slider row: title, reset glyph (when def is set and differs), tappable value (opens a number dialog), - slider +. */
    public Slider sliderRow(LinearLayout parent, String title, int min, int max, int value, int def, String unit, IntConsumer onDone) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(12), dp(14));
        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(label(title, 16, text, true), new LinearLayout.LayoutParams(0, -2, 1));
        Glyph reset = new Glyph(this, Glyph.RESET);
        head.addView(reset, new LinearLayout.LayoutParams(dp(32), dp(32)));
        TextView val = label("", 13, onPrimaryContainer, true);
        val.setPadding(dp(12), dp(5), dp(12), dp(5));
        val.setBackground(new RippleDrawable(ColorStateList.valueOf(pressed), round(primaryContainer, 14), null));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-2, -2);
        vlp.leftMargin = dp(4);
        head.addView(val, vlp);
        box.addView(head);
        Slider s = new Slider(this, min, max, value);
        s.def = def; s.unit = unit;
        s.onChange = v -> {
            val.setText(s.format != null ? s.format.apply(v) : v + unit);
            reset.setVisibility(def != Integer.MIN_VALUE && v != Math.max(min, Math.min(max, def)) ? View.VISIBLE : View.INVISIBLE);
        };
        s.onDone = onDone;
        s.onChange.accept(s.value);
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Glyph minus = new Glyph(this, Glyph.MINUS), plus = new Glyph(this, Glyph.PLUS);
        bar.addView(minus, new LinearLayout.LayoutParams(dp(36), dp(36)));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(28), 1);
        slp.leftMargin = dp(8); slp.rightMargin = dp(8);
        bar.addView(s, slp);
        bar.addView(plus, new LinearLayout.LayoutParams(dp(36), dp(36)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = dp(8);
        box.addView(bar, blp);
        minus.setOnClickListener(v -> s.commit(s.value - 1));
        plus.setOnClickListener(v -> s.commit(s.value + 1));
        minus.setOnLongClickListener(v -> repeat(v, () -> s.commit(s.value - 1)));
        plus.setOnLongClickListener(v -> repeat(v, () -> s.commit(s.value + 1)));
        reset.setOnClickListener(v -> s.commit(def));
        val.setOnClickListener(v -> numberDialog(title, s));
        pressScale(minus); pressScale(plus); pressScale(reset);
        parent.addView(box, new LinearLayout.LayoutParams(-1, -2));
        s.row = box;
        return s;
    }

    /** Auto-repeat while a -/+ button stays pressed. */
    private boolean repeat(View v, Runnable step) {
        Runnable[] tick = new Runnable[1];
        tick[0] = () -> { if (v.isPressed()) { step.run(); v.postDelayed(tick[0], 70); } };
        v.post(tick[0]);
        return true;
    }

    /** Small dialog with a number field; OK clamps into the slider range and commits. */
    public void numberDialog(String title, Slider s) {
        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(22), dp(24), dp(16));
        root.setBackground(round(bg, 28));
        TextView t = label(title, 18, text, true);
        root.addView(t);
        TextView hint = label(com.miui.home.kashi.ext.L.s(ctx, "range", s.min + " \u2026 " + s.max + (s.unit.isEmpty() ? "" : " " + s.unit.trim())), 13, summary, false);
        hint.setPadding(0, dp(4), 0, dp(14));
        root.addView(hint);
        android.widget.EditText e = new android.widget.EditText(ctx);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | (s.min < 0 ? android.text.InputType.TYPE_NUMBER_FLAG_SIGNED : 0));
        e.setText(String.valueOf(s.value));
        e.setSelectAllOnFocus(true);
        e.setTextColor(text);
        e.setTextSize(18);
        e.setSingleLine(true);
        e.setBackground(round(card, 14));
        e.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.addView(e, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout btns = new LinearLayout(ctx);
        btns.setGravity(Gravity.END);
        btns.setPadding(0, dp(16), 0, 0);
        TextView cancel = label(com.miui.home.kashi.ext.L.s(ctx, "cancel"), 15, summary, true), ok = label(com.miui.home.kashi.ext.L.s(ctx, "ok"), 15, primary, true);
        for (TextView b : new TextView[] {cancel, ok}) {
            b.setPadding(dp(18), dp(10), dp(18), dp(10));
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(pressed), round(0, 18), round(0xff000000, 18)));
            btns.addView(b);
        }
        root.addView(btns, new LinearLayout.LayoutParams(-1, -2));
        Runnable apply = () -> {
            try { s.commit(Integer.parseInt(e.getText().toString().trim())); d.dismiss(); }
            catch (NumberFormatException x) { e.setError(com.miui.home.kashi.ext.L.s(ctx, "whole_number")); }
        };
        cancel.setOnClickListener(v -> d.dismiss());
        ok.setOnClickListener(v -> apply.run());
        e.setOnEditorActionListener((v, id, ev) -> { apply.run(); return true; });
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setLayout(ctx.getResources().getDisplayMetrics().widthPixels - dp(48), -2);
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        d.show();
        e.requestFocus();
    }

    /** Round button glyphs for slider rows: minus, plus, reset. */
    public static final class Glyph extends View {
        public static final int MINUS = 0, PLUS = 1, RESET = 2;
        public final Ui ui;
        public final int kind;
        public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Glyph(Ui ui, int kind) {
            super(ui.ctx);
            this.ui = ui; this.kind = kind;
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(ui.dp(2));
            setBackground(new RippleDrawable(ColorStateList.valueOf(ui.pressed), kind == RESET ? null : ui.round(ui.track, 18), ui.round(0xff000000, 18)));
            setContentDescription(com.miui.home.kashi.ext.L.s(ui.ctx, kind == MINUS ? "decrease" : kind == PLUS ? "increase" : "reset_default"));
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, a = Math.min(w, h) * .2f;
            p.setStyle(Paint.Style.STROKE);
            p.setColor(kind == RESET ? ui.summary : ui.text);
            if (kind == RESET) {
                float r = Math.min(w, h) * .24f;
                c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 200, 280, false, p);
                p.setStyle(Paint.Style.FILL);
                float hx = cx + r * (float) Math.cos(Math.toRadians(200)), hy = cy + r * (float) Math.sin(Math.toRadians(200));
                Path head = new Path();
                head.moveTo(hx - ui.dp(3.5f), hy - ui.dp(3));
                head.lineTo(hx + ui.dp(3.5f), hy - ui.dp(2));
                head.lineTo(hx - ui.dp(0.5f), hy + ui.dp(4));
                head.close();
                c.drawPath(head, p);
                return;
            }
            c.drawLine(cx - a, cy, cx + a, cy, p);
            if (kind == PLUS) c.drawLine(cx, cy - a, cx, cy + a, p);
        }
    }

    /** Full-width bottom-sheet style dialog holding a card list. */
    public Dialog sheet(String title, String[] items, String[] sub, android.graphics.drawable.Drawable[] icons, int selected, IntConsumer onSelect) {
        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(20), dp(12), dp(24));
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(bg);
        float r = dp(28);
        sheetBg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        root.setBackground(sheetBg);
        TextView t = label(title, 18, text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, dp(16));
        root.addView(t, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(card, 16));
        c.setClipToOutline(true);
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            LinearLayout rw = row(c, items[i], sub == null ? null : sub[i], v -> { d.dismiss(); onSelect.accept(idx); });
            if (icons != null) {
                android.widget.ImageView iv = new android.widget.ImageView(ctx);
                if (icons[i] != null) iv.setImageDrawable(icons[i]);
                else iv.setBackground(round(track, 12));
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(40), dp(40));
                ilp.setMarginEnd(dp(14));
                rw.addView(iv, 0, ilp);
            }
            if (i == selected) {
                TextView mark = label("✓", 18, primary, true);
                rw.addView(mark);
            }
        }
        ScrollView sv = new ScrollView(ctx);
        sv.addView(c);
        root.addView(sv, new LinearLayout.LayoutParams(-1, -2));
        d.setContentView(root);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        w.setDimAmount(0.3f);
        w.setWindowAnimations(0);
        d.setOnShowListener(x -> {
            root.setTranslationY(root.getHeight() > 0 ? root.getHeight() : dp(400));
            root.animate().translationY(0).setDuration(380).setInterpolator(EASE).start();
        });
        return d;
    }

    // ------------------------------------------------------------------ widgets

    /** miuix switch: rounded track, white knob, animated. */
    public static final class Toggle extends View {
        public interface Listener { void onChange(boolean on); }
        public final Ui ui;
        public Listener listener;
        public View row;
        public boolean checked;
        public float pos;
        public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Toggle(Ui ui) { super(ui.ctx); this.ui = ui; }

        public void setChecked(boolean on, boolean animate) {
            checked = on;
            if (!animate) { pos = on ? 1 : 0; invalidate(); return; }
            ValueAnimator a = ValueAnimator.ofFloat(pos, on ? 1 : 0);
            a.setDuration(320);
            a.setInterpolator(new android.view.animation.OvershootInterpolator(1.6f));
            a.addUpdateListener(an -> { pos = (float) an.getAnimatedValue(); invalidate(); });
            a.start();
        }

        public void toggle() {
            setChecked(!checked, true);
            if (listener != null) listener.onChange(checked);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) toggle();
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float t = Math.max(0f, Math.min(1f, pos));
            p.setStyle(Paint.Style.FILL);
            p.setColor(blend(ui.track, ui.primary, t));
            c.drawRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, p);
            if (t < 0.99f) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(ui.dp(1.5f));
                p.setColor(blend(ui.outline, ui.primary, t));
                float half = p.getStrokeWidth() / 2f;
                c.drawRoundRect(new RectF(half, half, w - half, h - half), h / 2, h / 2, p);
                p.setStyle(Paint.Style.FILL);
            }
            float minD = h - ui.dp(12), maxD = h - ui.dp(6);
            float d = minD + (maxD - minD) * t;
            float inset = (h - d) / 2f;
            float x = ui.dp(4) + (w - ui.dp(8) - d) * t;
            p.setColor(blend(ui.summary, Color.WHITE, t));
            c.drawOval(new RectF(x, inset, x + d, inset + d), p);
        }

        public static int blend(int a, int b, float t) {
            int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bgc = (b >> 8) & 255, bb = b & 255;
            return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bgc - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
        }
    }

    /** miuix slider: 28dp rounded track filled from the left, no thumb. */
    public static final class Slider extends View {
        public final Ui ui;
        public final int min, max;
        public int value;
        public IntConsumer onChange, onDone;
        public java.util.function.IntFunction<String> format;
        public View row;
        public int def = Integer.MIN_VALUE;
        public String unit = "";
        public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int touchSlop;
        private float downX, downY;
        private boolean dragging;

        public Slider(Ui ui, int min, int max, int value) {
            super(ui.ctx);
            this.ui = ui; this.min = min; this.max = max;
            this.value = Math.max(min, Math.min(max, value));
            this.touchSlop = ViewConfiguration.get(ui.ctx).getScaledTouchSlop();
        }

        public void set(int v) { value = Math.max(min, Math.min(max, v)); if (onChange != null) onChange.accept(value); invalidate(); }

        /** Sets the value and saves it, as if the finger was lifted there (buttons, dialog, reset). */
        public void commit(int v) {
            int old = value;
            set(v);
            if (value != old) performHapticFeedback(4);
            if (onDone != null) onDone.accept(value);
        }

        private int valueAt(float x) {
            float f = Math.max(0, Math.min(1, x / Math.max(1, getWidth())));
            return Math.round(min + f * (max - min));
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = Math.abs(e.getX() - downX);
                    float dy = Math.abs(e.getY() - downY);
                    if (!dragging) {
                        if (dy > touchSlop && dy >= dx) return false;
                        if (dx > touchSlop && dx > dy) {
                            dragging = true;
                            getParent().requestDisallowInterceptTouchEvent(true);
                        } else {
                            return true;
                        }
                    }
                    int v = valueAt(e.getX());
                    if (v != value) { value = v; if (onChange != null) onChange.accept(v); performHapticFeedback(4); invalidate(); }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (!dragging) {
                        float dx = Math.abs(e.getX() - downX);
                        float dy = Math.abs(e.getY() - downY);
                        if (dx <= touchSlop && dy <= touchSlop) {
                            int v = valueAt(e.getX());
                            if (v != value) { value = v; if (onChange != null) onChange.accept(v); performHapticFeedback(4); invalidate(); }
                            if (onDone != null) onDone.accept(value);
                        }
                    } else if (onDone != null) {
                        onDone.accept(value);
                    }
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (dragging && onDone != null) onDone.accept(value);
                    dragging = false;
                    return true;
            }
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float trackH = ui.dp(10);
            float ty = (h - trackH) / 2f;
            float tr = trackH / 2f;
            float padX = ui.dp(4);
            float usable = Math.max(1f, w - padX * 2);
            float f = max == min ? 0 : (value - min) / (float) (max - min);
            float cx = padX + usable * f;
            float thumbW = ui.dp(dragging ? 7f : 5.5f);
            float thumbH = ui.dp(dragging ? 26f : 22f);
            float halo = ui.dp(3);

            // Inactive track (right of thumb)
            p.setColor(ui.track);
            c.drawRoundRect(new RectF(padX, ty, w - padX, ty + trackH), tr, tr, p);

            // Active track (left of thumb)
            p.setColor(ui.primary);
            float activeRight = Math.max(padX + trackH, cx - thumbW / 2f - halo);
            if (cx > padX + 2) {
                c.drawRoundRect(new RectF(padX, ty, Math.min(w - padX, activeRight), ty + trackH), tr, tr, p);
            }

            // Card-colored halo gap around thumb (Material 3 style)
            p.setColor(ui.card);
            float hy = (h - thumbH) / 2f;
            c.drawRoundRect(new RectF(cx - thumbW / 2f - halo, hy - halo, cx + thumbW / 2f + halo, hy + thumbH + halo),
                    (thumbW + halo * 2) / 2f, (thumbW + halo * 2) / 2f, p);

            // Thumb pill
            p.setColor(ui.primary);
            c.drawRoundRect(new RectF(cx - thumbW / 2f, hy, cx + thumbW / 2f, hy + thumbH), thumbW / 2f, thumbW / 2f, p);
        }
    }

    /** Monet-tinted 40dp squircle badge with a crisp vector glyph for main category rows. */
    public static final class BadgeIcon extends View {
        private final Ui ui;
        private final String kind;
        private final Paint bgP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fgP = new Paint(Paint.ANTI_ALIAS_FLAG);

        public BadgeIcon(Ui ui, String kind) {
            super(ui.ctx);
            this.ui = ui;
            this.kind = kind;
            bgP.setColor(ui.primaryContainer);
            fgP.setColor(ui.onPrimaryContainer);
            fgP.setStyle(Paint.Style.STROKE);
            fgP.setStrokeWidth(ui.dp(1.9f));
            fgP.setStrokeCap(Paint.Cap.ROUND);
            fgP.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            c.drawRoundRect(new RectF(0, 0, w, h), ui.dp(13), ui.dp(13), bgP);
            float cx = w / 2f, cy = h / 2f, u = ui.dp(1);
            switch (kind) {
                case "dock":
                    c.drawRoundRect(new RectF(cx - 8*u, cy - 6*u, cx + 8*u, cy + 6*u), 2.5f*u, 2.5f*u, fgP);
                    c.drawRoundRect(new RectF(cx - 5.5f*u, cy + 1.5f*u, cx + 5.5f*u, cy + 4*u), 1.2f*u, 1.2f*u, fgP);
                    break;
                case "home":
                    Path hp = new Path();
                    hp.moveTo(cx - 7.5f*u, cy - 0.5f*u);
                    hp.lineTo(cx, cy - 7*u);
                    hp.lineTo(cx + 7.5f*u, cy - 0.5f*u);
                    hp.moveTo(cx - 5.5f*u, cy + 1*u);
                    hp.lineTo(cx - 5.5f*u, cy + 6.5f*u);
                    hp.lineTo(cx + 5.5f*u, cy + 6.5f*u);
                    hp.lineTo(cx + 5.5f*u, cy + 1*u);
                    c.drawPath(hp, fgP);
                    break;
                case "icons":
                    c.drawRoundRect(new RectF(cx - 7*u, cy - 7*u, cx - 1*u, cy - 1*u), 1.5f*u, 1.5f*u, fgP);
                    c.drawRoundRect(new RectF(cx + 1*u, cy - 7*u, cx + 7*u, cy - 1*u), 1.5f*u, 1.5f*u, fgP);
                    c.drawRoundRect(new RectF(cx - 7*u, cy + 1*u, cx - 1*u, cy + 7*u), 1.5f*u, 1.5f*u, fgP);
                    c.drawCircle(cx + 4*u, cy + 4*u, 3*u, fgP);
                    break;
                case "recents":
                    c.drawRoundRect(new RectF(cx - 6*u, cy - 5*u, cx + 4*u, cy + 7*u), 2*u, 2*u, fgP);
                    Path rp = new Path();
                    rp.moveTo(cx - 2*u, cy - 7.5f*u);
                    rp.lineTo(cx + 6.5f*u, cy - 7.5f*u);
                    rp.lineTo(cx + 6.5f*u, cy + 3*u);
                    c.drawPath(rp, fgP);
                    break;
                case "anim":
                    Path ap = new Path();
                    ap.moveTo(cx - 7*u, cy + 5*u);
                    ap.cubicTo(cx - 2*u, cy + 5*u, cx - 1*u, cy - 6*u, cx + 3*u, cy - 5*u);
                    ap.cubicTo(cx + 5.5f*u, cy - 4*u, cx + 5.5f*u, cy + 1*u, cx + 7.5f*u, cy - 1*u);
                    c.drawPath(ap, fgP);
                    break;
                case "perf":
                    c.drawArc(new RectF(cx - 7.5f*u, cy - 6*u, cx + 7.5f*u, cy + 9*u), 195, 150, false, fgP);
                    c.drawLine(cx, cy + 3*u, cx + 4*u, cy - 3*u, fgP);
                    break;
                default:
                    c.drawCircle(cx, cy, 6.5f*u, fgP);
                    c.drawLine(cx, cy - 3*u, cx, cy + 0.5f*u, fgP);
                    c.drawPoint(cx, cy + 3.2f*u, fgP);
                    break;
            }
        }
    }

    /** Small chevron: right arrow, or up/down pair for dropdowns. */
    public static final class Chevron extends View {
        public final Ui ui;
        public final boolean updown;
        public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Chevron(Ui ui, boolean updown) {
            super(ui.ctx);
            this.ui = ui; this.updown = updown;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(ui.dp(1.6f));
            p.setColor(ui.summary);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            Path path = new Path();
            if (updown) {
                path.moveTo(w * .15f, h * .38f); path.lineTo(w * .5f, h * .15f); path.lineTo(w * .85f, h * .38f);
                path.moveTo(w * .15f, h * .62f); path.lineTo(w * .5f, h * .85f); path.lineTo(w * .85f, h * .62f);
            } else {
                path.moveTo(w * .35f, h * .15f); path.lineTo(w * .7f, h * .5f); path.lineTo(w * .35f, h * .85f);
            }
            c.drawPath(path, p);
        }
    }

    /** Round icon button with a circular-arrow "restart" glyph. */
    public static final class RestartButton extends View {
        public final Ui ui;
        public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public boolean highlight;

        public RestartButton(Ui ui) {
            super(ui.ctx);
            this.ui = ui;
            setBackground(new RippleDrawable(ColorStateList.valueOf(ui.pressed), ui.round(ui.card, 22), null));
            setElevation(ui.dp(1));
        }

        public void setHighlight(boolean on) { highlight = on; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = Math.min(w, h) * .24f, cx = w / 2, cy = h / 2;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(ui.dp(2));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(highlight ? ui.primary : ui.text);
            c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), -60, 300, false, p);
            p.setStyle(Paint.Style.FILL);
            Path head = new Path();
            float hx = cx + r * (float) Math.cos(Math.toRadians(-60)), hy = cy + r * (float) Math.sin(Math.toRadians(-60));
            head.moveTo(hx + ui.dp(4), hy - ui.dp(1));
            head.lineTo(hx - ui.dp(2), hy - ui.dp(4));
            head.lineTo(hx - ui.dp(1), hy + ui.dp(3));
            head.close();
            c.drawPath(head, p);
            if (highlight) {
                p.setColor(0xFFFF3B30);
                c.drawCircle(w - ui.dp(11), ui.dp(11), ui.dp(4), p);
            }
        }
    }

    /** Back chevron for sub pages. */
    public static final class BackArrow extends View {
        public final Ui ui;
        public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public BackArrow(Ui ui) {
            super(ui.ctx);
            this.ui = ui;
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(ui.dp(2)); p.setColor(ui.text);
            setBackground(new RippleDrawable(ColorStateList.valueOf(ui.pressed), ui.round(ui.card, 20), null));
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            Path path = new Path();
            path.moveTo(w * .56f, h * .3f); path.lineTo(w * .38f, h * .5f); path.lineTo(w * .56f, h * .7f);
            c.drawPath(path, p);
        }
    }

    /** Collapsed-bar background: draws the scrolled content underneath, blurred, under a translucent tint. */
    public static final class BlurBar extends View {
        public final Ui ui;
        public final ScrollView scroll;
        public final View content;
        public final Paint tint = new Paint();
        public final Paint line = new Paint();

        public BlurBar(Ui ui, ScrollView scroll, View content) { this(ui, scroll, content, 24, 0xB8); }

        /** radiusDp = blur radius, tintAlpha = 0..255 strength of the background-coloured frost over the blur. */
        public BlurBar(Ui ui, ScrollView scroll, View content, float radiusDp, int tintAlpha) {
            super(ui.ctx);
            this.ui = ui; this.scroll = scroll; this.content = content;
            tint.setColor((ui.bg & 0x00FFFFFF) | (tintAlpha << 24));
            line.setColor(ui.dark ? 0x22FFFFFF : 0x14000000);
            if (android.os.Build.VERSION.SDK_INT >= 31)
                setRenderEffect(android.graphics.RenderEffect.createBlurEffect(ui.dp(radiusDp), ui.dp(radiusDp), android.graphics.Shader.TileMode.CLAMP));
            setAlpha(0);
        }

        @Override protected void onDraw(Canvas c) {
            c.drawColor(ui.bg);
            c.save();
            c.clipRect(0, 0, getWidth(), getHeight());
            c.translate(0, -scroll.getScrollY());
            content.draw(c);
            c.restore();
            c.drawRect(0, 0, getWidth(), getHeight(), tint);
        }

        @Override protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            c.drawRect(0, getHeight() - 1, getWidth(), getHeight(), line);
        }
    }

    /**
     * Progressive blur under the top bar: the blur gets gradually stronger towards the top. Several blurred copies of
     * the page are stacked, weakest at the bottom; each stronger one covers less height and fades in over the one
     * below it. Every copy draws into its own layer so the vertical mask (DST_IN) is applied after its blur.
     */
    public static final class BlurFade extends FrameLayout {
        /** per level: blur radius dp, frost alpha, reach (fraction of this view's height, fully faded out there) */
        private static final float[] RADIUS = {2f, 5f, 10f, 17f, 26f};
        private static final int[] TINT = {0x18, 0x40, 0x70, 0x98, 0xB8};
        private static final float[] REACH = {1.00f, 0.86f, 0.74f, 0.64f, 0.56f};
        private final Level[] levels = new Level[RADIUS.length];

        static final class Level extends FrameLayout {
            final BlurBar blur;
            final float reach;
            private final Paint mask = new Paint();
            private int maskHeight = -1;

            Level(Ui ui, ScrollView scroll, View content, float radius, int tint, float reach) {
                super(ui.ctx);
                this.reach = reach;
                blur = new BlurBar(ui, scroll, content, radius, tint);
                blur.setAlpha(1);
                blur.line.setColor(0);                        // no divider line
                addView(blur, match());
                mask.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
                setLayerType(LAYER_TYPE_HARDWARE, null);      // mask applies to this level's own layer
                setWillNotDraw(false);
            }

            @Override protected void dispatchDraw(Canvas c) {
                super.dispatchDraw(c);
                int h = getHeight();
                if (h != maskHeight) {
                    maskHeight = h;
                    float end = Math.max(0.05f, Math.min(1f, reach));
                    // full strength over the top part, then a soft (eased) fade to nothing at `end`
                    mask.setShader(new android.graphics.LinearGradient(0, 0, 0, h,
                            new int[] {0xFF000000, 0xFF000000, 0xC0000000, 0x60000000, 0x18000000, 0x00000000},
                            new float[] {0f, end * 0.45f, end * 0.64f, end * 0.80f, end * 0.92f, end},
                            android.graphics.Shader.TileMode.CLAMP));
                }
                c.drawRect(0, 0, getWidth(), h, mask);
            }
        }

        public BlurFade(Ui ui, ScrollView scroll, View content) {
            super(ui.ctx);
            for (int i = 0; i < levels.length; i++) {
                levels[i] = new Level(ui, scroll, content, RADIUS[i], TINT[i], REACH[i]);
                addView(levels[i], match());
            }
            setAlpha(0);
        }

        @Override public void invalidate() {
            super.invalidate();
            if (levels != null) for (Level l : levels) if (l != null) { l.invalidate(); l.blur.invalidate(); }
        }
    }

    /** Requirement row with a coloured status dot and a status line. */
    public static final class StatusRow {
        public static final int IDLE = 0, BUSY = 1, OK = 2, FAIL = 3, WARN = 4;
        public final Ui ui; final TextView status; final View dot; final String idleText;
        public StatusRow(Ui ui, TextView status, View dot, String idleText) { this.ui = ui; this.status = status; this.dot = dot; this.idleText = idleText; }
        public void set(int state, String text) {
            int c = state == OK ? 0xFF34C759 : state == FAIL ? 0xFFFF3B30 : state == WARN ? 0xFFFF9500 : state == BUSY ? ui.primary : ui.track;
            dot.setBackground(ui.round(c, 6));
            status.setText(text != null ? text : state == BUSY ? com.miui.home.kashi.ext.L.s(ui.ctx, "checking") : idleText);
            status.setTextColor(state == FAIL ? 0xFFFF3B30 : state == WARN ? 0xFFFF9500 : ui.summary);
        }
    }

    public StatusRow statusRow(LinearLayout parent, String title, String idle) {
        LinearLayout r = row(parent, title, idle, null);
        View dot = new View(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(12), dp(12));
        lp.setMarginStart(dp(12));
        r.addView(dot, lp);
        StatusRow s = new StatusRow(this, (TextView) r.findViewWithTag("summary"), dot, idle);
        s.set(StatusRow.IDLE, null);
        return s;
    }

    public static FrameLayout.LayoutParams frame(int w, int h, int gravity) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.gravity = gravity;
        return lp;
    }

    public static void hide(View v, boolean hidden) { if (v != null) v.setVisibility(hidden ? View.GONE : View.VISIBLE); }

    public static ViewGroup.LayoutParams match() { return new ViewGroup.LayoutParams(-1, -1); }
}
