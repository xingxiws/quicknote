package com.xingxi.shousuiji;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

public final class Prefs {
    private static final String FILE = "shousui";
    private static final String KEY_SKIN = "skin";
    private static final String KEY_REMIND = "remind";
    private static final String KEY_CONTENT_SIZE = "content_size";
    private static final String KEY_UI_LANGUAGE = "ui_language";
    private static final String KEY_NOTIF_ASKED = "notif_asked";
    private static final String KEY_SEEN_DAY = "seen_day";
    private static final String KEY_SEEN_TS = "seen_last_ts";

    public static final String SKIN_PAPER = "paper";
    public static final String SKIN_MINIMAL = "minimal";
    public static final String SKIN_INK = "ink";
    public static final String SKIN_BAMBOO = "bamboo";
    public static final String SKIN_INDIGO = "indigo";

    public static final String REMIND_2230 = "2230";
    public static final String REMIND_2300 = "2300";
    public static final String REMIND_OFF = "off";

    public static final String CONTENT_SMALL = "small";
    public static final String CONTENT_NORMAL = "normal";
    public static final String CONTENT_LARGE = "large";
    public static final String CONTENT_XLARGE = "xlarge";

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static String skin(Context c) {
        return sp(c).getString(KEY_SKIN, SKIN_PAPER);
    }

    public static void setSkin(Context c, String value) {
        sp(c).edit().putString(KEY_SKIN, value).apply();
    }

    public static String remind(Context c) {
        return sp(c).getString(KEY_REMIND, REMIND_2230);
    }

    public static void setRemind(Context c, String value) {
        sp(c).edit().putString(KEY_REMIND, value).apply();
    }

    public static String contentSize(Context c) {
        return sp(c).getString(KEY_CONTENT_SIZE, CONTENT_NORMAL);
    }

    public static String uiLanguage(Context c) {
        String value = sp(c).getString(KEY_UI_LANGUAGE, null);
        if ("zh".equals(value) || "en".equals(value)) return value;
        String system = Locale.getDefault().getLanguage();
        return system != null && system.toLowerCase(Locale.ROOT).startsWith("zh") ? "zh" : "en";
    }

    public static void setUiLanguage(Context c, String value) {
        sp(c).edit().putString(KEY_UI_LANGUAGE, value).apply();
    }

    public static void setContentSize(Context c, String value) {
        sp(c).edit().putString(KEY_CONTENT_SIZE, value).apply();
    }

    public static float contentScale(Context c) {
        String value = contentSize(c);
        if (CONTENT_SMALL.equals(value)) return 0.85f;
        if (CONTENT_LARGE.equals(value)) return 1.2f;
        if (CONTENT_XLARGE.equals(value)) return 1.4f;
        return 1f;
    }

    public static boolean notifAsked(Context c) {
        return sp(c).getBoolean(KEY_NOTIF_ASKED, false);
    }

    public static void setNotifAsked(Context c) {
        sp(c).edit().putBoolean(KEY_NOTIF_ASKED, true).apply();
    }

    public static boolean summarySeen(Context c, String day, long latestTs) {
        SharedPreferences p = sp(c);
        return day.equals(p.getString(KEY_SEEN_DAY, "")) && p.getLong(KEY_SEEN_TS, -1L) >= latestTs;
    }

    public static void markSummarySeen(Context c, String day, long latestTs) {
        sp(c).edit().putString(KEY_SEEN_DAY, day).putLong(KEY_SEEN_TS, latestTs).apply();
    }
}
