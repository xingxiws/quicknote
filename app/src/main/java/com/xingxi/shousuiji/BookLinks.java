package com.xingxi.shousuiji;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.text.Editable;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ClickableSpan;
import android.text.style.StrikethroughSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds web links inside plain note text and makes them open in an external
 * browser. TextViews handle links after the text is complete; LinkEditText
 * additionally supports clickable blue links while a memo is being edited.
 */
final class BookLinks {
    private static final String TLDS =
            "com|cn|net|org|io|me|tv|app|dev|xyz|top|co|cc|info|club|edu|gov|jp|uk|us"
                    + "|site|shop|cloud|ink|vip|pro|biz|tech|online|store";

    // Android's \w includes Chinese characters. Use an ASCII lookbehind so a
    // URL written directly after Chinese text (for example 官网www.ceair.com)
    // is still detected. Stop the URL before Chinese prose that follows it.
    private static final String URL_CHARS =
            "[^\\s<>\"'，。；：！？、）】》\\u3400-\\u4dbf\\u4e00-\\u9fff"
                    + "\\uf900-\\ufaff\\u3040-\\u30ff\\uac00-\\ud7af]";

    private static final Pattern URL = Pattern.compile(
            "(?i)(?<![A-Za-z0-9_@.-])(?:"
                    + "(?:https?://|webcal://|www\\.)" + URL_CHARS + "+"
                    + "|"
                    + "(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+(?:" + TLDS + ")"
                    + "(?::\\d+)?(?:/" + URL_CHARS + "*)?"
                    + ")");

    private BookLinks() {
    }

    /** Returns text with coloured, clickable URL spans. */
    static CharSequence styled(CharSequence text, int linkColor, boolean strike) {
        if (TextUtils.isEmpty(text)) return text == null ? "" : text;
        SpannableStringBuilder out = new SpannableStringBuilder(text);
        Matcher m = URL.matcher(text);
        while (m.find()) {
            int end = trimEnd(text, m.start(), m.end());
            if (end <= m.start()) continue;
            String raw = text.subSequence(m.start(), end).toString();
            out.setSpan(new BookLinkSpan(raw, linkColor), m.start(), end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (strike) {
            out.setSpan(new StrikethroughSpan(), 0, out.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return out;
    }

    /** Lists the links in the supplied text (deduplicated, in order). */
    static List<String> find(CharSequence text) {
        LinkedHashSet<String> found = new LinkedHashSet<>();
        if (!TextUtils.isEmpty(text)) {
            Matcher m = URL.matcher(text);
            while (m.find()) {
                int end = trimEnd(text, m.start(), m.end());
                if (end > m.start()) {
                    found.add(text.subSequence(m.start(), end).toString());
                }
            }
        }
        return new ArrayList<>(found);
    }

    /** Re-styles an editable buffer in place; does not replace its text or move the cursor. */
    static void styleEditable(Editable editable, int linkColor) {
        if (editable == null) return;
        BookLinkSpan[] old = editable.getSpans(0, editable.length(), BookLinkSpan.class);
        for (BookLinkSpan span : old) editable.removeSpan(span);
        if (TextUtils.isEmpty(editable)) return;
        String plain = editable.toString();
        Matcher m = URL.matcher(plain);
        while (m.find()) {
            int end = trimEnd(plain, m.start(), m.end());
            if (end <= m.start()) continue;
            editable.setSpan(new BookLinkSpan(plain.substring(m.start(), end), linkColor),
                    m.start(), end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    /** EditText with the same link styling/clicking, without a top "open link" button. */
    static final class LinkEditText extends EditText {
        private final int slop;
        private final int longTimeout;
        private BookLinkSpan downLink;
        private float downX;
        private float downY;
        private boolean moved;

        LinkEditText(Context context) {
            super(context);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
            longTimeout = ViewConfiguration.getLongPressTimeout();
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downLink = linkSpanAt(this, ev);
                    downX = ev.getRawX();
                    downY = ev.getRawY();
                    moved = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (downLink != null
                            && (Math.abs(ev.getRawX() - downX) > slop
                            || Math.abs(ev.getRawY() - downY) > slop)) {
                        moved = true;
                    }
                    break;
                case MotionEvent.ACTION_UP: {
                    BookLinkSpan pressed = downLink;
                    downLink = null;
                    if (pressed != null && !moved
                            && ev.getEventTime() - ev.getDownTime() <= longTimeout
                            && linkSpanAt(this, ev) == pressed) {
                        open(getContext(), pressed.url);
                    }
                    break;
                }
                case MotionEvent.ACTION_CANCEL:
                    downLink = null;
                    break;
                default:
                    break;
            }
            return super.onTouchEvent(ev);
        }
    }

    /** Opens a link outside this app; webcal calendar links open over https. */
    static void open(Context ctx, String raw) {
        if (ctx == null || TextUtils.isEmpty(raw)) return;
        String url = normalize(raw);
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            if (!(ctx instanceof android.app.Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            ctx.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(ctx, L10n.tr("没有可以打开链接的浏览器"), Toast.LENGTH_SHORT).show();
        }
    }

    private static String normalize(String raw) {
        String u = raw.trim();
        if (u.regionMatches(true, 0, "webcal://", 0, 9)) {
            return "https://" + u.substring(9);
        }
        if (u.regionMatches(true, 0, "http://", 0, 7)
                || u.regionMatches(true, 0, "https://", 0, 8)) {
            return u;
        }
        return "http://" + u;
    }

    /**
     * Installs the gesture handler on a TextView. A tap on a link opens it;
     * touching anything else returns false so the parent row/card click works.
     */
    static void enable(final TextView tv) {
        if (tv == null) return;
        tv.setHighlightColor(Color.TRANSPARENT);
        final int slop = ViewConfiguration.get(tv.getContext()).getScaledTouchSlop();
        final int longTimeout = ViewConfiguration.getLongPressTimeout();
        final ClickableSpan[] active = new ClickableSpan[1];
        final float[] down = new float[2];
        final boolean[] longFired = new boolean[1];
        final Runnable[] longTask = new Runnable[1];
        tv.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    ClickableSpan span = spanAt(tv, ev);
                    if (span == null) return false;
                    active[0] = span;
                    down[0] = ev.getRawX();
                    down[1] = ev.getRawY();
                    longFired[0] = false;
                    if (longTask[0] != null) tv.removeCallbacks(longTask[0]);
                    longTask[0] = () -> {
                        if (active[0] == span) {
                            longFired[0] = true;
                            tv.performLongClick();
                        }
                    };
                    tv.postDelayed(longTask[0], longTimeout);
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    if (active[0] == null) return false;
                    if (Math.abs(ev.getRawX() - down[0]) > slop
                            || Math.abs(ev.getRawY() - down[1]) > slop) {
                        active[0] = null;
                        if (longTask[0] != null) tv.removeCallbacks(longTask[0]);
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP: {
                    ClickableSpan pressed = active[0];
                    active[0] = null;
                    if (longTask[0] != null) tv.removeCallbacks(longTask[0]);
                    if (pressed == null) return false;
                    if (longFired[0]) return true;
                    ClickableSpan now = spanAt(tv, ev);
                    if (now == pressed) {
                        pressed.onClick(tv);
                    }
                    return true;
                }
                case MotionEvent.ACTION_CANCEL:
                    active[0] = null;
                    if (longTask[0] != null) tv.removeCallbacks(longTask[0]);
                    return false;
                default:
                    return active[0] != null;
            }
        });
    }

    private static ClickableSpan spanAt(TextView tv, MotionEvent ev) {
        CharSequence cs = tv.getText();
        if (!(cs instanceof Spanned)) return null;
        Layout layout = tv.getLayout();
        if (layout == null) return null;
        int x = (int) ev.getX() - tv.getTotalPaddingLeft() + tv.getScrollX();
        int y = (int) ev.getY() - tv.getTotalPaddingTop() + tv.getScrollY();
        if (y < 0 || y > layout.getHeight()) return null;
        int line = layout.getLineForVertical(y);
        if (x < layout.getLineLeft(line) || x > layout.getLineRight(line)) return null;
        int off = layout.getOffsetForHorizontal(line, x);
        Spanned sp = (Spanned) cs;
        int from = Math.max(0, off - 1);
        int to = Math.min(sp.length(), off + 1);
        ClickableSpan[] spans = sp.getSpans(from, to, ClickableSpan.class);
        for (ClickableSpan span : spans) {
            if (sp.getSpanStart(span) <= off && off <= sp.getSpanEnd(span)) {
                return span;
            }
        }
        return null;
    }

    private static BookLinkSpan linkSpanAt(TextView tv, MotionEvent ev) {
        ClickableSpan span = spanAt(tv, ev);
        return span instanceof BookLinkSpan ? (BookLinkSpan) span : null;
    }

    private static int trimEnd(CharSequence text, int start, int end) {
        while (end > start) {
            char c = text.charAt(end - 1);
            if (c == '.' || c == ',' || c == ';' || c == ':' || c == '!'
                    || c == '?' || c == '"' || c == '\'') {
                end--;
                continue;
            }
            if (c == ')' && !unmatched(text, start, end, '(', ')')) {
                end--;
                continue;
            }
            if (c == ']' && !unmatched(text, start, end, '[', ']')) {
                end--;
                continue;
            }
            if (c == '}' && !unmatched(text, start, end, '{', '}')) {
                end--;
                continue;
            }
            break;
        }
        return end;
    }

    private static boolean unmatched(CharSequence text, int start, int end, char open, char close) {
        int n = 0;
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);
            if (c == open) n++;
            else if (c == close) n--;
        }
        return n > 0;
    }

    private static final class BookLinkSpan extends ClickableSpan {
        private final String url;
        private final int color;

        BookLinkSpan(String url, int color) {
            this.url = url;
            this.color = color;
        }

        @Override
        public void onClick(View widget) {
            open(widget.getContext(), url);
        }

        @Override
        public void updateDrawState(TextPaint ds) {
            ds.setColor(color);
            ds.setUnderlineText(true);
        }
    }
}
