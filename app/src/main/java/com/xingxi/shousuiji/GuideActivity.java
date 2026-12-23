package com.xingxi.shousuiji;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** 应用内使用说明页；正文来自随包内置的 guide.md（构建时与使用说明.md 同步）。 */
public class GuideActivity extends Activity {
    private MainActivity.Skin skin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        skin = MainActivity.skinOf(this, Prefs.skin(this));

        Window win = getWindow();
        win.setStatusBarColor(skin.bg);
        win.setNavigationBarColor(skin.bg);
        int vis = win.getDecorView().getSystemUiVisibility();
        if (skin.dark) {
            vis &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            vis |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        win.getDecorView().setSystemUiVisibility(vis);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(skin.bg);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(10), dp(10), dp(16), dp(8));

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        back.setTextColor(skin.accent);
        back.setTypeface(skin.face);
        back.setGravity(Gravity.CENTER);
        back.setPadding(dp(10), 0, dp(12), dp(2));
        back.setContentDescription(L10n.tr("返回"));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText(L10n.tr("使用说明"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(skin.text);
        title.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        title.setLetterSpacing(0.02f);
        bar.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View rule = new View(this);
        rule.setBackgroundColor(mix(skin.bg, skin.sub, 0.18f));
        root.addView(rule, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(14), dp(22), dp(40));
        scroll.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        try {
            renderGuide(content, readAsset(L10n.isEnglish() ? "guide_en.md" : "guide.md"));
        } catch (Exception e) {
            TextView error = new TextView(this);
            error.setText(L10n.tr("使用说明读取失败。"));
            error.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            error.setTextColor(skin.text);
            error.setTypeface(skin.face);
            content.addView(error);
        }
    }

    private String readAsset(String name) throws Exception {
        try (InputStream in = getAssets().open(name);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private void renderGuide(LinearLayout content, String markdown) {
        String[] lines = markdown.split("\n", -1);
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("# ")) continue;
            if (line.startsWith("## ")) {
                TextView heading = new TextView(this);
                heading.setText(clean(line.substring(3)));
                heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
                heading.setTextColor(skin.accent);
                heading.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
                heading.setLetterSpacing(0.02f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(content.getChildCount() == 0 ? 0 : 20);
                lp.bottomMargin = dp(7);
                content.addView(heading, lp);
            } else if (line.startsWith("- ")) {
                TextView bullet = new TextView(this);
                bullet.setText("•  " + clean(line.substring(2)));
                bullet.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                bullet.setTextColor(skin.text);
                bullet.setTypeface(skin.face);
                bullet.setLineSpacing(0f, 1.42f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = dp(7);
                content.addView(bullet, lp);
            } else {
                TextView body = new TextView(this);
                body.setText(clean(line));
                body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                body.setTextColor(skin.text);
                body.setTypeface(skin.face);
                body.setLineSpacing(0f, 1.48f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = dp(11);
                content.addView(body, lp);
            }
        }
    }

    private static String clean(String text) {
        return text.replace("`", "").replace("**", "").trim();
    }

    private static int mix(int base, int other, float ratio) {
        int r = Math.round(android.graphics.Color.red(base) * (1f - ratio)
                + android.graphics.Color.red(other) * ratio);
        int g = Math.round(android.graphics.Color.green(base) * (1f - ratio)
                + android.graphics.Color.green(other) * ratio);
        int b = Math.round(android.graphics.Color.blue(base) * (1f - ratio)
                + android.graphics.Color.blue(other) * ratio);
        return android.graphics.Color.rgb(r, g, b);
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }
}
