package dz.spygame.aljassous;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Cached loader for bundled Tajawal Arabic fonts.
 */
public final class Fonts {
    private static Typeface regular;
    private static Typeface medium;
    private static Typeface bold;
    private static Typeface extraBold;

    private Fonts() {}

    public static void init(Context context) {
        if (regular != null) return;
        Context app = context.getApplicationContext();
        regular = load(app, "fonts/tajawal_regular.ttf", Typeface.NORMAL);
        medium = load(app, "fonts/tajawal_medium.ttf", Typeface.NORMAL);
        bold = load(app, "fonts/tajawal_bold.ttf", Typeface.BOLD);
        extraBold = load(app, "fonts/tajawal_extrabold.ttf", Typeface.BOLD);
    }

    private static Typeface load(Context ctx, String path, int fallbackStyle) {
        try {
            return Typeface.createFromAsset(ctx.getAssets(), path);
        } catch (Exception e) {
            return Typeface.defaultFromStyle(fallbackStyle);
        }
    }

    public static Typeface regular() { return regular != null ? regular : Typeface.DEFAULT; }
    public static Typeface medium() { return medium != null ? medium : Typeface.DEFAULT; }
    public static Typeface bold() { return bold != null ? bold : Typeface.DEFAULT_BOLD; }
    public static Typeface extraBold() { return extraBold != null ? extraBold : Typeface.DEFAULT_BOLD; }
}
