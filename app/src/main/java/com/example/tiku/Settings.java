package com.example.tiku;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * 外观设置：夜间模式 + 字号缩放。
 * 夜间模式走 AppCompatDelegate，切换后由 AppCompat 负责重建界面；
 * 字号用缩放系数在各界面设置 textSize 时乘上去，不动系统 fontScale，
 * 避免影响整个 App 的其它控件。
 */
public final class Settings {

    private static final String PREFS = "app_settings";
    private static final String KEY_NIGHT = "night_mode";
    private static final String KEY_FONT = "font_level";

    public static final int NIGHT_SYSTEM = 0;
    public static final int NIGHT_LIGHT = 1;
    public static final int NIGHT_DARK = 2;

    /** 字号档位：小 / 标准 / 大 */
    public static final int FONT_SMALL = 0;
    public static final int FONT_NORMAL = 1;
    public static final int FONT_LARGE = 2;
    private static final float[] FONT_SCALE = {0.88f, 1.0f, 1.18f};

    private Settings() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---------- 夜间模式 ----------

    public static int nightMode(Context c) {
        return sp(c).getInt(KEY_NIGHT, NIGHT_SYSTEM);
    }

    public static void setNightMode(Context c, int mode) {
        sp(c).edit().putInt(KEY_NIGHT, mode).apply();
        applyNightMode(c);
    }

    /** 启动时调用，把已保存的模式同步给 AppCompat */
    public static void applyNightMode(Context c) {
        int mode = nightMode(c);
        int delegate = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        if (mode == NIGHT_DARK) delegate = AppCompatDelegate.MODE_NIGHT_YES;
        else if (mode == NIGHT_LIGHT) delegate = AppCompatDelegate.MODE_NIGHT_NO;
        AppCompatDelegate.setDefaultNightMode(delegate);
    }

    // ---------- 字号 ----------

    public static int fontLevel(Context c) {
        int l = sp(c).getInt(KEY_FONT, FONT_NORMAL);
        return (l >= 0 && l < FONT_SCALE.length) ? l : FONT_NORMAL;
    }

    public static void setFontLevel(Context c, int level) {
        sp(c).edit().putInt(KEY_FONT, level).apply();
    }

    /** 字号缩放系数，用法：setTextSize(16 * Settings.fontScale(this)) */
    public static float fontScale(Context c) {
        return FONT_SCALE[fontLevel(c)];
    }
}
