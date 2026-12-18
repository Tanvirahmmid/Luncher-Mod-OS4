package com.miui.home.kashi.ext.modules;

import com.miui.home.kashi.ext.L;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Converts a third-party icon pack (ADW / Nova appfilter format) into a MIUI/HyperOS theme "icons" package:
 * a zip of res/drawable-xxhdpi/&lt;package&gt;.png (+ &lt;activity class&gt;.png) that the launcher's theme engine
 * reads from /data/system/theme/icons.
 */
public final class IconPacks {
    static final String[] PACK_ACTIONS = {"org.adw.launcher.THEMES", "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME", "com.gau.go.launcherex.theme", "com.anddoes.launcher.THEME"};
    static final int SIZE = 192;   // xxhdpi theme icon
    static final String DEFAULT_ICONS = "/product/media/theme/default/icons";
    public static final String THEME_ICONS = "/data/system/theme/icons";

    /**
     * True when this app may write the theme folder itself: stock HyperOS only lets system daemons and Theme Manager
     * write theme_data_file, but a ROM can allow priv_app/platform_app (see the repo README). Writes a probe file.
     */
    public static boolean canWriteThemeDirect() { return themeWriteProblem() == null; }

    /**
     * Why the theme folder is not writable without root (null when it is): the app's SELinux domain, the folder's
     * Unix mode, or the denied write itself. Shown on the icon pack row so ROM builders can see which part is missing.
     */
    public static String themeWriteProblem() {
        File dir = new File(THEME_ICONS).getParentFile();
        String error = null;
        File probe = new File(dir, ".kashi_probe");
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(probe)) { o.write(0); }
        catch (Exception e) { error = String.valueOf(e.getMessage()); }
        if (error == null) { probe.delete(); return null; }
        String ctx = "?";
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader("/proc/self/attr/current"))) {
            ctx = r.readLine().replace("\0", "").trim();
        } catch (Exception ignored) { }
        String[] parts = ctx.split(":");
        String domain = parts.length > 2 ? parts[2] : ctx;
        // Android 16 versions the app domains (priv_app_36, platform_app_36): still privileged, the rules just have
        // to name that exact domain
        if (!domain.matches("(priv_app|platform_app)(_\\d+)?"))
            return "app runs as " + domain + ", not priv_app: install HyperLauncherExt as a privileged system app (priv-app)";
        try {
            android.system.StructStat st = android.system.Os.stat(dir.getPath());
            if ((st.st_mode & 0002) == 0)
                return dir + " is mode " + Integer.toOctalString(st.st_mode & 0777) + " (uid " + st.st_uid
                        + "): only its owner can write it, SELinux rules can't change that (needs 777)";
        } catch (Exception e) {
            return dir + ": " + e.getMessage() + " (" + domain + " can't reach the folder)";
        }
        String base = domain.replaceAll("_\\d+$", "");
        return "SELinux denies " + domain + " writing theme_data_file: add the allow rules for " + domain
                + (base.equals(domain) ? "" : " (this exact domain: rules for " + base + " don't cover it)")
                + " (" + error + ")";
    }

    public static final class Pack { public String pkg, label; public Drawable icon; }

    public static List<Pack> installed(Context c) {
        PackageManager pm = c.getPackageManager();
        LinkedHashMap<String, Pack> out = new LinkedHashMap<>();
        for (String action : PACK_ACTIONS)
            for (ResolveInfo ri : pm.queryIntentActivities(new Intent(action), PackageManager.GET_META_DATA)) {
                String pkg = ri.activityInfo.packageName;
                if (out.containsKey(pkg)) continue;
                Pack p = new Pack();
                p.pkg = pkg;
                p.label = ri.activityInfo.applicationInfo.loadLabel(pm).toString();
                p.icon = ri.activityInfo.applicationInfo.loadIcon(pm);
                out.put(pkg, p);
            }
        return new ArrayList<>(out.values());
    }

    public interface Progress { void step(int done, int total); }

    public static final int SHAPE_SYSTEM = 0;
    public static final int SHAPE_CIRCLE = 1;
    public static final int SHAPE_SQUIRCLE = 2;
    public static final int SHAPE_ROUNDED_SQUARE = 3;
    public static final int SHAPE_TEARDROP = 4;
    public static final int SHAPE_HEXAGON = 5;

    /** Builds the theme icons zip; returns the number of apps that received an icon. */
    public static int build(Context c, String packPkg, int shape, Map<String, String> overrides, File zipOut, Progress progress) throws Exception {
        PackageManager pm = c.getPackageManager();
        Resources packRes = null;
        Map<String, String> byComponent = new HashMap<>(), byPackage = new HashMap<>();
        if (packPkg != null) {
            packRes = pm.getResourcesForApplication(packPkg);
            parseAppFilter(c, packRes, packPkg, byComponent, byPackage);
            if (byComponent.isEmpty()) throw new Exception(L.s(c, "iconpack_no_appfilter"));
        }

        Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(launch, 0);
        Map<String, Resources> resCache = new HashMap<>();
        if (packPkg != null && packRes != null) resCache.put(packPkg, packRes);
        Bitmap mask = shape == SHAPE_SYSTEM ? null : createShapeMask(shape);

        int themed = 0, i = 0;
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(zipOut))) {
            java.util.Set<String> written = new java.util.HashSet<>();
            // keep the stock icon transform (mask / scale) for apps the pack does not cover
            try (java.util.zip.ZipFile def = new java.util.zip.ZipFile(DEFAULT_ICONS)) {
                for (java.util.Enumeration<? extends ZipEntry> e = def.entries(); e.hasMoreElements(); ) {
                    ZipEntry z = e.nextElement();
                    if (z.isDirectory()) continue;
                    zip.putNextEntry(new ZipEntry(z.getName()));
                    try (InputStream in = def.getInputStream(z)) { in.transferTo(zip); }
                    zip.closeEntry();
                }
            } catch (Exception ignored) { }

            for (ResolveInfo ri : apps) {
                progress.step(++i, apps.size());
                String pkg = ri.activityInfo.packageName, cls = ri.activityInfo.name;
                String compKey = pkg + "/" + cls;
                String override = overrides == null ? null : overrides.get(compKey);
                if (override == null && overrides != null) override = overrides.get(pkg);

                byte[] png = null;
                if (override != null) {
                    png = renderOverride(c, pm, resCache, override, mask);
                } else if (packPkg != null && packRes != null) {
                    String name = byComponent.get(compKey);
                    if (name == null) name = byPackage.get(pkg);
                    if (name != null) png = renderFromPack(packRes, packPkg, name, mask);
                }

                if (png == null && shape != SHAPE_SYSTEM) {
                    try {
                        Drawable d = ri.loadIcon(pm);
                        if (d != null) png = render(d, mask);
                    } catch (Exception ignored) { }
                }
                if (png == null) continue;

                // ThemeIconLoader names: class (if inside the package) or package#class, then the package fallback
                String clsName = cls.startsWith(pkg) ? cls : pkg + "#" + cls;
                for (String file : new String[] {clsName, pkg}) {
                    if (!written.add(file)) continue;
                    zip.putNextEntry(new ZipEntry("res/drawable-xxhdpi/" + file + ".png"));
                    zip.write(png);
                    zip.closeEntry();
                }
                themed++;
            }
        } finally {
            if (mask != null) mask.recycle();
        }
        return themed;
    }

    private static byte[] renderOverride(Context c, PackageManager pm, Map<String, Resources> resCache, String spec, Bitmap mask) {
        if (spec.startsWith("file:")) {
            File f = new File(new File(c.getFilesDir(), "icon_overrides"), spec.substring(5));
            if (!f.exists()) return null;
            Bitmap raw = BitmapFactory.decodeFile(f.getPath());
            if (raw == null) return null;
            Bitmap scaled = Bitmap.createScaledBitmap(raw, SIZE, SIZE, true);
            if (scaled != raw) raw.recycle();
            return encode(scaled, mask);
        }
        if (spec.startsWith("pack:")) {
            int sep = spec.indexOf(':', 5);
            if (sep <= 5) return null;
            String pPkg = spec.substring(5, sep), dName = spec.substring(sep + 1);
            try {
                Resources r = resCache.get(pPkg);
                if (r == null) { r = pm.getResourcesForApplication(pPkg); resCache.put(pPkg, r); }
                return renderFromPack(r, pPkg, dName, mask);
            } catch (Exception e) { return null; }
        }
        return null;
    }

    private static byte[] renderFromPack(Resources res, String packPkg, String name, Bitmap mask) {
        int id = res.getIdentifier(name, "drawable", packPkg);
        if (id == 0) id = res.getIdentifier(name, "mipmap", packPkg);
        if (id == 0) return null;
        Drawable d;
        try { d = res.getDrawableForDensity(id, 480, null); } catch (Exception e) { return null; }
        return d == null ? null : render(d, mask);
    }

    private static byte[] render(Drawable d, Bitmap mask) {
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        d.setBounds(0, 0, SIZE, SIZE);
        d.draw(cv);
        return encode(b, mask);
    }

    private static byte[] encode(Bitmap b, Bitmap mask) {
        if (mask != null) {
            Canvas cv = new Canvas(b);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            cv.drawBitmap(mask, 0, 0, mp);
        }
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        b.recycle();
        return o.toByteArray();
    }

    public static Bitmap createShapeMask(int shape) {
        Bitmap m = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(m);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        Path path = new Path();
        float pad = 4f, s = SIZE - pad * 2, cx = SIZE / 2f, cy = SIZE / 2f, r = s / 2f;
        switch (shape) {
            case SHAPE_CIRCLE:
                path.addCircle(cx, cy, r, Path.Direction.CW);
                break;
            case SHAPE_ROUNDED_SQUARE:
                path.addRoundRect(new RectF(pad, pad, SIZE - pad, SIZE - pad), s * 0.24f, s * 0.24f, Path.Direction.CW);
                break;
            case SHAPE_TEARDROP:
                path.addRoundRect(new RectF(pad, pad, SIZE - pad, SIZE - pad),
                        new float[] {r, r, r, r, s * 0.14f, s * 0.14f, r, r}, Path.Direction.CW);
                break;
            case SHAPE_HEXAGON: {
                for (int k = 0; k < 6; k++) {
                    double a = Math.toRadians(60 * k - 30);
                    float x = cx + (float) (r * Math.cos(a));
                    float y = cy + (float) (r * Math.sin(a));
                    if (k == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                break;
            }
            case SHAPE_SQUIRCLE:
            default: {
                float k = 0.08f;
                path.moveTo(cx, pad);
                path.cubicTo(SIZE - pad - s * k, pad, SIZE - pad, pad + s * k, SIZE - pad, cy);
                path.cubicTo(SIZE - pad, SIZE - pad - s * k, SIZE - pad - s * k, SIZE - pad, cx, SIZE - pad);
                path.cubicTo(pad + s * k, SIZE - pad, pad, SIZE - pad - s * k, pad, cy);
                path.cubicTo(pad, pad + s * k, pad + s * k, pad, cx, pad);
                path.close();
                break;
            }
        }
        cv.drawPath(path, p);
        return m;
    }

    /** Loads the effective icon currently applied to an app (per-app override -> global pack -> stock, with shape mask). */
    public static Drawable loadEffectiveIcon(Context c, PackageManager pm, android.content.pm.ResolveInfo ri,
                                             String packPkg, Resources packRes, Map<String, String> byComp,
                                             Map<String, String> byPkg, Map<String, Resources> resCache,
                                             Map<String, String> overrides, Bitmap mask) {
        String pkg = ri.activityInfo.packageName, cls = ri.activityInfo.name;
        String compKey = pkg + "/" + cls;
        String override = overrides == null ? null : overrides.get(compKey);
        if (override == null && overrides != null) override = overrides.get(pkg);

        Drawable raw = null;
        if (override != null) {
            if (override.startsWith("file:")) {
                File f = new File(new File(c.getFilesDir(), "icon_overrides"), override.substring(5));
                if (f.exists()) {
                    Bitmap bm = BitmapFactory.decodeFile(f.getPath());
                    if (bm != null) raw = new android.graphics.drawable.BitmapDrawable(c.getResources(), bm);
                }
            } else if (override.startsWith("pack:")) {
                int sep = override.indexOf(':', 5);
                if (sep > 5) {
                    String pPkg = override.substring(5, sep), dName = override.substring(sep + 1);
                    try {
                        Resources r = resCache.get(pPkg);
                        if (r == null) { r = pm.getResourcesForApplication(pPkg); resCache.put(pPkg, r); }
                        raw = drawableFromPack(r, pPkg, dName);
                    } catch (Exception ignored) { }
                }
            }
        } else if (packPkg != null && packRes != null && byComp != null && byPkg != null) {
            String name = byComp.get(compKey);
            if (name == null) name = byPkg.get(pkg);
            if (name != null) raw = drawableFromPack(packRes, packPkg, name);
        }

        if (raw == null) raw = ri.loadIcon(pm);
        if (mask == null || raw == null) return raw;

        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        raw.setBounds(0, 0, SIZE, SIZE);
        raw.draw(cv);
        Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
        mp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        cv.drawBitmap(mask, 0, 0, mp);
        return new android.graphics.drawable.BitmapDrawable(c.getResources(), b);
    }

    private static Drawable drawableFromPack(Resources res, String packPkg, String name) {
        int id = res.getIdentifier(name, "drawable", packPkg);
        if (id == 0) id = res.getIdentifier(name, "mipmap", packPkg);
        if (id == 0) return null;
        try { return res.getDrawableForDensity(id, 480, null); } catch (Exception e) { return null; }
    }

    /** Lists unique drawable names from an icon pack's drawable.xml or appfilter.xml. */
    public static List<String> listPackDrawables(Context c, String packPkg) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        try {
            Resources res = c.getPackageManager().getResourcesForApplication(packPkg);
            // Try drawable.xml first (most icon packs list all icons there)
            parseDrawableNames(c, res, packPkg, "drawable", "drawable.xml", out);
            if (out.isEmpty()) {
                Map<String, String> byComp = new HashMap<>(), byPkg = new HashMap<>();
                parseAppFilter(c, res, packPkg, byComp, byPkg);
                out.addAll(byComp.values());
            }
        } catch (Exception ignored) { }
        return new ArrayList<>(out);
    }

    private static void parseDrawableNames(Context c, Resources res, String pkg, String xmlName, String assetName,
                                           java.util.Set<String> out) {
        InputStream stream = null;
        try {
            XmlPullParser parser;
            int xmlId = res.getIdentifier(xmlName, "xml", pkg);
            if (xmlId != 0) parser = res.getXml(xmlId);
            else {
                stream = c.createPackageContext(pkg, 0).getAssets().open(assetName);
                parser = XmlPullParserFactory.newInstance().newPullParser();
                parser.setInput(stream, "utf-8");
            }
            for (int ev = parser.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = parser.next()) {
                if (ev == XmlPullParser.START_TAG && "item".equals(parser.getName())) {
                    String d = parser.getAttributeValue(null, "drawable");
                    if (d != null && !d.isEmpty()) out.add(d);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (stream != null) try { stream.close(); } catch (Exception ignored) { }
        }
    }

    static void parseAppFilter(Context c, Resources res, String pkg, Map<String, String> byComponent,
                                       Map<String, String> byPackage) throws Exception {
        XmlPullParser parser;
        int xmlId = res.getIdentifier("appfilter", "xml", pkg);
        InputStream stream = null;
        if (xmlId != 0) parser = res.getXml(xmlId);
        else {
            stream = c.createPackageContext(pkg, 0).getAssets().open("appfilter.xml");
            parser = XmlPullParserFactory.newInstance().newPullParser();
            parser.setInput(stream, "utf-8");
        }
        Pattern comp = Pattern.compile("ComponentInfo\\{([^/}]+)/([^}]+)\\}");
        try {
            for (int ev = parser.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = parser.next()) {
                if (ev != XmlPullParser.START_TAG || !"item".equals(parser.getName())) continue;
                String component = parser.getAttributeValue(null, "component"), drawable = parser.getAttributeValue(null, "drawable");
                if (component == null || drawable == null) continue;
                Matcher m = comp.matcher(component);
                if (!m.find()) continue;
                String p = m.group(1), cls = m.group(2);
                if (cls.startsWith(".")) cls = p + cls;
                byComponent.putIfAbsent(p + "/" + cls, drawable);
                byPackage.putIfAbsent(p, drawable);
            }
        } finally {
            if (stream != null) stream.close();
        }
    }

    static ComponentName none() { return null; }
}
