package com.xingxi.shousuiji;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.StrikethroughSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class SummaryActivity extends Activity {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] WEEKDAYS = {L10n.tr("周一"), L10n.tr("周二"), L10n.tr("周三"), L10n.tr("周四"), L10n.tr("周五"), L10n.tr("周六"), L10n.tr("周日")};

    private MainActivity.Skin skin;
    private LocalDate day;
    private LocalDate today;
    private String subject;
    private float contentScale = 1f;
    private boolean rangeMode;
    private boolean weekMode;
    private LocalDate rangeStart;
    private LocalDate rangeEnd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        skin = MainActivity.skinOf(this, Prefs.skin(this));
        contentScale = Prefs.contentScale(this);
        today = LocalDate.now();
        day = today;
        String summaryMode = null;
        if (getIntent() != null) {
            summaryMode = getIntent().getStringExtra("mode");
            String ds = getIntent().getStringExtra("day");
            if (ds != null) {
                try {
                    day = LocalDate.parse(ds);
                } catch (Exception ignored) {
                }
            }
        }
        if ("week".equals(summaryMode) || "month".equals(summaryMode)) {
            rangeMode = true;
            weekMode = "week".equals(summaryMode);
            if (weekMode) {
                rangeStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                rangeEnd = rangeStart.plusDays(6);
            } else {
                rangeStart = today.withDayOfMonth(1);
                rangeEnd = today.with(TemporalAdjusters.lastDayOfMonth());
            }
            day = today;
            subject = weekMode ? L10n.tr("本周") : L10n.tr("本月");
            NoteDb db = new NoteDb(this);
            List<NoteDb.Note> notes = db.byRange(rangeStart.toString(), rangeEnd.toString());
            db.close();
            build(notes, new ArrayList<NoteDb.Note>());
            return;
        }
        if (day.isAfter(today)) day = today;
        subject = day.equals(today) ? L10n.tr("今天") : L10n.tr("这一天");

        NoteDb db = new NoteDb(this);
        List<NoteDb.Note> notes = db.byDay(day.toString());
        List<NoteDb.Note> carry = day.equals(today)
                ? db.undoneBefore(day.toString(), 1000) : new ArrayList<NoteDb.Note>();
        db.close();
        build(notes, carry);
    }

    private void build(List<NoteDb.Note> notes, List<NoteDb.Note> carry) {
        int topColor = mix(skin.bg, skin.accent, skin.dark ? 0.12f : 0.07f);
        Window win = getWindow();
        win.setStatusBarColor(topColor);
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

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topColor, skin.bg}));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(14), dp(22), dp(28));
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);

        // top row
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = new TextView(this);
        brand.setText(L10n.tr("随手记 · 总结"));
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        brand.setTextColor(skin.sub);
        brand.setLetterSpacing(0.12f);
        top.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = new TextView(this);
        close.setText("×");
        close.setGravity(Gravity.CENTER);
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        close.setTextColor(skin.sub);
        close.setBackground(roundBg(skin.chipBg, 21));
        close.setClickable(true);
        close.setOnClickListener(v -> finish());
        close.setContentDescription(L10n.tr("关闭总结"));
        top.addView(close, new LinearLayout.LayoutParams(dp(42), dp(42)));
        content.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // header
        TextView overline = new TextView(this);
        if (rangeMode) {
            overline.setText(weekMode ? L10n.tr("本周总结") : L10n.tr("本月总结"));
        } else {
            overline.setText(day.equals(today) ? L10n.tr("今日总结") : L10n.tr("这一天的总结"));
        }
        overline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        overline.setTextColor(skin.accent);
        overline.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(22);
        content.addView(overline, olp);

        TextView dateTitle = new TextView(this);
        if (rangeMode) {
            if (weekMode) {
                dateTitle.setText(rangeDateText());
                dateTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
            } else {
                dateTitle.setText(monthTitle());
                dateTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
            }
        } else {
            dateTitle.setText(dateText(day));
            dateTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        }
        dateTitle.setTextColor(skin.text);
        dateTitle.setTypeface(skin.face);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(4);
        content.addView(dateTitle, dlp);

        TextView week = new TextView(this);
        if (rangeMode) {
            week.setText(weekMode ? L10n.tr("周一到周日") : rangeDateText());
        } else {
            week.setText(weekdayText(day));
        }
        week.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        week.setTextColor(skin.sub);
        week.setTypeface(skin.face);
        week.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(2);
        content.addView(week, wlp);

        int total = notes.size();
        int done = 0;
        for (NoteDb.Note n : notes) {
            if (n.done) done++;
        }
        int undone = total - done;

        int remindCount = 0;
        long nextRemind = Long.MAX_VALUE;
        long now = System.currentTimeMillis();
        for (NoteDb.Note n : notes) {
            if (n.remindAt > 0L) {
                remindCount++;
                if (n.remindAt > now && n.remindAt < nextRemind) nextRemind = n.remindAt;
            }
        }
        for (NoteDb.Note n : carry) {
            if (n.remindAt > 0L) {
                remindCount++;
                if (n.remindAt > now && n.remindAt < nextRemind) nextRemind = n.remindAt;
            }
        }

        // hero card
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(18), dp(18), dp(18), dp(18));
        hero.setBackground(roundBg(skin.accent, 26));
        hero.setElevation(dp(3));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(18);
        content.addView(hero, hlp);

        final float target = total == 0 ? 0f : (float) done / total;
        ProgressRingView ring = new ProgressRingView(this, 0f, skin.onAccent);
        FrameLayout ringBox = new FrameLayout(this);
        ringBox.addView(ring, new FrameLayout.LayoutParams(dp(100), dp(100)));

        LinearLayout ringText = new LinearLayout(this);
        ringText.setOrientation(LinearLayout.VERTICAL);
        ringText.setGravity(Gravity.CENTER);
        TextView percent = new TextView(this);
        percent.setText(total == 0 ? "—" : Math.round(done * 100f / total) + "%");
        percent.setTextSize(TypedValue.COMPLEX_UNIT_SP, 27);
        percent.setTextColor(skin.onAccent);
        percent.setGravity(Gravity.CENTER);
        percent.setTypeface(Typeface.DEFAULT_BOLD);
        TextView percentLabel = new TextView(this);
        percentLabel.setText(total == 0
                ? (rangeMode ? L10n.tr("还没有记录") : (day.equals(today) ? L10n.tr("还没记") : L10n.tr("没有记录")))
                : L10n.tr("办完"));
        percentLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        percentLabel.setTextColor(withAlpha(skin.onAccent, 200));
        percentLabel.setGravity(Gravity.CENTER);
        ringText.addView(percent);
        ringText.addView(percentLabel);
        ringBox.addView(ringText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        hero.addView(ringBox, new LinearLayout.LayoutParams(dp(100), dp(100)));

        LinearLayout heroText = new LinearLayout(this);
        heroText.setOrientation(LinearLayout.VERTICAL);
        TextView heroCount = new TextView(this);
        heroCount.setText(total == 0
                ? (rangeMode ? L10n.tr("还没有记录") : (day.equals(today) ? L10n.tr("今天还没记") : L10n.tr("没有记录")))
                : L10n.tr("记了 ") + total + L10n.tr(" 条"));
        heroCount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        heroCount.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        heroCount.setTextColor(skin.onAccent);
        heroText.addView(heroCount);
        TextView heroSub = new TextView(this);
        heroSub.setText(total == 0
                ? (rangeMode ? (weekMode ? L10n.tr("本周还没有记录") : L10n.tr("本月还没有记录"))
                        : (day.equals(today) ? L10n.tr("写一句，或者说一句都行") : L10n.tr("这一天没有记录")))
                : L10n.tr("办完 ") + done + L10n.tr(" 条 · 待完成 ") + undone + L10n.tr(" 条"));
        heroSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        heroSub.setTextColor(withAlpha(skin.onAccent, 215));
        LinearLayout.LayoutParams hslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hslp.topMargin = dp(6);
        heroText.addView(heroSub, hslp);
        LinearLayout.LayoutParams htLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        htLp.leftMargin = dp(16);
        hero.addView(heroText, htLp);

        if (target > 0f) {
            ValueAnimator anim = ValueAnimator.ofFloat(0f, target);
            anim.setDuration(650);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(a -> ring.setProgress((float) a.getAnimatedValue()));
            anim.start();
        }

        // narrative card
        LinearLayout narrativeCard = new LinearLayout(this);
        narrativeCard.setOrientation(LinearLayout.VERTICAL);
        narrativeCard.setBackground(roundBg(skin.inputBg, 20));
        narrativeCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        narrativeCard.setElevation(dp(1));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(16);
        content.addView(narrativeCard, nlp);

        TextView narrativeLabel = new TextView(this);
        narrativeLabel.setText(rangeMode
                ? (weekMode ? L10n.tr("本周的总体") : L10n.tr("本月的总体"))
                : (day.equals(today) ? L10n.tr("今天的总体") : L10n.tr("这一天的总体")));
        narrativeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        narrativeLabel.setTextColor(skin.accent);
        narrativeLabel.setLetterSpacing(0.1f);
        narrativeCard.addView(narrativeLabel);

        TextView narrative = new TextView(this);
        narrative.setText(rangeMode
                ? buildRangeNarrative(notes, total, done, undone, remindCount, nextRemind)
                : buildNarrative(notes, carry, total, done, undone, remindCount, nextRemind));
        narrative.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        narrative.setTextColor(skin.text);
        narrative.setLineSpacing(0f, 1.32f);
        LinearLayout.LayoutParams nblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nblp.topMargin = dp(8);
        narrativeCard.addView(narrative, nblp);

        List<NoteDb.Note> pending = new ArrayList<>();
        pending.addAll(carry);
        for (NoteDb.Note n : notes) {
            if (!n.done) pending.add(n);
        }

        if (!pending.isEmpty()) {
            addSectionHeader(content, rangeMode ? L10n.tr("待完成") : L10n.tr("要做的"), pending.size() + L10n.tr(" 条"), true);
            addNoteCard(content, pending);
        }
        if (!notes.isEmpty()) {
            addSectionHeader(content, L10n.tr("记下的"), notes.size() + L10n.tr(" 条"), false);
            addNoteCard(content, notes);
        }

        TextView back = new TextView(this);
        back.setText(!rangeMode && total == 0 && day.equals(today) ? L10n.tr("去记一笔") : L10n.tr("回到随手记"));
        back.setGravity(Gravity.CENTER);
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        back.setTextColor(skin.onAccent);
        back.setTypeface(Typeface.DEFAULT_BOLD);
        back.setBackground(roundBg(skin.accent, 28));
        back.setPadding(dp(16), dp(15), dp(16), dp(15));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(26);
        blp.bottomMargin = dp(4);
        content.addView(back, blp);
    }

    private String buildNarrative(List<NoteDb.Note> notes, List<NoteDb.Note> carry,
                                  int total, int done, int undone, int remindCount, long nextRemind) {
        StringBuilder sb = new StringBuilder();
        if (total == 0) {
            sb.append(subject).append(day.equals(today) ? L10n.tr("还没有记录。写一句，或者说一句都行。") : L10n.tr("没有记录。"));
            if (!carry.isEmpty()) {
                sb.append(L10n.tr(" 前几天还有 ")).append(carry.size()).append(L10n.tr(" 条待完成。"));
            }
            return sb.toString();
        }

        if (undone == 0) {
            sb.append(subject).append(L10n.tr("记的 ")).append(total).append(L10n.tr(" 条都办完了。"));
        } else if (done == 0) {
            sb.append(subject).append(L10n.tr("记了 ")).append(total).append(L10n.tr(" 条，都待完成。"));
        } else {
            sb.append(subject).append(L10n.tr("记了 ")).append(total).append(L10n.tr(" 条，办完 "))
                    .append(done).append(L10n.tr(" 条，还有 ")).append(undone).append(L10n.tr(" 条待完成。"));
        }
        if (day.equals(today) && !carry.isEmpty()) {
            sb.append(L10n.tr(" 加上前几天带过来的，现在共有 "))
                    .append(undone + carry.size()).append(L10n.tr(" 条待完成。"));
        }
        if (remindCount > 0) {
            if (nextRemind != Long.MAX_VALUE) {
                sb.append(L10n.tr(" 有 ")).append(remindCount).append(L10n.tr(" 条设了提醒，最近一条是 "))
                        .append(reminderText(nextRemind)).append("。");
            } else {
                sb.append(L10n.tr(" 有 ")).append(remindCount).append(L10n.tr(" 条设过提醒。"));
            }
        }

        long minTs = Long.MAX_VALUE;
        long maxTs = Long.MIN_VALUE;
        for (NoteDb.Note n : notes) {
            if (n.ts < minTs) minTs = n.ts;
            if (n.ts > maxTs) maxTs = n.ts;
        }
        if (total > 1) {
            String first = timeOf(minTs);
            String last = timeOf(maxTs);
            if (first.equals(last)) {
                sb.append(L10n.tr(" 都记在 ")).append(first).append("。");
            } else {
                sb.append(L10n.tr(" 从 ")).append(first).append(L10n.tr(" 记到 ")).append(last).append("。");
            }
        } else {
            sb.append(L10n.tr(" 记在 ")).append(timeOf(minTs)).append("。");
        }
        if (day.equals(today) && undone == 0 && carry.isEmpty()) {
            sb.append(L10n.tr(" 今天可以收工了。"));
        }
        return sb.toString();
    }

    private String buildRangeNarrative(List<NoteDb.Note> notes, int total, int done,
                                       int undone, int remindCount, long nextRemind) {
        StringBuilder sb = new StringBuilder();
        if (total == 0) {
            sb.append(subject).append(L10n.tr("还没有记录。"));
            return sb.toString();
        }
        HashSet<String> days = new HashSet<>();
        for (NoteDb.Note n : notes) days.add(n.day);
        sb.append(subject).append(L10n.tr("记了 ")).append(total).append(L10n.tr(" 条，办完 "))
                .append(done).append(L10n.tr(" 条，待完成 ")).append(undone).append(L10n.tr(" 条。"))
                .append(L10n.tr(" 分布在 ")).append(days.size()).append(L10n.tr(" 天。"));
        if (remindCount > 0) {
            if (nextRemind != Long.MAX_VALUE) {
                sb.append(L10n.tr(" 有 ")).append(remindCount).append(L10n.tr(" 条设了提醒，最近一条是 "))
                        .append(reminderText(nextRemind)).append("。");
            } else {
                sb.append(L10n.tr(" 有 ")).append(remindCount).append(L10n.tr(" 条设过提醒。"));
            }
        }
        return sb.toString();
    }

    private void addSectionHeader(LinearLayout parent, String title, String count, boolean accent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleView.setTextColor(accent ? skin.accent : skin.sub);
        titleView.setLetterSpacing(0.08f);
        row.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView countView = new TextView(this);
        countView.setText(count);
        countView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        countView.setTextColor(skin.sub);
        row.addView(countView);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(22);
        lp.bottomMargin = dp(8);
        parent.addView(row, lp);
    }

    private void addNoteCard(LinearLayout parent, List<NoteDb.Note> items) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundBg(skin.inputBg, 18));
        card.setElevation(dp(1));
        for (int i = 0; i < items.size(); i++) {
            final NoteDb.Note n = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));

            MainActivity.DoneView marker = new MainActivity.DoneView(this, n.done, skin);
            row.addView(marker, new LinearLayout.LayoutParams(dp(24), dp(24)));

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(12), 0, 0, 0);

            TextView meta = new TextView(this);
            String prefix = (rangeMode || !n.day.equals(day.toString())) ? shortDate(n.day) + " " : "";
            meta.setText(prefix + timeOf(n.ts));
            meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            meta.setTextColor(skin.sub);
            texts.addView(meta, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView body = new TextView(this);
            body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16 * contentScale);
            body.setLineSpacing(0f, 1.32f);
            body.setTypeface(skin.face);
            if (n.done) {
                body.setTextColor(skin.sub);
                body.setText(BookLinks.styled(n.text, skin.accent, true));
            } else {
                body.setTextColor(skin.text);
                body.setText(BookLinks.styled(n.text, skin.accent, false));
            }
            BookLinks.enable(body);
            texts.addView(body, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            if (n.remindAt > 0L) {
                TextView tag = new TextView(this);
                boolean passed = n.remindAt <= System.currentTimeMillis();
                tag.setText("⏰ " + reminderText(n.remindAt));
                tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                tag.setTextColor(passed ? skin.sub : skin.accent);
                tag.setPadding(0, dp(4), 0, 0);
                texts.addView(tag, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (i < items.size() - 1) {
                View line = new View(this);
                line.setBackgroundColor(skin.divider);
                LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
                lineLp.leftMargin = dp(50);
                card.addView(line, lineLp);
            }
        }
        parent.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private GradientDrawable roundBg(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private CharSequence strike(String text) {
        SpannableString ss = new SpannableString(text);
        ss.setSpan(new StrikethroughSpan(), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ss;
    }

    private String timeOf(long ts) {
        return Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(TIME_FMT);
    }

    private String shortDate(String dayStr) {
        try {
            LocalDate d = LocalDate.parse(dayStr);
            return d.getMonthValue() + L10n.tr("月") + d.getDayOfMonth() + L10n.tr("日");
        } catch (Exception e) {
            return dayStr;
        }
    }

    private String rangeDateText() {
        return dateText(rangeStart) + "—" + dateText(rangeEnd);
    }

    private String monthTitle() {
        if (L10n.isEnglish()) {
            return (rangeStart.getYear() != today.getYear() ? rangeStart.getYear() + "-" : "")
                    + rangeStart.getMonthValue();
        }
        String year = rangeStart.getYear() != today.getYear() ? rangeStart.getYear() + L10n.tr("年") : "";
        return year + rangeStart.getMonthValue() + L10n.tr("月");
    }

    private String dateText(LocalDate d) {
        String base = d.getMonthValue() + L10n.tr("月") + d.getDayOfMonth() + L10n.tr("日");
        if (d.getYear() != today.getYear()) base = d.getYear() + L10n.tr("年") + base;
        return base;
    }

    private String weekdayText(LocalDate d) {
        String w = WEEKDAYS[d.getDayOfWeek().getValue() - 1];
        if (d.equals(today)) {
            w = w + L10n.tr(" · 今天");
        } else if (d.equals(today.minusDays(1))) {
            w = w + L10n.tr(" · 昨天");
        }
        return w;
    }

    private String reminderText(long ms) {
        java.time.LocalDateTime t = Instant.ofEpochMilli(ms)
                .atZone(ZoneId.systemDefault()).toLocalDateTime();
        LocalDate d = t.toLocalDate();
        String dayLabel;
        if (d.equals(today)) {
            dayLabel = L10n.tr("今天");
        } else if (d.equals(today.plusDays(1))) {
            dayLabel = L10n.tr("明天");
        } else {
            String year = d.getYear() != today.getYear() ? d.getYear() + L10n.tr("年") : "";
            dayLabel = year + d.getMonthValue() + L10n.tr("月") + d.getDayOfMonth() + L10n.tr("日");
        }
        String hm = (t.getHour() < 10 ? "0" : "") + t.getHour()
                + ":" + (t.getMinute() < 10 ? "0" : "") + t.getMinute();
        return dayLabel + " " + hm;
    }

    private static int mix(int base, int other, float ratio) {
        int r = Math.round(Color.red(base) * (1f - ratio) + Color.red(other) * ratio);
        int g = Math.round(Color.green(base) * (1f - ratio) + Color.green(other) * ratio);
        int b = Math.round(Color.blue(base) * (1f - ratio) + Color.blue(other) * ratio);
        return Color.rgb(r, g, b);
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    static class ProgressRingView extends View {
        private float progress;
        private final int color;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ProgressRingView(Context context, float progress, int color) {
            super(context);
            this.progress = progress;
            this.color = color;
        }

        void setProgress(float progress) {
            this.progress = Math.max(0f, Math.min(1f, progress));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float density = getResources().getDisplayMetrics().density;
            float stroke = 8f * density;
            float radius = Math.min(w, h) / 2f - stroke;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(stroke);
            paint.setColor(Color.argb(60, Color.red(color), Color.green(color), Color.blue(color)));
            canvas.drawCircle(w / 2f, h / 2f, radius, paint);
            if (progress > 0f) {
                paint.setColor(color);
                RectF rect = new RectF(w / 2f - radius, h / 2f - radius,
                        w / 2f + radius, h / 2f + radius);
                canvas.drawArc(rect, -90f, 360f * progress, false, paint);
            }
        }
    }
}
