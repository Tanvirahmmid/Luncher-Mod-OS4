package com.miui.home.kashi.ext.modules;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.miui.home.kashi.ext.L;
import com.miui.home.kashi.ext.prefs.Host;
import com.miui.home.kashi.ext.prefs.PrefItem;
import com.miui.home.kashi.ext.prefs.SettingsStore;
import com.miui.home.kashi.ext.ui.Ui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Icon pack apps, icon shape & per-app overrides -> theme icons file (/data/system/theme/icons), see IconPacks.
 * Written directly when the ROM allows it (SELinux rule for priv_app / platform_app), otherwise with root.
 */
public final class IconPackModule implements Action {
    static final String KEY_LABEL = "icon_pack_label", KEY_PKG = "icon_pack_pkg", KEY_SHAPE = "icon_shape";
    static final String PREF_OVERRIDES = "icon_overrides";

    private static final String[] SHAPE_KEYS = {
            "icon_shape_system", "icon_shape_circle", "icon_shape_squircle",
            "icon_shape_rounded", "icon_shape_teardrop", "icon_shape_hexagon"
    };

    /** Rebuilds the applied pack / shape / per-app overrides. */
    public static final Action REFRESH = new Action() {
        @Override public String value(Host host, PrefItem item) { return null; }
        @Override public void run(Host host, PrefItem item) {
            if (!available(host)) { host.toast(L.s(host.activity(), "iconpack_root")); return; }
            Context c = host.activity();
            SharedPreferences sp = c.getSharedPreferences("app", Context.MODE_PRIVATE);
            String pkg = sp.getString(KEY_PKG, null), label = sp.getString(KEY_LABEL, "System");
            int shape = sp.getInt(KEY_SHAPE, IconPacks.SHAPE_SYSTEM);
            Map<String, String> overrides = loadOverrides(c);
            if (pkg == null && "System".equals(label) && shape == IconPacks.SHAPE_SYSTEM && overrides.isEmpty()) {
                host.toast(L.s(c, "iconpack_none"));
                return;
            }
            if (pkg != null || !"System".equals(label)) {
                boolean found = false;
                for (IconPacks.Pack p : IconPacks.installed(c)) {
                    if (pkg != null ? p.pkg.equals(pkg) : p.label.equals(label)) {
                        sp.edit().putString(KEY_PKG, p.pkg).putString(KEY_LABEL, p.label).apply();
                        found = true;
                        break;
                    }
                }
                if (!found) { host.toast(L.s(c, "iconpack_gone")); return; }
            }
            rebuildAndApply(host);
        }
    };

    /** Global icon shape selector (System, Circle, Squircle, Rounded square, Teardrop, Hexagon). */
    public static final Action SHAPE = new Action() {
        @Override public String value(Host host, PrefItem item) {
            int s = host.activity().getSharedPreferences("app", Context.MODE_PRIVATE).getInt(KEY_SHAPE, IconPacks.SHAPE_SYSTEM);
            if (s < 0 || s >= SHAPE_KEYS.length) s = 0;
            return L.s(host.activity(), SHAPE_KEYS[s]);
        }

        @Override public void run(Host host, PrefItem item) {
            if (!available(host)) { host.toast(L.s(host.activity(), "iconpack_root")); return; }
            Context c = host.activity();
            int cur = c.getSharedPreferences("app", Context.MODE_PRIVATE).getInt(KEY_SHAPE, IconPacks.SHAPE_SYSTEM);
            String[] names = new String[SHAPE_KEYS.length];
            for (int i = 0; i < SHAPE_KEYS.length; i++) names[i] = L.s(c, SHAPE_KEYS[i]);
            host.ui().sheet(L.s(c, "icon_shape_title"), names, null, null, cur, idx -> {
                c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putInt(KEY_SHAPE, idx).apply();
                rebuildAndApply(host);
            }).show();
        }
    };

    /** Per-app icon picker: pick an installed app, then pick an icon from any pack, an image file, or reset. */
    public static final Action PER_APP = new Action() {
        @Override public String value(Host host, PrefItem item) {
            int n = loadOverrides(host.activity()).size();
            return n == 0 ? L.s(host.activity(), "icon_per_app_none")
                    : L.s(host.activity(), "icon_per_app_count", n);
        }

        @Override public void run(Host host, PrefItem item) {
            if (!available(host)) { host.toast(L.s(host.activity(), "iconpack_root")); return; }
            showAppPicker(host);
        }
    };

    @Override public String value(Host host, PrefItem item) {
        String l = host.activity().getSharedPreferences("app", Context.MODE_PRIVATE).getString(KEY_LABEL, "System");
        return "System".equals(l) ? L.s(host.activity(), "iconpack_system") : l;
    }

    @Override public void run(Host host, PrefItem item) {
        if (!available(host)) { host.toast(L.s(host.activity(), "iconpack_root")); return; }
        Context c = host.activity();
        List<IconPacks.Pack> packs = IconPacks.installed(c);
        String[] names = new String[packs.size() + 1], subs = new String[packs.size() + 1];
        Drawable[] icons = new Drawable[packs.size() + 1];
        names[0] = L.s(c, "iconpack_system");
        subs[0] = L.s(c, packs.isEmpty() ? "iconpack_no_apps" : "iconpack_remove");
        icons[0] = c.getApplicationInfo().loadIcon(c.getPackageManager());
        for (int i = 0; i < packs.size(); i++) {
            names[i + 1] = packs.get(i).label;
            subs[i + 1] = packs.get(i).pkg;
            icons[i + 1] = packs.get(i).icon;
        }
        host.ui().sheet(L.s(c, "iconpack_title"), names, subs, icons, -1, i -> {
            IconPacks.Pack p = i == 0 ? null : packs.get(i - 1);
            c.getSharedPreferences("app", Context.MODE_PRIVATE).edit()
                    .putString(KEY_LABEL, p == null ? "System" : p.label)
                    .putString(KEY_PKG, p == null ? null : p.pkg).apply();
            rebuildAndApply(host);
        }).show();
    }

    // ------------------------------------------------------------------ per-app picker UI

    private static final class AppItem {
        String label, compKey, pkg;
        ResolveInfo ri;
        boolean hasOverride;
    }

    private static void showAppPicker(Host host) {
        Context c = host.activity();
        Ui ui = host.ui();
        SharedPreferences sp = c.getSharedPreferences("app", Context.MODE_PRIVATE);
        String packPkg = sp.getString(KEY_PKG, null);
        int shape = sp.getInt(KEY_SHAPE, IconPacks.SHAPE_SYSTEM);

        List<AppItem> all = new ArrayList<>();
        List<AppItem> filtered = new ArrayList<>();
        Map<String, Drawable> iconCache = new HashMap<>();
        Resources[] fPackRes = new Resources[1];
        Map<String, String> byComp = new HashMap<>(), byPkg = new HashMap<>();
        Map<String, Resources> resCache = new HashMap<>();
        Map<String, String> overrides = loadOverrides(c);
        Bitmap mask = shape == IconPacks.SHAPE_SYSTEM ? null : IconPacks.createShapeMask(shape);
        PackageManager pm = c.getPackageManager();

        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public Object getItem(int pos) { return filtered.get(pos); }
            @Override public long getItemId(int pos) { return pos; }
            @Override public View getView(int pos, View convert, ViewGroup parent) {
                AppItem a = filtered.get(pos);
                Drawable icon = iconCache.get(a.compKey);
                if (icon == null) {
                    icon = IconPacks.loadEffectiveIcon(c, pm, a.ri, packPkg, fPackRes[0], byComp, byPkg, resCache, overrides, mask);
                    if (icon != null) iconCache.put(a.compKey, icon);
                }
                String sub = a.hasOverride ? L.s(c, "icon_per_app_custom_badge") + " · " + a.pkg : a.pkg;
                return listRow(c, ui, convert, a.label, sub, icon);
            }
        };

        String[] query = {""};
        Dialog d = makeListDialog(c, ui, L.s(c, "icon_per_app_pick_app"), L.s(c, "checking"), adapter, q -> {
            query[0] = q;
            filtered.clear();
            String ql = q.toLowerCase(Locale.ROOT);
            for (AppItem a : all) {
                if (ql.isEmpty() || a.label.toLowerCase(Locale.ROOT).contains(ql)
                        || a.pkg.toLowerCase(Locale.ROOT).contains(ql)) filtered.add(a);
            }
        }, pos -> showAppSourceSheet(host, filtered.get(pos)));
        d.setOnDismissListener(x -> { if (mask != null) mask.recycle(); });
        d.show();

        host.store().io.execute(() -> {
            if (packPkg != null) {
                try {
                    fPackRes[0] = pm.getResourcesForApplication(packPkg);
                    resCache.put(packPkg, fPackRes[0]);
                    IconPacks.parseAppFilter(c, fPackRes[0], packPkg, byComp, byPkg);
                } catch (Exception ignored) { }
            }
            Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> raw = pm.queryIntentActivities(launch, 0);
            List<AppItem> loaded = new ArrayList<>(raw.size());
            for (ResolveInfo ri : raw) {
                AppItem a = new AppItem();
                a.ri = ri;
                a.pkg = ri.activityInfo.packageName;
                a.compKey = a.pkg + "/" + ri.activityInfo.name;
                a.label = String.valueOf(ri.loadLabel(pm));
                a.hasOverride = overrides.containsKey(a.compKey) || overrides.containsKey(a.pkg);
                loaded.add(a);
            }
            Collections.sort(loaded, (x, y) -> x.label.compareToIgnoreCase(y.label));
            host.post(() -> {
                if (!d.isShowing()) return;
                all.addAll(loaded);
                String ql = query[0].toLowerCase(Locale.ROOT);
                for (AppItem a : all) {
                    if (ql.isEmpty() || a.label.toLowerCase(Locale.ROOT).contains(ql)
                            || a.pkg.toLowerCase(Locale.ROOT).contains(ql)) filtered.add(a);
                }
                adapter.notifyDataSetChanged();
                EditText search = d.findViewById(android.R.id.edit);
                if (search != null) search.setHint(L.s(c, "icon_search_hint"));
            });
        });
    }

    private static void showAppSourceSheet(Host host, AppItem app) {
        Context c = host.activity();
        List<IconPacks.Pack> packs = IconPacks.installed(c);
        List<String> opts = new ArrayList<>(), subs = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        if (!packs.isEmpty()) {
            opts.add(L.s(c, "icon_per_app_from_pack"));
            subs.add(L.s(c, "icon_per_app_from_pack_sum"));
            actions.add(() -> pickPackForApp(host, app, packs));
        }
        opts.add(L.s(c, "icon_per_app_from_file"));
        subs.add(L.s(c, "icon_per_app_from_file_sum"));
        actions.add(() -> pickImageForApp(host, app));

        if (app.hasOverride) {
            opts.add(L.s(c, "icon_per_app_reset"));
            subs.add(L.s(c, "icon_per_app_reset_sum"));
            actions.add(() -> {
                removeOverride(c, app.compKey);
                rebuildAndApply(host);
            });
        }
        host.ui().sheet(app.label, opts.toArray(new String[0]), subs.toArray(new String[0]), null, -1,
                i -> actions.get(i).run()).show();
    }

    private static void pickPackForApp(Host host, AppItem app, List<IconPacks.Pack> packs) {
        if (packs.size() == 1) {
            showPackDrawablePicker(host, app, packs.get(0));
            return;
        }
        Context c = host.activity();
        String[] names = new String[packs.size()], subs = new String[packs.size()];
        Drawable[] icons = new Drawable[packs.size()];
        for (int i = 0; i < packs.size(); i++) {
            names[i] = packs.get(i).label;
            subs[i] = packs.get(i).pkg;
            icons[i] = packs.get(i).icon;
        }
        host.ui().sheet(L.s(c, "iconpack_title"), names, subs, icons, -1,
                i -> showPackDrawablePicker(host, app, packs.get(i))).show();
    }

    private static void showPackDrawablePicker(Host host, AppItem app, IconPacks.Pack pack) {
        Context c = host.activity();
        Resources packRes;
        try { packRes = c.getPackageManager().getResourcesForApplication(pack.pkg); }
        catch (Exception e) { host.toast(L.s(c, "iconpack_failed", e.getMessage())); return; }

        List<String> all = new ArrayList<>();
        List<String> filtered = new ArrayList<>();
        Ui ui = host.ui();
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public Object getItem(int pos) { return filtered.get(pos); }
            @Override public long getItemId(int pos) { return pos; }
            @Override public View getView(int pos, View convert, ViewGroup parent) {
                String name = filtered.get(pos);
                int id = packRes.getIdentifier(name, "drawable", pack.pkg);
                if (id == 0) id = packRes.getIdentifier(name, "mipmap", pack.pkg);
                Drawable icon = null;
                if (id != 0) try { icon = packRes.getDrawableForDensity(id, 320, null); } catch (Exception ignored) { }
                return listRow(c, ui, convert, name, null, icon);
            }
        };
        String[] query = {""};
        Dialog d = makeListDialog(c, ui, pack.label, L.s(c, "checking"), adapter, q -> {
            query[0] = q;
            filtered.clear();
            String ql = q.toLowerCase(Locale.ROOT);
            for (String s : all) if (ql.isEmpty() || s.toLowerCase(Locale.ROOT).contains(ql)) filtered.add(s);
        }, pos -> {
            String dName = filtered.get(pos);
            setOverride(c, app.compKey, "pack:" + pack.pkg + ":" + dName);
            rebuildAndApply(host);
        });
        d.show();

        host.store().io.execute(() -> {
            List<String> loaded = IconPacks.listPackDrawables(c, pack.pkg);
            host.post(() -> {
                if (!d.isShowing()) return;
                if (loaded.isEmpty()) { d.dismiss(); host.toast(L.s(c, "iconpack_no_appfilter")); return; }
                all.addAll(loaded);
                String ql = query[0].toLowerCase(Locale.ROOT);
                for (String s : all) if (ql.isEmpty() || s.toLowerCase(Locale.ROOT).contains(ql)) filtered.add(s);
                adapter.notifyDataSetChanged();
                EditText search = d.findViewById(android.R.id.edit);
                if (search != null) search.setHint(L.s(c, "icon_search_hint"));
            });
        });
    }

    private static void pickImageForApp(Host host, AppItem app) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*");
        host.startForResult(i, (res, data) -> {
            if (data == null || data.getData() == null) return;
            Context c = host.activity();
            try (InputStream in = c.getContentResolver().openInputStream(data.getData())) {
                Bitmap raw = BitmapFactory.decodeStream(in);
                if (raw == null) throw new Exception("invalid image");
                Bitmap scaled = Bitmap.createScaledBitmap(raw, IconPacks.SIZE, IconPacks.SIZE, true);
                if (scaled != raw) raw.recycle();
                File dir = new File(c.getFilesDir(), "icon_overrides");
                dir.mkdirs();
                String fname = Math.abs(app.compKey.hashCode()) + "_" + System.currentTimeMillis() + ".png";
                File out = new File(dir, fname);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    scaled.compress(Bitmap.CompressFormat.PNG, 100, fos);
                }
                scaled.recycle();
                removeOverrideFileOnly(c, app.compKey);
                setOverride(c, app.compKey, "file:" + fname);
                rebuildAndApply(host);
            } catch (Exception e) {
                host.toast(L.s(c, "iconpack_failed", e.getMessage()));
            }
        });
    }

    private static Dialog makeListDialog(Context c, Ui ui, String title, String hint, BaseAdapter adapter,
                                         java.util.function.Consumer<String> onFilter,
                                         java.util.function.IntConsumer onPick) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.dp(12), ui.dp(20), ui.dp(12), ui.dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.bg);
        float r = ui.dp(28);
        bg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        root.setBackground(bg);

        TextView t = ui.label(title, 18, ui.text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, ui.dp(12));
        root.addView(t, new LinearLayout.LayoutParams(-1, -2));

        EditText search = new EditText(c);
        search.setId(android.R.id.edit);
        search.setHint(hint);
        search.setHintTextColor(ui.summary);
        search.setTextColor(ui.text);
        search.setTextSize(15);
        search.setSingleLine(true);
        search.setBackground(ui.round(ui.card, 12));
        search.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.bottomMargin = ui.dp(10);
        root.addView(search, slp);

        ListView lv = new ListView(c);
        lv.setAdapter(adapter);
        lv.setDivider(new ColorDrawable(ui.track));
        lv.setDividerHeight(1);
        lv.setBackground(ui.round(ui.card, 16));
        lv.setClipToOutline(true);
        int maxH = (int) (c.getResources().getDisplayMetrics().heightPixels * 0.62f);
        root.addView(lv, new LinearLayout.LayoutParams(-1, maxH));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c1) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c1) {
                onFilter.accept(s == null ? "" : s.toString().trim());
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        lv.setOnItemClickListener((p, v, pos, id) -> { d.dismiss(); onPick.accept(pos); });

        d.setContentView(root);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        w.setDimAmount(0.3f);
        return d;
    }

    private static View listRow(Context c, Ui ui, View convert, String title, String sub, Drawable icon) {
        LinearLayout row;
        ImageView iv;
        TextView tv, sv;
        if (convert instanceof LinearLayout) {
            row = (LinearLayout) convert;
            iv = (ImageView) row.getChildAt(0);
            LinearLayout col = (LinearLayout) row.getChildAt(1);
            tv = (TextView) col.getChildAt(0);
            sv = (TextView) col.getChildAt(1);
        } else {
            row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10));
            iv = new ImageView(c);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ui.dp(38), ui.dp(38));
            ilp.setMarginEnd(ui.dp(14));
            row.addView(iv, ilp);
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            tv = ui.label("", 15, ui.text, false);
            sv = ui.label("", 12, ui.summary, false);
            col.addView(tv);
            col.addView(sv);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        iv.setImageDrawable(icon);
        tv.setText(title);
        if (sub != null && !sub.isEmpty()) { sv.setText(sub); sv.setVisibility(View.VISIBLE); }
        else { sv.setVisibility(View.GONE); }
        return row;
    }

    // ------------------------------------------------------------------ override storage

    static Map<String, String> loadOverrides(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREF_OVERRIDES, Context.MODE_PRIVATE);
        Map<String, String> out = new HashMap<>();
        for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (e.getValue() instanceof String) out.put(e.getKey(), (String) e.getValue());
        }
        return out;
    }

    private static void setOverride(Context c, String compKey, String spec) {
        c.getSharedPreferences(PREF_OVERRIDES, Context.MODE_PRIVATE).edit().putString(compKey, spec).apply();
    }

    private static void removeOverrideFileOnly(Context c, String compKey) {
        String cur = c.getSharedPreferences(PREF_OVERRIDES, Context.MODE_PRIVATE).getString(compKey, null);
        if (cur != null && cur.startsWith("file:")) {
            new File(new File(c.getFilesDir(), "icon_overrides"), cur.substring(5)).delete();
        }
    }

    private static void removeOverride(Context c, String compKey) {
        removeOverrideFileOnly(c, compKey);
        c.getSharedPreferences(PREF_OVERRIDES, Context.MODE_PRIVATE).edit().remove(compKey).apply();
    }

    // ------------------------------------------------------------------ build & apply

    /** Root granted, or the ROM lets this app write the theme folder. */
    public static boolean available(Host host) { return host.store().hasRoot() || IconPacks.canWriteThemeDirect(); }

    /** Install or restore the theme icons file without root; false when the theme folder is not writable. */
    private static boolean applyDirect(Context c, File zip) throws Exception {
        if (!IconPacks.canWriteThemeDirect()) return false;
        File t = new File(IconPacks.THEME_ICONS), bak = new File(IconPacks.THEME_ICONS + ".kashi_backup");
        if (zip == null) {                                    // back to the stock icons
            if (bak.exists()) { if (!bak.renameTo(t)) throw new Exception("restore failed"); }
            else if (t.exists() && !t.delete()) throw new Exception("remove failed");
        } else {
            if (t.exists() && !bak.exists()) java.nio.file.Files.copy(t.toPath(), bak.toPath());
            File tmp = new File(t.getParentFile(), "icons.kashi_tmp");
            java.nio.file.Files.copy(zip.toPath(), tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            tmp.setReadable(true, false);
            java.nio.file.Files.move(tmp.toPath(), t.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            t.setReadable(true, false);
        }
        SettingsStore.clearAppCache(c, SettingsStore.LAUNCHER);
        SettingsStore.forceStop(c, SettingsStore.LAUNCHER);
        return true;
    }

    private static void rebuildAndApply(Host host) {
        Context c = host.activity();
        SharedPreferences sp = c.getSharedPreferences("app", Context.MODE_PRIVATE);
        String packPkg = sp.getString(KEY_PKG, null);
        String packLabel = sp.getString(KEY_LABEL, "System");
        int shape = sp.getInt(KEY_SHAPE, IconPacks.SHAPE_SYSTEM);
        Map<String, String> overrides = loadOverrides(c);
        boolean restoring = packPkg == null && shape == IconPacks.SHAPE_SYSTEM && overrides.isEmpty();

        host.toast(restoring ? L.s(c, "iconpack_restoring")
                : L.s(c, "iconpack_building", packPkg != null ? packLabel : L.s(c, SHAPE_KEYS[shape])));

        host.store().io.execute(() -> {
            try {
                String t = IconPacks.THEME_ICONS, bak = t + ".kashi_backup", Lname = SettingsStore.LAUNCHER;
                if (restoring) {
                    if (!applyDirect(c, null)) {
                        SettingsStore.Result r = SettingsStore.su(
                                "if [ -f '" + bak + "' ]; then mv -f '" + bak + "' '" + t + "'; else rm -f '" + t + "'; fi; am force-stop " + Lname, null);
                        if (r.code != 0) throw new Exception(r.text().trim());
                    }
                } else {
                    File zip = new File(c.getCacheDir(), "icons.zip");
                    long[] last = {0};
                    int n = IconPacks.build(c, packPkg, shape, overrides, zip, (done, total) -> {
                        long now = System.currentTimeMillis();
                        if (now - last[0] > 1500) { last[0] = now; host.toast(L.s(c, "iconpack_progress", done, total)); }
                    });
                    if (n == 0) throw new Exception(L.s(c, "iconpack_no_icons"));
                    zip.setReadable(true, false);
                    if (!applyDirect(c, zip)) {
                        SettingsStore.Result r = SettingsStore.su("[ -f '" + t + "' ] && [ ! -f '" + bak + "' ] && cp -p '" + t + "' '" + bak + "'; "
                                + "cp -f '" + zip + "' '" + t + "' && chown system_theme:system_theme '" + t + "' && chmod 0644 '" + t + "' "
                                + "&& (restorecon '" + t + "' 2>/dev/null; true) && rm -rf /data/user/0/" + Lname + "/cache/* && am force-stop " + Lname, null);
                        if (r.code != 0) throw new Exception(r.text().trim().isEmpty() ? L.s(c, "root_denied") : r.text().trim());
                    }
                    zip.delete();
                    host.toast(L.s(c, "iconpack_applied", packPkg != null ? packLabel : L.s(c, SHAPE_KEYS[shape]), n));
                }
                host.post(host::reloadPage);
            } catch (Exception e) {
                host.toast(L.s(c, "iconpack_failed", e.getMessage()));
            }
        });
    }
}
