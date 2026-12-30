package com.xingxi.shousuiji;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.InputType;
import android.text.Layout;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;
import android.view.ViewParent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import com.k2fsa.sherpa.onnx.OnlineRecognizer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    private static final int REQ_AUDIO = 11;
    private static final int REQ_NOTIF = 12;
    private static final int REQ_VOICE_UI = 13;
    private static final int REQ_MEMO_EXPORT = 14;
    private static final int REQ_MEMO_IMPORT = 15;
    private static final int MAX_MEMO_BACKUP_BYTES = 4 * 1024 * 1024;
    private static final long MAX_MEMO_BACKUP_ZIP_BYTES = 250L * 1024 * 1024;
    private static final int MAX_MEMO_BACKUP_ENTRIES = 5000;
    private static final long MAX_MEMO_BACKUP_IMAGE_BYTES = 25L * 1024 * 1024;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] WEEKDAYS = {L10n.tr("周一"), L10n.tr("周二"), L10n.tr("周三"), L10n.tr("周四"), L10n.tr("周五"), L10n.tr("周六"), L10n.tr("周日")};
    private static final String MODEL_ASSET = "vosk-model-small-cn-0.22.zip";
    private static final String MODEL_DIR_NAME = "vosk-model-small-cn-0.22";
    private static final String UPDATE_AUTHORITY = "com.xingxi.shousuiji.updates";
    private static final String UPDATE_FILE = "quicknote-update.apk";
    private static final String UPDATE_PREFS = "update";
    private static final String UPDATE_PENDING_CODE = "pending_version_code";

    private NoteDb db;
    private LocalDate day = LocalDate.now();
    private boolean followToday = true;
    private final Handler updateHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService updateExecutor = Executors.newSingleThreadExecutor();
    private final Runnable updateCleanupRunnable = new Runnable() {
        @Override
        public void run() {
            cleanupInstalledUpdate();
        }
    };
    private boolean updateDownloading;
    private boolean updateAwaitingInstallPermission;
    private int updateDownloadedCode;
    private Skin skin;
    private float contentScale = 1f;

    private LinearLayout root;
    private ScrollView scroll;
    private LinearLayout listBox;
    private LinearLayout inputBar;
    private EditText input;
    private TextView dateTitle;
    private TextView weekdayView;
    private TextView almanacFestivalsView;
    private TextView almanacLunarView;
    private TextView almanacYiJiView;
    private TextView almanacExpandView;
    private boolean almanacExpanded;
    private LocalDate almanacDay;
    private int almanacGeneration;
    private TextView todayBtn;
    private TextView nextArrow;
    private ImageView micBtn;
    private FrameLayout frameRoot;
    private FrameLayout drawerLayer;
    private View drawerDim;
    private LinearLayout drawerPanel;
    private LinearLayout drawerList;
    private ScrollView drawerScroll;
    private TextView drawerSubtitle;
    private EditText memoSearch;
    private TextView memoSearchClear;
    private long draggingMemoId = -1L;
    private int dragScrollDir;
    private float dragViewportY;
    private final Handler dragScrollHandler = new Handler(Looper.getMainLooper());
    private final Runnable dragScrollRunnable = new Runnable() {
        @Override
        public void run() {
            if (draggingMemoId < 0 || dragScrollDir == 0 || drawerScroll == null) return;
            int before = drawerScroll.getScrollY();
            drawerScroll.scrollBy(0, dragScrollDir * dp(18));
            if (drawerScroll.getScrollY() != before) {
                reorderMemoForFinger(dragViewportY);
            }
            dragScrollHandler.postDelayed(this, 16);
        }
    };
    private int drawerWidth;
    private boolean drawerOpen;
    private boolean carryExpanded;
    private SpeechRecognizer recognizer;
    private boolean listening;
    private String voiceBase = "";

    private OnlineRecognizer voskModel;
    private SherpaSpeechService speechService;
    private boolean voskListening;
    private boolean voskPreparing;
    private String voiceCommitted = "";
    private String voicePartial = "";
    private int voiceRequestId;
    private long activeVoiceSession = -1L;
    private long nextVoiceSession = 1L;

    private float downX;
    private float downY;
    private boolean trackingSwipe;

    static class Skin {
        final String id;
        final int bg;
        final int text;
        final int sub;
        final int accent;
        final int onAccent;
        final int inputBg;
        final int divider;
        final int chipBg;
        final boolean dark;
        final Typeface face;

        Skin(String id, int bg, int text, int sub, int accent, int onAccent,
             int inputBg, int divider, int chipBg, boolean dark, Typeface face) {
            this.id = id;
            this.bg = bg;
            this.text = text;
            this.sub = sub;
            this.accent = accent;
            this.onAccent = onAccent;
            this.inputBg = inputBg;
            this.divider = divider;
            this.chipBg = chipBg;
            this.dark = dark;
            this.face = face;
        }
    }

    static Skin skinOf(Context context, String id) {
        Typeface face = BookFont.get(context);
        if (Prefs.SKIN_MINIMAL.equals(id)) {
            return new Skin("minimal", 0xFFFCFBF8, 0xFF1D1E20, 0xFF8A8B8F, 0xFF3B4A5E,
                    0xFFFFFFFF, 0xFFF5F3EE, 0xFFE7E4DC, 0xFFEEECE5, false, face);
        }
        if (Prefs.SKIN_INK.equals(id)) {
            return new Skin("ink", 0xFF14161A, 0xFFE9E4D8, 0xFF8C8A83, 0xFFD7A35B,
                    0xFF1B1B1B, 0xFF1F2329, 0xFF2A2E35, 0xFF23262C, true, face);
        }
        if (Prefs.SKIN_BAMBOO.equals(id)) {
            return new Skin("bamboo", 0xFFEDF2E8, 0xFF27342C, 0xFF6E7E72, 0xFF4C7558,
                    0xFFF7FBF4, 0xFFF7FAF2, 0xFFD5DFD3, 0xFFDFE9DB, false, face);
        }
        if (Prefs.SKIN_INDIGO.equals(id)) {
            return new Skin("indigo", 0xFF0E1621, 0xFFE6E7E2, 0xFF8794A4, 0xFFE0B36A,
                    0xFF221A0A, 0xFF162231, 0xFF263648, 0xFF1A2838, true, face);
        }
        return new Skin("paper", 0xFFF7F2E6, 0xFF3A3227, 0xFF8A7F6C, 0xFFB4552D,
                0xFFFFF8ED, 0xFFFFFBF1, 0xFFE5DCC8, 0xFFEDE3CF, false, face);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        removeLegacyNotificationChannels();
        db = new NoteDb(this);
        skin = skinOf(this, Prefs.skin(this));
        contentScale = Prefs.contentScale(this);
        if (savedInstanceState != null) {
            String savedDay = savedInstanceState.getString("day");
            if (savedDay != null) {
                try {
                    day = LocalDate.parse(savedDay);
                } catch (Exception ignored) {
                }
            }
            followToday = savedInstanceState.getBoolean("follow_today", true);
        }
        if (getIntent() != null) {
            String openDay = getIntent().getStringExtra("open_day");
            if (openDay != null) {
                try {
                    day = LocalDate.parse(openDay);
                } catch (Exception ignored) {
                }
                getIntent().removeExtra("open_day");
                followToday = day.equals(LocalDate.now());
            }
        }
        if (day.isAfter(LocalDate.now())) {
            day = LocalDate.now();
            followToday = true;
        }

        scanOldNotes();
        buildUi();
        refresh(0, false);
        if (savedInstanceState != null) {
            String draft = savedInstanceState.getString("draft");
            if (draft != null && !draft.isEmpty()) {
                input.setText(draft);
                input.setSelection(draft.length());
            }
        }
        ReminderScheduler.schedule(this);
        ReminderScheduler.rescheduleAllNotes(this);

        if (getIntent() != null && getIntent().getBooleanExtra("open_summary", false)) {
            getIntent().removeExtra("open_summary");
            root.post(this::showSummary);
        }
        requestNotificationPermissionIfNeeded();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String openDay = intent.getStringExtra("open_day");
        if (openDay != null) {
            try {
                day = LocalDate.parse(openDay);
            } catch (Exception ignored) {
                day = LocalDate.now();
            }
            intent.removeExtra("open_day");
            followToday = day.equals(LocalDate.now());
        } else {
            day = LocalDate.now();
            followToday = true;
        }
        refresh(0, false);
        if (intent.getBooleanExtra("open_summary", false)) {
            intent.removeExtra("open_summary");
            root.post(this::showSummary);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("day", day.toString());
        outState.putBoolean("follow_today", followToday);
        if (input != null) outState.putString("draft", input.getText().toString());
    }

    @Override
    protected void onPause() {
        super.onPause();
        updateHandler.removeCallbacks(updateCleanupRunnable);
        if (listening) cancelListening();
        voiceRequestId++;
        cancelVoskVoice();
    }

    @Override
    protected void onResume() {
        super.onResume();
        LocalDate today = LocalDate.now();
        if (followToday && !day.equals(today)) {
            day = today;
            refresh(0, false);
        }
        updateHandler.removeCallbacks(updateCleanupRunnable);
        updateHandler.postDelayed(updateCleanupRunnable, 8000);
        if (updateAwaitingInstallPermission && Build.VERSION.SDK_INT >= 26
                && getPackageManager().canRequestPackageInstalls()) {
            updateAwaitingInstallPermission = false;
            installUpdateApk(new File(getCacheDir(), UPDATE_FILE));
        }
        if (ReminderScheduler.canScheduleExact(this)) {
            ReminderScheduler.schedule(this);
            ReminderScheduler.rescheduleAllNotes(this);
        }
        if (drawerOpen) refreshDrawerList();
    }

    @Override
    public void onBackPressed() {
        if (drawerOpen) {
            closeDrawer();
            return;
        }
        showExitSheet();
    }

    @Override
    protected void onDestroy() {
        updateHandler.removeCallbacksAndMessages(null);
        updateExecutor.shutdownNow();
        stopMemoDragScroll();
        draggingMemoId = -1L;
        if (recognizer != null) {
            try {
                recognizer.destroy();
            } catch (Exception ignored) {
            }
            recognizer = null;
        }
        if (db != null) db.close();
        shutdownVosk();
        super.onDestroy();
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private float contentSp(float baseSp) {
        return baseSp * contentScale;
    }

    private void setInputHint(String text) {
        SpannableString hint = new SpannableString(text);
        int px = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                17f, getResources().getDisplayMetrics()));
        hint.setSpan(new AbsoluteSizeSpan(px), 0, hint.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        input.setHint(hint);
    }

    private GradientDrawable roundBg(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable roundBgStroke(int color, int stroke, int radiusDp) {
        GradientDrawable g = roundBg(color, radiusDp);
        g.setStroke(dp(1), stroke);
        return g;
    }

    private int selectableBg() {
        TypedValue out = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, out, true)) {
            return out.resourceId;
        }
        return 0;
    }

    private TextView makeAction(String text, int color, int sizeSp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setPadding(dp(10), dp(6), dp(10), dp(6));
        tv.setClickable(true);
        tv.setBackgroundResource(selectableBg());
        return tv;
    }

    private TextView makeArrow(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(skin.sub);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        tv.setPadding(dp(8), 0, dp(8), 0);
        tv.setClickable(true);
        tv.setBackgroundResource(selectableBg());
        return tv;
    }

    private void buildUi() {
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

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{mix(skin.bg, skin.accent, skin.dark ? 0.06f : 0.035f), skin.bg}));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(12), dp(12), dp(4));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView drawerBtn = makeAction("☰", skin.sub, 20);
        drawerBtn.setOnClickListener(v -> openDrawer());
        drawerBtn.setContentDescription(L10n.tr("打开便签抽屉"));
        topRow.addView(drawerBtn);

        TextView brand = new TextView(this);
        brand.setText(L10n.tr("随手记"));
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        brand.setTextColor(skin.sub);
        brand.setTypeface(skin.face);
        brand.setLetterSpacing(0.18f);
        topRow.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        todayBtn = makeAction(L10n.tr("今天"), skin.accent, 14);
        todayBtn.setOnClickListener(v -> {
            day = LocalDate.now();
            followToday = true;
            refresh(0, false);
        });
        todayBtn.setVisibility(View.GONE);
        topRow.addView(todayBtn);

        TextView summaryBtn = makeAction(L10n.tr("本周总结"), skin.accent, 14);
        summaryBtn.setOnClickListener(v -> showWeekSummary());
        topRow.addView(summaryBtn);

        TextView menuBtn = makeAction("⋯", skin.sub, 20);
        menuBtn.setOnClickListener(v -> showMenu());
        topRow.addView(menuBtn);

        header.addView(topRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView prev = makeArrow("‹");
        prev.setOnClickListener(v -> {
            day = day.minusDays(1);
            followToday = day.equals(LocalDate.now());
            refresh(-1, false);
        });
        dateRow.addView(prev);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.HORIZONTAL);
        center.setGravity(Gravity.CENTER_VERTICAL);

        dateTitle = new TextView(this);
        dateTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 29);
        dateTitle.setTextColor(skin.text);
        dateTitle.setTypeface(skin.face);
        dateTitle.setLetterSpacing(0.04f);
        dateTitle.setOnClickListener(v -> showDatePicker());
        center.addView(dateTitle);

        weekdayView = new TextView(this);
        weekdayView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        weekdayView.setTextColor(skin.sub);
        weekdayView.setTypeface(skin.face);
        weekdayView.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.leftMargin = dp(8);
        center.addView(weekdayView, wlp);

        dateRow.addView(center, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        nextArrow = makeArrow("›");
        nextArrow.setOnClickListener(v -> {
            if (day.isBefore(LocalDate.now())) {
                day = day.plusDays(1);
                followToday = day.equals(LocalDate.now());
                refresh(1, false);
            }
        });
        dateRow.addView(nextArrow);

        LinearLayout.LayoutParams dateRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dateRowLp.topMargin = dp(4);
        header.addView(dateRow, dateRowLp);

        LinearLayout almanacBox = new LinearLayout(this);
        almanacBox.setOrientation(LinearLayout.VERTICAL);
        almanacBox.setPadding(dp(28), 0, 0, dp(2));

        almanacFestivalsView = new TextView(this);
        almanacFestivalsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        almanacFestivalsView.setTextColor(skin.accent);
        almanacFestivalsView.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        almanacFestivalsView.setLetterSpacing(0.02f);
        almanacFestivalsView.setLineSpacing(0f, 1.25f);
        almanacFestivalsView.setVisibility(View.GONE);
        almanacBox.addView(almanacFestivalsView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        almanacLunarView = new TextView(this);
        almanacLunarView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        almanacLunarView.setTextColor(skin.sub);
        almanacLunarView.setTypeface(skin.face);
        almanacLunarView.setLetterSpacing(0.04f);
        almanacLunarView.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams lunarLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lunarLp.topMargin = dp(1);
        almanacBox.addView(almanacLunarView, lunarLp);

        almanacYiJiView = new TextView(this);
        almanacYiJiView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        almanacYiJiView.setTextColor(skin.text);
        almanacYiJiView.setTypeface(skin.face);
        almanacYiJiView.setLineSpacing(0f, 1.25f);
        LinearLayout.LayoutParams yijiLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        yijiLp.topMargin = dp(2);
        almanacBox.addView(almanacYiJiView, yijiLp);

        almanacExpandView = makeAction(L10n.tr("展开全部"), skin.accent, 11);
        almanacExpandView.setTypeface(skin.face);
        almanacExpandView.setVisibility(View.GONE);
        almanacExpandView.setOnClickListener(v -> {
            almanacExpanded = !almanacExpanded;
            updateAlmanac();
        });
        LinearLayout.LayoutParams expandLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        expandLp.topMargin = dp(1);
        almanacBox.addView(almanacExpandView, expandLp);

        LinearLayout.LayoutParams almanacLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        almanacLp.topMargin = dp(3);
        header.addView(almanacBox, almanacLp);
        root.addView(header);

        View headRule = new View(this);
        headRule.setBackgroundColor(mix(skin.bg, skin.sub, 0.20f));
        LinearLayout.LayoutParams headRuleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        headRuleLp.leftMargin = dp(24);
        headRuleLp.rightMargin = dp(24);
        root.addView(headRule, headRuleLp);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(dp(24), dp(10), dp(24), dp(20));
        scroll.addView(listBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View divider = new View(this);
        divider.setBackgroundColor(mix(skin.bg, skin.sub, 0.20f));
        root.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        inputBar = new LinearLayout(this);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setPadding(dp(14), dp(10), dp(14), dp(12));
        inputBar.setBackgroundColor(skin.bg);

        input = new EditText(this);
        input.setBackground(roundBgStroke(skin.inputBg,
                mix(skin.inputBg, skin.accent, 0.16f), 18));
        setInputHint(L10n.tr("随手记一句…"));
        input.setTextColor(skin.text);
        input.setHintTextColor(skin.sub);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp(17));
        input.setTypeface(skin.face);
        input.setLineSpacing(0f, 1.25f);
        input.setPadding(dp(16), dp(10), dp(16), dp(10));
        input.setMinHeight(dp(44));
        input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        inputBar.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        micBtn = new ImageView(this);
        micBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        micBtn.setPadding(dp(13), dp(13), dp(13), dp(13));
        micBtn.setElevation(dp(2));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(56), dp(56));
        mlp.leftMargin = dp(8);
        inputBar.addView(micBtn, mlp);
        micBtn.setOnClickListener(v -> toggleVoice());
        setMicState(false);
        if (L10n.isEnglish()) micBtn.setVisibility(View.GONE);

        TextView sendBtn = new TextView(this);
        sendBtn.setText("↑");
        sendBtn.setGravity(Gravity.CENTER);
        sendBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        sendBtn.setTextColor(skin.text);
        sendBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        sendBtn.setBackground(roundBgStroke(
                mix(skin.bg, skin.accent, 0.40f),
                mix(skin.bg, skin.accent, 0.65f), 28));
        sendBtn.setElevation(dp(1));
        sendBtn.setContentDescription(L10n.tr("保存记录"));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(56), dp(56));
        slp.leftMargin = dp(8);
        inputBar.addView(sendBtn, slp);
        sendBtn.setOnClickListener(v -> saveInput());

        root.addView(inputBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        frameRoot = new FrameLayout(this);
        frameRoot.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildDrawer();
        setContentView(frameRoot);
    }

    private static int mix(int base, int other, float ratio) {
        int r = Math.round(Color.red(base) * (1f - ratio) + Color.red(other) * ratio);
        int g = Math.round(Color.green(base) * (1f - ratio) + Color.green(other) * ratio);
        int b = Math.round(Color.blue(base) * (1f - ratio) + Color.blue(other) * ratio);
        return Color.rgb(r, g, b);
    }

    private void buildDrawer() {
        drawerWidth = Math.min(getResources().getDisplayMetrics().widthPixels - dp(52), dp(352));
        drawerLayer = new FrameLayout(this);
        drawerLayer.setVisibility(View.GONE);

        drawerDim = new View(this);
        drawerDim.setBackgroundColor(0xFF000000);
        drawerDim.setAlpha(0f);
        drawerDim.setClickable(true);
        drawerDim.setOnClickListener(v -> closeDrawer());
        drawerLayer.addView(drawerDim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panelBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{mix(skin.bg, skin.accent, skin.dark ? 0.10f : 0.05f), skin.bg});
        panelBg.setCornerRadii(new float[]{0, 0, dp(28), dp(28), dp(28), dp(28), 0, 0});
        panelBg.setStroke(dp(1), mix(skin.bg, skin.sub, 0.16f));
        drawerPanel.setBackground(panelBg);
        drawerPanel.setElevation(dp(12));
        drawerPanel.setPadding(dp(18), dp(20), dp(18), dp(16));
        drawerPanel.setClickable(true);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView drawerTitle = new TextView(this);
        drawerTitle.setText(L10n.tr("便签"));
        drawerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 29);
        drawerTitle.setTextColor(skin.text);
        drawerTitle.setTypeface(skin.face);
        drawerTitle.setLetterSpacing(0.06f);
        headerRow.addView(drawerTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pasteBtn = new TextView(this);
        pasteBtn.setText(L10n.tr("粘贴"));
        pasteBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pasteBtn.setTextColor(skin.accent);
        pasteBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        pasteBtn.setClickable(true);
        pasteBtn.setContentDescription(L10n.tr("把剪贴板内容存成便签"));
        pasteBtn.setOnClickListener(v -> pasteClipboardToMemo());
        headerRow.addView(pasteBtn);
        TextView exportBtn = new TextView(this);
        exportBtn.setText(L10n.tr("导出"));
        exportBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        exportBtn.setTextColor(skin.accent);
        exportBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        exportBtn.setClickable(true);
        exportBtn.setContentDescription(L10n.tr("导出便签备份"));
        exportBtn.setOnClickListener(v -> exportMemoBackup());
        headerRow.addView(exportBtn);
        TextView importBtn = new TextView(this);
        importBtn.setText(L10n.tr("导入"));
        importBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        importBtn.setTextColor(skin.accent);
        importBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        importBtn.setClickable(true);
        importBtn.setContentDescription(L10n.tr("导入便签备份"));
        importBtn.setOnClickListener(v -> importMemoBackup());
        headerRow.addView(importBtn);
        TextView addBtn = new TextView(this);
        addBtn.setText("+");
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        addBtn.setTextColor(skin.onAccent);
        addBtn.setBackground(roundBg(skin.accent, 22));
        addBtn.setClickable(true);
        addBtn.setOnClickListener(v -> newMemo());
        addBtn.setContentDescription(L10n.tr("新建便签"));
        headerRow.addView(addBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        drawerPanel.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        drawerSubtitle = new TextView(this);
        drawerSubtitle.setText(L10n.tr("不用提醒的，都放这里"));
        drawerSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        drawerSubtitle.setTextColor(skin.sub);
        drawerSubtitle.setTypeface(skin.face);
        drawerSubtitle.setLetterSpacing(0.02f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(4);
        drawerPanel.addView(drawerSubtitle, subLp);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);

        memoSearch = new EditText(this);
        memoSearch.setHint(L10n.tr("搜索便签内容…"));
        memoSearch.setContentDescription(L10n.tr("搜索便签"));
        memoSearch.setSingleLine(true);
        memoSearch.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        memoSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        memoSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        memoSearch.setTextColor(skin.text);
        memoSearch.setHintTextColor(skin.sub);
        memoSearch.setTypeface(skin.face);
        memoSearch.setBackground(roundBgStroke(skin.inputBg,
                mix(skin.inputBg, skin.sub, 0.25f), 14));
        memoSearch.setPadding(dp(12), dp(9), dp(12), dp(9));
        memoSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                return true;
            }
            return false;
        });
        memoSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refreshDrawerList();
            }
        });
        searchRow.addView(memoSearch, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        memoSearchClear = new TextView(this);
        memoSearchClear.setText(L10n.tr("清除"));
        memoSearchClear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        memoSearchClear.setTextColor(skin.accent);
        memoSearchClear.setTypeface(skin.face);
        memoSearchClear.setPadding(dp(8), dp(8), dp(4), dp(8));
        memoSearchClear.setClickable(true);
        memoSearchClear.setContentDescription(L10n.tr("清除搜索"));
        memoSearchClear.setVisibility(View.GONE);
        memoSearchClear.setOnClickListener(v -> memoSearch.setText(""));
        LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clearLp.leftMargin = dp(4);
        searchRow.addView(memoSearchClear, clearLp);

        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.topMargin = dp(10);
        drawerPanel.addView(searchRow, searchLp);

        View drawerRule = new View(this);
        drawerRule.setBackgroundColor(mix(skin.bg, skin.sub, 0.18f));
        LinearLayout.LayoutParams drawerRuleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        drawerRuleLp.topMargin = dp(12);
        drawerPanel.addView(drawerRule, drawerRuleLp);

        ScrollView listScroll = new ScrollView(this);
        listScroll.setFillViewport(true);
        listScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        drawerList = new LinearLayout(this);
        drawerList.setOrientation(LinearLayout.VERTICAL);
        drawerList.setPadding(0, dp(14), 0, dp(10));
        listScroll.addView(drawerList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        drawerScroll = listScroll;
        listScroll.setOnDragListener(this::handleMemoDrag);
        drawerPanel.addView(listScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(drawerWidth, ViewGroup.LayoutParams.MATCH_PARENT);
        panelLp.gravity = Gravity.START;
        drawerLayer.addView(drawerPanel, panelLp);

        frameRoot.addView(drawerLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refreshDrawerList();
    }

    private void refreshDrawerList() {
        if (drawerList == null) return;
        drawerList.removeAllViews();
        List<NoteDb.Memo> allMemos = db.listMemos();
        String rawQuery = memoSearch == null ? "" : memoSearch.getText().toString();
        String query = rawQuery.trim().toLowerCase(Locale.ROOT);
        List<NoteDb.Memo> memos = new ArrayList<>();
        if (query.isEmpty()) {
            memos.addAll(allMemos);
        } else {
            for (NoteDb.Memo m : allMemos) {
                String text = MemoDoc.plainText(MemoDoc.normalize(
                        MemoDoc.parse(m.blocks, m.text)));
                if (text.toLowerCase(Locale.ROOT).contains(query)) memos.add(m);
            }
        }
        if (memoSearchClear != null) {
            memoSearchClear.setVisibility(rawQuery.isEmpty() ? View.GONE : View.VISIBLE);
        }
        if (drawerSubtitle != null) {
            drawerSubtitle.setText(allMemos.isEmpty()
                    ? L10n.tr("不用提醒的，都放这里")
                    : L10n.tr("不用提醒的，都放这里 · ") + allMemos.size() + L10n.tr(" 条"));
        }
        if (allMemos.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(0, dp(68), 0, dp(20));
            TextView mark = new TextView(this);
            mark.setText("✎");
            mark.setGravity(Gravity.CENTER);
            mark.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
            mark.setTextColor(skin.accent);
            mark.setBackground(roundBg(skin.chipBg, 42));
            empty.addView(mark, new LinearLayout.LayoutParams(dp(84), dp(84)));
            TextView emptyTitle = new TextView(this);
            emptyTitle.setText(L10n.tr("还没有便签"));
            emptyTitle.setGravity(Gravity.CENTER);
            emptyTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            emptyTitle.setTextColor(skin.text);
            LinearLayout.LayoutParams etlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            etlp.topMargin = dp(16);
            empty.addView(emptyTitle, etlp);
            TextView emptySub = new TextView(this);
            emptySub.setText(L10n.tr("不用提醒的事，都放这里"));
            emptySub.setGravity(Gravity.CENTER);
            emptySub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            emptySub.setTextColor(skin.sub);
            LinearLayout.LayoutParams eslp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            eslp.topMargin = dp(6);
            empty.addView(emptySub, eslp);
            TextView create = new TextView(this);
            create.setText(L10n.tr("写第一条便签"));
            create.setGravity(Gravity.CENTER);
            create.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            create.setTextColor(skin.onAccent);
            create.setTypeface(Typeface.DEFAULT_BOLD);
            create.setBackground(roundBg(skin.accent, 24));
            create.setPadding(dp(22), dp(12), dp(22), dp(12));
            create.setClickable(true);
            create.setOnClickListener(v -> newMemo());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(22);
            empty.addView(create, clp);
            drawerList.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else if (memos.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(0, dp(64), 0, dp(20));
            TextView mark = new TextView(this);
            mark.setText("⌕");
            mark.setGravity(Gravity.CENTER);
            mark.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
            mark.setTextColor(skin.accent);
            mark.setBackground(roundBg(skin.chipBg, 42));
            empty.addView(mark, new LinearLayout.LayoutParams(dp(84), dp(84)));
            TextView emptyTitle = new TextView(this);
            emptyTitle.setText(L10n.tr("没有找到相关便签"));
            emptyTitle.setGravity(Gravity.CENTER);
            emptyTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            emptyTitle.setTextColor(skin.text);
            LinearLayout.LayoutParams etlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            etlp.topMargin = dp(16);
            empty.addView(emptyTitle, etlp);
            TextView emptySub = new TextView(this);
            emptySub.setText(L10n.tr("换个关键词，或者清空搜索"));
            emptySub.setGravity(Gravity.CENTER);
            emptySub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            emptySub.setTextColor(skin.sub);
            LinearLayout.LayoutParams eslp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            eslp.topMargin = dp(6);
            empty.addView(emptySub, eslp);
            TextView clear = new TextView(this);
            clear.setText(L10n.tr("清空搜索"));
            clear.setGravity(Gravity.CENTER);
            clear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            clear.setTextColor(skin.onAccent);
            clear.setTypeface(Typeface.DEFAULT_BOLD);
            clear.setBackground(roundBg(skin.accent, 24));
            clear.setPadding(dp(22), dp(12), dp(22), dp(12));
            clear.setClickable(true);
            clear.setOnClickListener(v -> memoSearch.setText(""));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(22);
            empty.addView(clear, clp);
            drawerList.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            for (NoteDb.Memo m : memos) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = dp(10);
                drawerList.addView(memoRow(m), lp);
            }
        }
    }

    private View memoRow(final NoteDb.Memo m) {
        final View card = memoCard(m);
        final TextView deleteBtn = new TextView(this);
        deleteBtn.setText(L10n.tr("删除"));
        deleteBtn.setGravity(Gravity.CENTER);
        deleteBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        deleteBtn.setTextColor(0xFFFFFFFF);
        deleteBtn.setTypeface(Typeface.DEFAULT_BOLD);
        deleteBtn.setBackground(roundBg(deleteColor(), 14));
        deleteBtn.setPadding(dp(8), 0, dp(8), 0);
        deleteBtn.setClickable(true);
        deleteBtn.setContentDescription(L10n.tr("删除便签"));
        deleteBtn.setOnClickListener(v -> confirmDeleteMemo(m));
        final MemoSwipeRow row = new MemoSwipeRow(card, deleteBtn, dp(78));
        row.setTag(m.id);
        return row;
    }

    private void closeOtherMemoRows(final MemoSwipeRow keep) {
        if (drawerList == null) return;
        for (int i = 0; i < drawerList.getChildCount(); i++) {
            View child = drawerList.getChildAt(i);
            if (child instanceof MemoSwipeRow && child != keep) {
                ((MemoSwipeRow) child).closeRow();
            }
        }
    }

    private void closeAllMemoRows() {
        closeOtherMemoRows(null);
    }

    private final class MemoSwipeRow extends FrameLayout {
        private final View content;
        private final TextView deleteBtn;
        private final int reveal;
        private final int touchSlop;
        private float downX;
        private float downY;
        private float startTx;
        private boolean swiping;

        MemoSwipeRow(View content, TextView deleteBtn, int reveal) {
            super(MainActivity.this);
            this.content = content;
            this.deleteBtn = deleteBtn;
            this.reveal = reveal;
            this.touchSlop = ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
            deleteBtn.setVisibility(View.INVISIBLE);
            addView(deleteBtn, new FrameLayout.LayoutParams(
                    reveal, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));
            addView(content, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            content.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int height = content.getMeasuredHeight();
            deleteBtn.measure(MeasureSpec.makeMeasureSpec(reveal, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
            setMeasuredDimension(width, height);
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int w = right - left;
            int h = bottom - top;
            deleteBtn.layout(w - reveal, 0, w, h);
            content.layout(0, 0, w, h);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    startTx = content.getTranslationX();
                    swiping = false;
                    return false;
                case MotionEvent.ACTION_MOVE:
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (!swiping && Math.abs(dx) > touchSlop
                            && Math.abs(dx) > Math.abs(dy)) {
                        if (startTx >= 0f && dx > 0f) return false;
                        swiping = true;
                        content.animate().cancel();
                        content.setTranslationX(startTx);
                        deleteBtn.setVisibility(View.VISIBLE);
                        closeOtherMemoRows(MemoSwipeRow.this);
                        ViewParent parent = getParent();
                        if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                    return false;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    swiping = false;
                    return false;
                default:
                    return false;
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    startTx = content.getTranslationX();
                    swiping = true;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = ev.getX() - downX;
                    float tx = startTx + dx;
                    if (tx > 0f) tx = 0f;
                    if (tx < -reveal) tx = -reveal;
                    content.setTranslationX(tx);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    float endTx = content.getTranslationX();
                    boolean open = ev.getActionMasked() == MotionEvent.ACTION_UP
                            && endTx < -reveal * 0.45f;
                    snapRow(open);
                    swiping = false;
                    ViewParent parent = getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(false);
                    return true;
                default:
                    return true;
            }
        }

        private void snapRow(boolean open) {
            content.animate().cancel();
            if (open) {
                deleteBtn.setVisibility(View.VISIBLE);
                content.animate().translationX(-reveal).setDuration(160)
                        .setInterpolator(new DecelerateInterpolator()).start();
            } else {
                content.animate().translationX(0f).setDuration(160)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> {
                            if (Math.abs(content.getTranslationX()) < 0.5f) {
                                deleteBtn.setVisibility(View.INVISIBLE);
                            }
                        }).start();
            }
        }

        void closeRow() {
            snapRow(false);
        }
    }

    private View memoCard(final NoteDb.Memo m) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundBgStroke(skin.inputBg,
                mix(skin.inputBg, skin.accent, 0.12f), 14));
        card.setPadding(dp(16), dp(14), dp(16), dp(13));
        card.setElevation(dp(2));
        card.setClickable(true);
        card.setTag(m.id);
        View.OnLongClickListener dragListener = v -> {
            startMemoDrag(card, m);
            return true;
        };
        card.setOnClickListener(v -> openMemo(m.id));
        card.setOnLongClickListener(dragListener);
        if (m.id == draggingMemoId) card.setAlpha(0.35f);

        List<MemoDoc.Block> blocks = MemoDoc.parse(m.blocks, m.text);
        int imageCount = MemoDoc.imageCount(blocks);
        String text = MemoDoc.plainText(MemoDoc.normalize(blocks)).trim();
        int newline = text.indexOf('\n');
        String title = newline >= 0 ? text.substring(0, newline).trim() : text;
        String preview = newline >= 0 ? text.substring(newline + 1).trim() : "";
        if (title.isEmpty()) title = imageCount > 0 ? L10n.tr("图片便签") : L10n.tr("（空）");

        TextView titleView = new TextView(this);
        titleView.setText(BookLinks.styled(title, skin.accent, false));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp(17));
        titleView.setTextColor(skin.text);
        titleView.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setLineSpacing(0f, 1.28f);
        titleView.setLetterSpacing(0.01f);
        titleView.setOnClickListener(v -> openMemo(m.id));
        titleView.setOnLongClickListener(dragListener);
        BookLinks.enable(titleView);
        card.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (!preview.isEmpty()) {
            TextView previewView = new TextView(this);
            previewView.setText(BookLinks.styled(preview, skin.accent, false));
            previewView.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp(14));
            previewView.setTextColor(skin.sub);
            previewView.setMaxLines(3);
            previewView.setEllipsize(TextUtils.TruncateAt.END);
            previewView.setLineSpacing(0f, 1.32f);
            previewView.setTypeface(skin.face);
            previewView.setOnClickListener(v -> openMemo(m.id));
            previewView.setOnLongClickListener(dragListener);
            BookLinks.enable(previewView);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = dp(4);
            card.addView(previewView, plp);
        }

        TextView dateView = new TextView(this);
        dateView.setText(memoTime(m.updatedAt)
                + (imageCount > 0 ? L10n.tr(" · 图 ") + imageCount : ""));
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        dateView.setTextColor(skin.sub);
        dateView.setTypeface(skin.face);
        dateView.setLetterSpacing(0.05f);
        dateView.setOnClickListener(v -> openMemo(m.id));
        dateView.setOnLongClickListener(dragListener);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(8);
        card.addView(dateView, dlp);
        return card;
    }

    private String memoTime(long ts) {
        LocalDateTime t = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDateTime();
        LocalDate today = LocalDate.now();
        LocalDate d = t.toLocalDate();
        String dayLabel;
        if (d.equals(today)) {
            dayLabel = L10n.tr("今天");
        } else if (d.equals(today.minusDays(1))) {
            dayLabel = L10n.tr("昨天");
        } else {
            String year = d.getYear() != today.getYear() ? d.getYear() + L10n.tr("年") : "";
            dayLabel = year + d.getMonthValue() + L10n.tr("月") + d.getDayOfMonth() + L10n.tr("日");
        }
        String hm = (t.getHour() < 10 ? "0" : "") + t.getHour()
                + ":" + (t.getMinute() < 10 ? "0" : "") + t.getMinute();
        return dayLabel + " " + hm;
    }

    private void pasteClipboardToMemo() {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) {
            toast(L10n.tr("剪贴板是空的"));
            return;
        }
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            toast(L10n.tr("剪贴板是空的"));
            return;
        }
        CharSequence cs = clip.getItemAt(0).coerceToText(this);
        String text = cs == null ? "" : cs.toString().trim();
        if (text.isEmpty()) {
            toast(L10n.tr("剪贴板是空的"));
            return;
        }
        db.insertMemo(text);
        refreshDrawerList();
        toast(L10n.tr("已从剪贴板加到便签"));
    }

    private static class MemoBackupImport {
        final List<NoteDb.Memo> memos;
        final File tempDir;

        MemoBackupImport(List<NoteDb.Memo> memos, File tempDir) {
            this.memos = memos;
            this.tempDir = tempDir;
        }
    }

    private void exportMemoBackup() {
        final List<NoteDb.Memo> memos = db.listMemos();
        if (memos.isEmpty()) {
            toast(L10n.tr("还没有便签可以导出"));
            return;
        }
        showConfirmSheet(L10n.tr("导出便签备份"),
                L10n.tr("共 ") + memos.size() + L10n.tr(" 条。将导出为 ZIP 备份，包含文字、图片、创建和修改时间；文件是明文，请自己保管。"),
                null, L10n.tr("导出"), L10n.tr("取消"), false, this::startMemoBackupPicker);
    }

    private void startMemoBackupPicker() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"));
        intent.putExtra(Intent.EXTRA_TITLE, L10n.tr("随手记-便签备份-") + stamp + ".zip");
        try {
            startActivityForResult(intent, REQ_MEMO_EXPORT);
        } catch (ActivityNotFoundException e) {
            toast(L10n.tr("这台手机没有文件选择器"));
        }
    }

    private void writeMemoBackup(final Uri uri) {
        final List<NoteDb.Memo> memos = db.listMemos();
        new Thread(() -> {
            try {
                JSONObject root = new JSONObject();
                root.put("app", L10n.tr("随手记"));
                root.put("type", "memo-backup");
                root.put("formatVersion", 2);
                root.put("exportedAt", System.currentTimeMillis());
                JSONArray arr = new JSONArray();
                Set<String> imageNames = new HashSet<>();
                for (NoteDb.Memo m : memos) {
                    List<MemoDoc.Block> blocks = MemoDoc.normalize(
                            MemoDoc.parse(m.blocks, m.text));
                    JSONArray blocksArr = new JSONArray(MemoDoc.toJson(blocks));
                    JSONObject item = new JSONObject();
                    item.put("text", MemoDoc.plainText(blocks));
                    item.put("createdAt", m.createdAt);
                    item.put("updatedAt", m.updatedAt);
                    item.put("blocks", blocksArr);
                    arr.put(item);
                    for (String name : MemoDoc.imageFiles(blocks)) {
                        if (MemoImages.isSafeName(name)) imageNames.add(name);
                    }
                }
                root.put("count", arr.length());
                root.put("memos", arr);
                byte[] manifest = root.toString(2).getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = getContentResolver().openOutputStream(uri, "wt")) {
                    if (os == null) throw new IOException(L10n.tr("无法写入文件"));
                    try (ZipOutputStream zos = new ZipOutputStream(os)) {
                        zos.putNextEntry(new ZipEntry("manifest.json"));
                        zos.write(manifest);
                        zos.closeEntry();
                        for (String name : imageNames) {
                            File img = MemoImages.file(this, name);
                            if (img == null || !img.exists()) continue;
                            zos.putNextEntry(new ZipEntry("images/" + name));
                            try (InputStream in = new FileInputStream(img)) {
                                byte[] buf = new byte[8192];
                                int n;
                                while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
                            }
                            zos.closeEntry();
                        }
                    }
                }
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        toast(L10n.tr("已导出 ") + memos.size() + L10n.tr(" 条便签备份"));
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        toast(L10n.tr("导出失败：") + shortMessage(e));
                    }
                });
            }
        }, "memo-backup").start();
    }

    private void importMemoBackup() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_MEMO_IMPORT);
        } catch (ActivityNotFoundException e) {
            toast(L10n.tr("这台手机没有文件选择器"));
        }
    }

    private void readMemoBackup(final Uri uri) {
        new Thread(() -> {
            try {
                MemoImages.cleanupImportTemps(getApplicationContext());
                final MemoBackupImport backup = parseMemoBackup(uri);
                if (backup.memos.isEmpty()) {
                    if (backup.tempDir != null) MemoImages.deleteTree(backup.tempDir);
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) toast(L10n.tr("备份里没有便签"));
                    });
                    return;
                }
                final int current = db.listMemos().size();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        if (backup.tempDir != null) MemoImages.deleteTree(backup.tempDir);
                        return;
                    }
                    showConfirmSheet(L10n.tr("导入便签备份"),
                            L10n.tr("备份共 ") + backup.memos.size() + L10n.tr(" 条，当前已有 ") + current
                                    + L10n.tr(" 条。导入会把备份里还没有的便签加进来，不会删除现有便签；重复导入不会重复添加。"),
                            null, L10n.tr("导入"), L10n.tr("取消"), false, R.drawable.ic_memo,
                            () -> performMemoImport(backup),
                            () -> {
                                if (backup.tempDir != null) {
                                    new Thread(() -> MemoImages.deleteTree(backup.tempDir),
                                            "memo-import-cancel").start();
                                }
                            });
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) toast(L10n.tr("导入失败：") + shortMessage(e));
                });
            }
        }, "memo-import-read").start();
    }

    private MemoBackupImport parseMemoBackup(Uri uri) throws Exception {
        InputStream raw = getContentResolver().openInputStream(uri);
        if (raw == null) throw new IOException(L10n.tr("打不开备份文件"));
        BufferedInputStream in = new BufferedInputStream(raw);
        try {
            in.mark(4);
            int b1 = in.read();
            int b2 = in.read();
            in.reset();
            if (b1 == 'P' && b2 == 'K') {
                return parseZipMemoBackup(in);
            }
            byte[] data;
            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int total = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_MEMO_BACKUP_BYTES) throw new IOException(L10n.tr("备份文件太大"));
                    out.write(buf, 0, n);
                }
                data = out.toByteArray();
            }
            return new MemoBackupImport(parseJsonMemoBackup(data), null);
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    private List<NoteDb.Memo> parseJsonMemoBackup(byte[] data) throws Exception {
        JSONObject root = new JSONObject(new String(data, StandardCharsets.UTF_8));
        if (!"memo-backup".equals(root.optString("type"))) {
            throw new IOException(L10n.tr("这不是随手记的便签备份"));
        }
        if (root.optInt("formatVersion", 0) > 1) {
            throw new IOException(L10n.tr("备份版本太新，请更新应用后再导入"));
        }
        JSONArray arr = root.optJSONArray("memos");
        if (arr == null) throw new IOException(L10n.tr("备份文件缺少便签内容"));
        if (arr.length() > 20000) throw new IOException(L10n.tr("备份里的便签太多"));
        List<NoteDb.Memo> memos = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject item = arr.optJSONObject(i);
            if (item == null) continue;
            if (!item.has("text")) throw new IOException(L10n.tr("备份格式不对"));
            NoteDb.Memo m = new NoteDb.Memo();
            m.text = item.optString("text", "");
            m.createdAt = item.optLong("createdAt", 0L);
            m.updatedAt = item.optLong("updatedAt", m.createdAt);
            if (m.createdAt <= 0L) m.createdAt = System.currentTimeMillis();
            if (m.updatedAt <= 0L) m.updatedAt = m.createdAt;
            memos.add(m);
        }
        return memos;
    }

    private MemoBackupImport parseZipMemoBackup(InputStream in) throws Exception {
        File tempDir = MemoImages.newImportDir(getApplicationContext());
        File imagesDir = new File(tempDir, "images");
        try {
            byte[] manifestBytes = null;
            long totalImageBytes = 0;
            int entries = 0;
            try (ZipInputStream zis = new ZipInputStream(in)) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    entries++;
                    if (entries > MAX_MEMO_BACKUP_ENTRIES) {
                        throw new IOException(L10n.tr("备份里的文件太多"));
                    }
                    String name = entry.getName();
                    if (entry.isDirectory()) {
                        zis.closeEntry();
                        continue;
                    }
                    if ("manifest.json".equals(name)) {
                        if (manifestBytes != null) throw new IOException(L10n.tr("备份里有重复清单"));
                        manifestBytes = readEntryBytes(zis, MAX_MEMO_BACKUP_BYTES, L10n.tr("备份清单太大"));
                    } else if (name.startsWith("images/")) {
                        String base = name.substring("images/".length());
                        if (!MemoImages.isSafeName(base)) {
                            throw new IOException(L10n.tr("备份里的图片名不合法"));
                        }
                        File out = new File(imagesDir, base);
                        if (out.exists()) throw new IOException(L10n.tr("备份里有重复图片"));
                        totalImageBytes += copyEntryToFile(zis, out, MAX_MEMO_BACKUP_IMAGE_BYTES);
                        if (totalImageBytes > MAX_MEMO_BACKUP_ZIP_BYTES) {
                            throw new IOException(L10n.tr("备份里的图片太大"));
                        }
                    }
                    zis.closeEntry();
                }
            }
            if (manifestBytes == null) throw new IOException(L10n.tr("备份文件缺少清单"));
            JSONObject root = new JSONObject(new String(manifestBytes, StandardCharsets.UTF_8));
            if (!"memo-backup".equals(root.optString("type"))) {
                throw new IOException(L10n.tr("这不是随手记的便签备份"));
            }
            if (root.optInt("formatVersion", 0) > 2) {
                throw new IOException(L10n.tr("备份版本太新，请更新应用后再导入"));
            }
            JSONArray arr = root.optJSONArray("memos");
            if (arr == null) throw new IOException(L10n.tr("备份文件缺少便签内容"));
            if (arr.length() > 20000) throw new IOException(L10n.tr("备份里的便签太多"));
            List<NoteDb.Memo> memos = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                if (!item.has("text")) throw new IOException(L10n.tr("备份格式不对"));
                NoteDb.Memo m = new NoteDb.Memo();
                m.text = item.optString("text", "");
                m.createdAt = item.optLong("createdAt", 0L);
                m.updatedAt = item.optLong("updatedAt", m.createdAt);
                if (m.createdAt <= 0L) m.createdAt = System.currentTimeMillis();
                if (m.updatedAt <= 0L) m.updatedAt = m.createdAt;
                JSONArray blocksArr = item.optJSONArray("blocks");
                if (blocksArr != null && blocksArr.length() > 0) {
                    String blocksJson = blocksArr.toString();
                    List<MemoDoc.Block> blocks = MemoDoc.parse(blocksJson, "");
                    for (MemoDoc.Block b : blocks) {
                        if (!b.isImage()) continue;
                        if (!MemoImages.isSafeName(b.file)) {
                            throw new IOException(L10n.tr("备份里的图片名不合法"));
                        }
                        File img = new File(imagesDir, b.file);
                        if (!img.exists()) throw new IOException(L10n.tr("备份里的图片不完整"));
                    }
                    m.blocks = blocksJson;
                    m.text = MemoDoc.plainText(MemoDoc.normalize(blocks));
                } else {
                    m.blocks = "";
                }
                memos.add(m);
            }
            return new MemoBackupImport(memos, tempDir);
        } catch (Exception e) {
            MemoImages.deleteTree(tempDir);
            throw e;
        }
    }

    private static byte[] readEntryBytes(ZipInputStream zis, long limit, String message)
            throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        long total = 0;
        int n;
        while ((n = zis.read(buf)) > 0) {
            total += n;
            if (total > limit) throw new IOException(message);
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static long copyEntryToFile(ZipInputStream zis, File out, long limit)
            throws IOException {
        long total = 0;
        try (FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = zis.read(buf)) > 0) {
                total += n;
                if (total > limit) throw new IOException(L10n.tr("备份里的图片太大"));
                fos.write(buf, 0, n);
            }
        }
        return total;
    }

    private static String memoKey(NoteDb.Memo m) {
        return (m.text == null ? "" : m.text) + "\u0000" + m.createdAt + "\u0000" + m.updatedAt;
    }

    private void performMemoImport(final MemoBackupImport backup) {
        new Thread(() -> {
            try {
                final List<NoteDb.Memo> incoming = backup.memos;
                File imagesDir = backup.tempDir == null ? null : new File(backup.tempDir, "images");
                int added = 0;
                int skipped = 0;
                Set<String> seen = new HashSet<>();
                for (NoteDb.Memo existing : db.listMemos()) seen.add(memoKey(existing));
                for (NoteDb.Memo m : incoming) {
                    String key = memoKey(m);
                    if (!seen.add(key)) {
                        skipped++;
                        continue;
                    }
                    List<MemoDoc.Block> blocks = MemoDoc.normalize(
                            MemoDoc.parse(m.blocks, m.text));
                    if (imagesDir != null) {
                        for (MemoDoc.Block b : blocks) {
                            if (!b.isImage()) continue;
                            if (!MemoImages.isSafeName(b.file)) {
                                throw new IOException(L10n.tr("备份里的图片名不合法"));
                            }
                            File src = new File(imagesDir, b.file);
                            String newName = MemoImages.importBackupFile(
                                    getApplicationContext(), src);
                            b.file = newName;
                        }
                    }
                    String blocksJson = MemoDoc.toJson(blocks);
                    String text = MemoDoc.plainText(blocks);
                    db.insertMemoWithTime(text, blocksJson, m.createdAt, m.updatedAt);
                    added++;
                }
                final int fAdded = added;
                final int fSkipped = skipped;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    refreshDrawerList();
                    if (fAdded == 0) {
                        toast(L10n.tr("没有新便签，跳过 ") + fSkipped + L10n.tr(" 条"));
                    } else {
                        toast(L10n.tr("已导入 ") + fAdded + L10n.tr(" 条便签")
                                + (fSkipped > 0 ? L10n.tr("，跳过 ") + fSkipped + L10n.tr(" 条") : ""));
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) toast(L10n.tr("导入失败：") + shortMessage(e));
                });
            } finally {
                if (backup.tempDir != null) MemoImages.deleteTree(backup.tempDir);
            }
        }, "memo-import").start();
    }

    private void openMemo(long id) {
        hideKeyboard();
        Intent intent = new Intent(this, MemoEditActivity.class);
        intent.putExtra("memo_id", id);
        startActivity(intent);
    }

    private void newMemo() {
        hideKeyboard();
        startActivity(new Intent(this, MemoEditActivity.class));
    }

    private void openDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        refreshDrawerList();
        hideKeyboard();
        drawerLayer.setVisibility(View.VISIBLE);
        drawerDim.setAlpha(0f);
        drawerDim.animate().alpha(0.36f).setDuration(220).start();
        drawerPanel.setTranslationX(-drawerWidth);
        drawerPanel.animate().translationX(0f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    private void closeDrawer() {
        if (!drawerOpen) return;
        closeAllMemoRows();
        drawerOpen = false;
        drawerPanel.animate().translationX(-drawerWidth).setDuration(180)
                .setInterpolator(new DecelerateInterpolator()).start();
        drawerDim.animate().alpha(0f).setDuration(160).withEndAction(() -> {
            if (!drawerOpen) drawerLayer.setVisibility(View.GONE);
        }).start();
    }

    private String hintText() {
        return day.equals(LocalDate.now()) ? L10n.tr("随手记一句…") : L10n.tr("补记这一天…");
    }

    private void refresh(int direction, boolean keepScroll) {
        LocalDate today = LocalDate.now();
        if (day.isAfter(today)) {
            day = today;
            followToday = true;
        }
        if (direction != 0) cancelVoskVoice();

        dateTitle.setText(dateText(day));
        weekdayView.setText(weekdayText(day, today));
        updateAlmanac();
        todayBtn.setVisibility(day.equals(today) ? View.GONE : View.VISIBLE);
        nextArrow.setAlpha(day.isBefore(today) ? 1f : 0.25f);
        setInputHint(hintText());

        listBox.removeAllViews();
        List<NoteDb.Note> notes = db.byDay(day.toString());
        List<NoteDb.Note> carry = new ArrayList<>();
        if (day.equals(today)) carry = db.undoneBefore(today.toString(), 30);

        if (day.equals(today) && !notes.isEmpty()) {
            int undone = 0;
            for (NoteDb.Note n : notes) {
                if (!n.done) undone++;
            }
            TextView banner = new TextView(this);
            banner.setText(L10n.tr("今日总结 · 记了 ") + notes.size() + L10n.tr(" 条 · 待完成 ") + undone + L10n.tr(" 条 ›"));
            banner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            banner.setTextColor(skin.accent);
            banner.setTypeface(skin.face);
            banner.setLetterSpacing(0.04f);
            banner.setPadding(dp(14), dp(10), dp(14), dp(10));
            banner.setBackground(roundBgStroke(skin.chipBg,
                    mix(skin.chipBg, skin.accent, 0.25f), 14));
            banner.setClickable(true);
            banner.setOnClickListener(v -> showSummary());
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(6);
            blp.bottomMargin = dp(4);
            listBox.addView(banner, blp);
        }

        if (!carry.isEmpty()) {
            addSection(L10n.tr("之前待完成 · ") + carry.size(), true);
            int visibleCarry = carryExpanded ? carry.size() : 1;
            for (int i = 0; i < visibleCarry; i++) addRow(carry.get(i), true);
            if (carry.size() > 1) {
                TextView toggle = new TextView(this);
                toggle.setText(carryExpanded
                        ? L10n.tr("收起 ▴")
                        : L10n.tr("展开全部 ") + carry.size() + L10n.tr(" 条 ▾"));
                toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                toggle.setTextColor(skin.accent);
                toggle.setTypeface(skin.face);
                toggle.setGravity(Gravity.CENTER);
                toggle.setPadding(dp(14), dp(8), dp(14), dp(8));
                toggle.setBackground(roundBgStroke(skin.chipBg,
                        mix(skin.chipBg, skin.accent, 0.25f), 14));
                toggle.setClickable(true);
                toggle.setOnClickListener(v -> {
                    carryExpanded = !carryExpanded;
                    refresh(0, true);
                });
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tlp.gravity = Gravity.CENTER_HORIZONTAL;
                tlp.topMargin = dp(2);
                tlp.bottomMargin = dp(2);
                listBox.addView(toggle, tlp);
            }
            addGap(14);
        }

        addSection(day.equals(today) ? L10n.tr("今天的记录") : dateText(day) + L10n.tr(" 的记录"), false);
        for (NoteDb.Note n : notes) addRow(n, false);
        if (notes.isEmpty()) {
            if (day.equals(today)) {
                addEmpty(L10n.tr("今天还什么都没记"), L10n.tr("写一句，或者说一句，都行。"));
            } else {
                addEmpty(L10n.tr("这一天没有记录"), "");
            }
        }

        if (!keepScroll) scroll.scrollTo(0, 0);
        if (direction != 0) {
            float offset = dp(direction < 0 ? 40 : -40);
            listBox.setTranslationX(offset);
            listBox.setAlpha(0f);
            listBox.animate().translationX(0f).alpha(1f).setDuration(160).start();
        } else {
            listBox.setTranslationX(0f);
            listBox.setAlpha(1f);
        }
    }

    private void addSection(String text, boolean accent) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTextColor(accent ? skin.accent : skin.sub);
        tv.setTypeface(skin.face);
        tv.setLetterSpacing(0.12f);
        tv.setPadding(0, dp(14), 0, dp(8));
        listBox.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addGap(int heightDp) {
        View v = new View(this);
        listBox.addView(v, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)));
    }

    private void addEmpty(String title, String sub) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(0, dp(64), 0, 0);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        t.setTextColor(skin.text);
        t.setTypeface(skin.face);
        t.setGravity(Gravity.CENTER);
        box.addView(t);

        if (sub != null && !sub.isEmpty()) {
            TextView s = new TextView(this);
            s.setText(sub);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            s.setTextColor(skin.sub);
            s.setTypeface(skin.face);
            s.setGravity(Gravity.CENTER);
            s.setPadding(0, dp(8), 0, 0);
            box.addView(s);
        }

        listBox.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addRow(final NoteDb.Note n, boolean showDate) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(11), 0, dp(11));
        row.setClickable(true);
        row.setBackgroundResource(selectableBg());

        DoneView doneView = new DoneView(this, n.done, skin);
        doneView.setClickable(true);
        doneView.setOnClickListener(v -> {
            boolean next = !n.done;
            db.setDone(n.id, next);
            n.done = next;
            if (next) {
                ReminderScheduler.cancelNote(this, n.id);
            } else if (n.remindAt > System.currentTimeMillis()) {
                ReminderScheduler.scheduleNote(this, n);
            }
            refresh(0, true);
        });
        row.addView(doneView, new LinearLayout.LayoutParams(dp(28), dp(28)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(10), 0, 0, 0);

        TextView time = new TextView(this);
        time.setText((showDate ? shortDate(n.day) + " " : "") + timeOf(n.ts));
        time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        time.setTextColor(skin.sub);
        time.setTypeface(skin.face);
        time.setLetterSpacing(0.05f);

        TextView body = new TextView(this);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp(17));
        body.setLineSpacing(0f, 1.38f);
        body.setTypeface(skin.face);
        if (n.done) {
            body.setTextColor(skin.sub);
            body.setText(BookLinks.styled(n.text, skin.accent, true));
        } else {
            body.setTextColor(skin.text);
            body.setText(BookLinks.styled(n.text, skin.accent, false));
        }
        BookLinks.enable(body);

        texts.addView(time, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        texts.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (n.remindAt > 0L) {
            TextView tag = new TextView(this);
            boolean passed = n.remindAt <= System.currentTimeMillis();
            tag.setText("⏰ " + reminderText(n.remindAt));
            tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tag.setTextColor(passed ? skin.sub : skin.accent);
            tag.setPadding(0, dp(4), 0, 0);
            tag.setClickable(true);
            tag.setOnClickListener(v -> showRemindDialog(n));
            texts.addView(tag, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView moreBtn = new TextView(this);
        moreBtn.setText("⋯");
        moreBtn.setGravity(Gravity.CENTER);
        moreBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        moreBtn.setTextColor(skin.sub);
        moreBtn.setPadding(dp(8), dp(4), dp(2), dp(4));
        moreBtn.setClickable(true);
        moreBtn.setContentDescription(L10n.tr("更多操作"));
        moreBtn.setOnClickListener(v -> showNoteMenu(n));
        row.addView(moreBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setOnClickListener(v -> showEditDialog(n));
        listBox.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View line = new View(this);
        line.setBackgroundColor(skin.divider);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lineLp.leftMargin = dp(38);
        listBox.addView(line, lineLp);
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

    private void removeLegacyNotificationChannels() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.deleteNotificationChannel("notes");
    }

    private void maybePromptExactAlarm() {
        if (ReminderScheduler.canScheduleExact(this)) return;
        showConfirmSheet(L10n.tr("提醒要准点，还差一步"),
                L10n.tr("系统还没允许随手记使用“闹钟和提醒”。开启后，写有时间的记录才能准点提醒；不开，提醒可能被系统推迟。"),
                null, L10n.tr("去开启"), L10n.tr("稍后"), false, R.drawable.ic_notify,
                this::openExactAlarmSettings);
    }

    private void openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
                return;
            } catch (Exception ignored) {
            }
        }
        toast(L10n.tr("请到系统设置 → 特殊访问权限 → 闹钟和提醒里允许随手记"));
    }

    private String reminderText(long ms) {
        LocalDateTime t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime();
        LocalDate today = LocalDate.now();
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

    private void showRemindDialog(final NoteDb.Note n) {
        if (n.remindAt <= 0L) return;
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(L10n.tr("这条的提醒"))
                .setMessage(reminderText(n.remindAt)
                        + L10n.tr("\n到点会弹通知；办完、删掉或点下面取消都会撤掉提醒。"))
                .setPositiveButton(L10n.tr("取消提醒"), (dialog, which) -> {
                    db.updateRemind(n.id, 0L);
                    n.remindAt = 0L;
                    ReminderScheduler.cancelNote(this, n.id);
                    refresh(0, true);
                    toast(L10n.tr("提醒已取消"));
                })
                .setNegativeButton(L10n.tr("留着"), null)
                .show();
    }

    private void updateAlmanac() {
        if (almanacLunarView == null) return;
        if (!day.equals(almanacDay)) {
            almanacDay = day;
            almanacExpanded = false;
        }
        Almanac.Info info = Almanac.of(day);
        if (!info.ok) {
            if (almanacFestivalsView != null) almanacFestivalsView.setVisibility(View.GONE);
            almanacLunarView.setVisibility(View.GONE);
            almanacYiJiView.setVisibility(View.GONE);
            if (almanacExpandView != null) almanacExpandView.setVisibility(View.GONE);
            almanacGeneration++;
            return;
        }
        almanacLunarView.setVisibility(View.VISIBLE);
        if (info.festivals.isEmpty()) {
            almanacFestivalsView.setVisibility(View.GONE);
        } else {
            almanacFestivalsView.setText(info.festivals);
            almanacFestivalsView.setVisibility(View.VISIBLE);
        }
        almanacLunarView.setText(info.yearZodiac.isEmpty()
                ? info.lunar : info.lunar + " · " + info.yearZodiac);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        appendAlmanacItems(sb, L10n.tr("宜"), info.yi, skin.accent);
        if (!info.ji.isEmpty()) {
            if (sb.length() > 0) sb.append("  ");
            appendAlmanacItems(sb, L10n.tr("忌"), info.ji, deleteColor());
        }
        if (sb.length() == 0) {
            almanacExpanded = false;
            almanacYiJiView.setVisibility(View.GONE);
            if (almanacExpandView != null) almanacExpandView.setVisibility(View.GONE);
            almanacGeneration++;
        } else {
            almanacYiJiView.setText(sb);
            almanacYiJiView.setEllipsize(null);
            almanacYiJiView.setMaxLines(almanacExpanded ? Integer.MAX_VALUE : 3);
            almanacYiJiView.setVisibility(View.VISIBLE);
            if (almanacExpandView != null) almanacExpandView.setVisibility(View.GONE);
            final int generation = ++almanacGeneration;
            final CharSequence rendered = sb;
            if (almanacYiJiView.getWidth() > 0) {
                almanacYiJiView.post(() -> applyAlmanacOverflow(rendered, generation));
            } else {
                final ViewTreeObserver observer = almanacYiJiView.getViewTreeObserver();
                observer.addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        if (almanacYiJiView == null) return;
                        ViewTreeObserver current = almanacYiJiView.getViewTreeObserver();
                        if (current.isAlive()) current.removeOnGlobalLayoutListener(this);
                        applyAlmanacOverflow(rendered, generation);
                    }
                });
            }
        }
    }

    private void applyAlmanacOverflow(CharSequence rendered, int generation) {
        if (almanacYiJiView == null || generation != almanacGeneration) return;
        boolean overflow = almanacOverflows(rendered);
        if (!overflow) almanacExpanded = false;
        almanacYiJiView.setMaxLines((overflow && !almanacExpanded) ? 3 : Integer.MAX_VALUE);
        if (almanacExpandView != null) {
            if (overflow) {
                almanacExpandView.setText(L10n.tr(almanacExpanded ? "收起" : "展开全部"));
                almanacExpandView.setVisibility(View.VISIBLE);
            } else {
                almanacExpandView.setVisibility(View.GONE);
            }
        }
    }

    private boolean almanacOverflows(CharSequence text) {
        if (almanacYiJiView == null || text == null) return false;
        int width = almanacYiJiView.getWidth()
                - almanacYiJiView.getCompoundPaddingLeft()
                - almanacYiJiView.getCompoundPaddingRight();
        if (width <= 0) return false;
        TextPaint paint = almanacYiJiView.getPaint();
        StaticLayout layout = StaticLayout.Builder
                .obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(almanacYiJiView.getLineSpacingExtra(),
                        almanacYiJiView.getLineSpacingMultiplier())
                .setIncludePad(almanacYiJiView.getIncludeFontPadding())
                .setBreakStrategy(almanacYiJiView.getBreakStrategy())
                .setHyphenationFrequency(almanacYiJiView.getHyphenationFrequency())
                .build();
        return layout.getLineCount() > 3;
    }

    private void appendAlmanacItems(SpannableStringBuilder sb, String label,
                                    List<String> items, int labelColor) {
        if (items == null || items.isEmpty()) return;
        int start = sb.length();
        sb.append(label);
        sb.setSpan(new ForegroundColorSpan(labelColor), start, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(" ");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(" ");
            sb.append(items.get(i));
        }
    }

    private String dateText(LocalDate d) {
        String base = d.getMonthValue() + L10n.tr("月") + d.getDayOfMonth() + L10n.tr("日");
        if (d.getYear() != LocalDate.now().getYear()) {
            base = d.getYear() + L10n.tr("年") + base;
        }
        return base;
    }

    private String weekdayText(LocalDate d, LocalDate today) {
        String w = WEEKDAYS[d.getDayOfWeek().getValue() - 1];
        if (d.equals(today)) {
            w = w + L10n.tr(" · 今天");
        } else if (d.equals(today.minusDays(1))) {
            w = w + L10n.tr(" · 昨天");
        }
        return w;
    }

    private void scanOldNotes() {
        List<NoteDb.Note> pending = db.unscannedNotes();
        for (NoteDb.Note n : pending) {
            LocalDateTime created = Instant.ofEpochMilli(n.ts)
                    .atZone(ZoneId.systemDefault()).toLocalDateTime();
            LocalDateTime target = TimeParser.parse(n.text, created);
            long remindAt = target == null ? 0L
                    : target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            db.markScanned(n.id, remindAt);
        }
    }

    private void saveInput() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        voiceRequestId++;
        cancelVoskVoice();
        LocalDateTime target = TimeParser.parse(text, LocalDateTime.now());
        long remindAt = target == null ? 0L
                : target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long noteId = db.add(day.toString(), text, remindAt);
        input.setText("");
        if (listening) cancelListening();
        refresh(0, true);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        ReminderScheduler.schedule(this);
        if (remindAt > 0L) {
            NoteDb.Note tmp = new NoteDb.Note();
            tmp.id = noteId;
            tmp.day = day.toString();
            tmp.text = text;
            tmp.remindAt = remindAt;
            tmp.done = false;
            ReminderScheduler.scheduleNote(this, tmp);
            toast(L10n.tr("记下了，提醒 ") + reminderText(remindAt));
            maybePromptExactAlarm();
        } else {
            toast(L10n.tr("记下了"));
        }
    }

    private void showSummary() {
        final LocalDate d = day;
        final LocalDate today = LocalDate.now();
        List<NoteDb.Note> notes = db.byDay(d.toString());
        if (d.equals(today)) {
            long latest = 0;
            for (NoteDb.Note n : notes) {
                if (n.ts > latest) latest = n.ts;
            }
            Prefs.markSummarySeen(this, d.toString(), latest);
        }
        Intent intent = new Intent(this, SummaryActivity.class);
        intent.putExtra("day", d.toString());
        startActivity(intent);
    }

    private void showWeekSummary() {
        Intent intent = new Intent(this, SummaryActivity.class);
        intent.putExtra("mode", "week");
        startActivity(intent);
    }

    private void showMonthSummary() {
        Intent intent = new Intent(this, SummaryActivity.class);
        intent.putExtra("mode", "month");
        startActivity(intent);
    }

    private void showMenu() {
        hideKeyboard();
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(18), dp(10), dp(18), dp(16));
        addSheetHandle(card);

        TextView title = new TextView(this);
        title.setText(L10n.tr("随手记"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        title.setTextColor(skin.text);
        title.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(14);
        card.addView(title, tlp);

        String[] labels = {L10n.tr("本月总结"), L10n.tr("换个样子"), L10n.tr("字体大小"), L10n.tr("提醒时间"), L10n.tr("语言 / Language"), L10n.tr("使用说明"), L10n.tr("关于")};
        Runnable[] actions = {
                this::showMonthSummary,
                this::chooseSkin,
                this::chooseContentSize,
                this::chooseReminder,
                this::chooseLanguage,
                () -> startActivity(new Intent(this, GuideActivity.class)),
                this::showAbout
        };
        for (int i = 0; i < labels.length; i++) {
            final Runnable action = actions[i];
            LinearLayout row = sheetTextRow(labels[i], v -> {
                dialog.dismiss();
                action.run();
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(i == 0 ? 12 : 8);
            card.addView(row, rlp);
        }

        TextView cancel = sheetPill(L10n.tr("取消"), skin.sub, skin.chipBg, v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(12);
        card.addView(cancel, clp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        card.setAlpha(0f);
        card.setTranslationY(dp(64));
        styleSheetWindow(dialog);
        dialog.show();
        animateSheetCard(card);
    }

    private void chooseLanguage() {
        final String[] names = {L10n.tr("简体中文"), "English"};
        int current = L10n.isEnglish() ? 1 : 0;
        showChoiceSheet(L10n.tr("语言 / Language"), names, current, which -> {
            boolean english = which == 1;
            if (english == L10n.isEnglish()) return;
            cancelVoskVoice();
            L10n.setEnglish(this, english);
            recreate();
        });
    }

    private String skinDisplayName() {
        if (Prefs.SKIN_MINIMAL.equals(skin.id)) return L10n.tr("极简");
        if (Prefs.SKIN_INK.equals(skin.id)) return L10n.tr("夜墨");
        if (Prefs.SKIN_BAMBOO.equals(skin.id)) return L10n.tr("竹青");
        if (Prefs.SKIN_INDIGO.equals(skin.id)) return L10n.tr("靛夜");
        return L10n.tr("纸页");
    }

    private void chooseSkin() {
        hideKeyboard();
        final String[] ids = {Prefs.SKIN_PAPER, Prefs.SKIN_MINIMAL, Prefs.SKIN_INK,
                Prefs.SKIN_BAMBOO, Prefs.SKIN_INDIGO};
        final String[] names = {L10n.tr("纸页"), L10n.tr("极简"), L10n.tr("夜墨"), L10n.tr("竹青"), L10n.tr("靛夜")};
        int current = 0;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(skin.id)) current = i;
        }
        showChoiceSheet(L10n.tr("换个样子"), names, current, which -> {
            Prefs.setSkin(this, ids[which]);
            recreate();
        });
    }

    private void chooseReminder() {
        hideKeyboard();
        final String[] values = {Prefs.REMIND_2230, Prefs.REMIND_2300, Prefs.REMIND_OFF};
        final String[] names = {L10n.tr("每天 22:30"), L10n.tr("每天 23:00"), L10n.tr("关闭提醒")};
        String currentValue = Prefs.remind(this);
        int current = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(currentValue)) current = i;
        }
        showChoiceSheet(L10n.tr("提醒时间"), names, current, which -> {
            Prefs.setRemind(this, values[which]);
            ReminderScheduler.schedule(this);
            if (Prefs.REMIND_OFF.equals(values[which])) {
                toast(L10n.tr("提醒已关闭"));
            } else if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                toast(L10n.tr("已设好，但通知权限没开，提醒弹不出来"));
            } else {
                toast(L10n.tr("已设好每天的提醒"));
                maybePromptExactAlarm();
            }
        });
    }

    private void chooseContentSize() {
        hideKeyboard();
        final String[] values = {Prefs.CONTENT_SMALL, Prefs.CONTENT_NORMAL,
                Prefs.CONTENT_LARGE, Prefs.CONTENT_XLARGE};
        final String[] names = {L10n.tr("小"), L10n.tr("标准"), L10n.tr("大"), L10n.tr("特大")};
        String currentValue = Prefs.contentSize(this);
        int current = 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(currentValue)) current = i;
        }
        showChoiceSheet(L10n.tr("字体大小"), names, current, which -> {
            Prefs.setContentSize(this, values[which]);
            recreate();
        });
    }

    private String appVersionName() {
        try {
            String value = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
            return value == null ? "" : value;
        } catch (Exception e) {
            return "";
        }
    }

    private void emailFeedback() {
        Intent intent = new Intent(Intent.ACTION_SENDTO,
                Uri.parse("mailto:xingxiws@gmail.com"));
        String versionName = appVersionName();
        intent.putExtra(Intent.EXTRA_SUBJECT,
                L10n.tr("随手记") + (versionName.isEmpty() ? "" : " " + versionName) + L10n.tr(" 问题反馈"));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            boolean copied = false;
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(L10n.tr("问题反馈"), "xingxiws@gmail.com"));
                copied = true;
            }
            if (copied) {
                Toast.makeText(this,
                        L10n.tr("作者邮件地址已复制，请发送邮件反馈问题\nxingxiws@gmail.com"),
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this,
                        L10n.tr("请发送邮件反馈问题：xingxiws@gmail.com"),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private int currentVersionCode() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) return (int) info.getLongVersionCode();
            return info.versionCode;
        } catch (Exception ignored) {
            return 0;
        }
    }

    private void cleanupInstalledUpdate() {
        int pending = getSharedPreferences(UPDATE_PREFS, MODE_PRIVATE)
                .getInt(UPDATE_PENDING_CODE, 0);
        if (pending > 0 && currentVersionCode() >= pending) {
            File cached = new File(getCacheDir(), UPDATE_FILE);
            if (cached.exists()) cached.delete();
            getSharedPreferences(UPDATE_PREFS, MODE_PRIVATE).edit()
                    .remove(UPDATE_PENDING_CODE).apply();
            updateDownloadedCode = 0;
        }
    }

    private void markUpdatePending(int code) {
        getSharedPreferences(UPDATE_PREFS, MODE_PRIVATE).edit()
                .putInt(UPDATE_PENDING_CODE, code).apply();
        updateDownloadedCode = code;
    }

    private void checkForUpdate() {
        if (updateDownloading) return;
        cleanupInstalledUpdate();
        toast(L10n.tr("正在检查更新…"));
        updateExecutor.execute(() -> {
            try {
                final JSONObject latest = UpdateClient.fetchLatest();
                updateHandler.post(() -> {
                    if (!isFinishing()) handleLatestUpdate(latest);
                });
            } catch (final Exception e) {
                updateHandler.post(() -> {
                    if (!isFinishing()) toast(L10n.tr("检查更新失败，请稍后重试"));
                });
            }
        });
    }

    private void handleLatestUpdate(final JSONObject latest) {
        int latestCode = latest.optInt("versionCode", 0);
        if (latestCode <= currentVersionCode()) {
            toast(L10n.tr("当前已是最新版本"));
            return;
        }
        final String versionName = latest.optString("versionName", "");
        String notes = latest.optString(L10n.isEnglish() ? "notes_en" : "notes", "");
        if (notes.isEmpty()) notes = latest.optString("notes", "");
        final String apkUrl = latest.optString("apkUrl", "");
        if (apkUrl.isEmpty()) {
            toast(L10n.tr("检查更新失败，请稍后重试"));
            return;
        }
        final File cached = new File(getCacheDir(), UPDATE_FILE);
        boolean cachedValid = false;
        String expectedSha = latest.optString("sha256", "");
        if (cached.isFile() && !expectedSha.isEmpty()) {
            try {
                cachedValid = expectedSha.equalsIgnoreCase(UpdateClient.fileSha256(cached));
            } catch (Exception ignored) {
            }
        }
        if (!cachedValid && cached.isFile()) cached.delete();
        final boolean useCached = cachedValid;
        if (useCached) markUpdatePending(latestCode);

        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(20), dp(12), dp(20), dp(18));
        addSheetHandle(card);
        card.addView(updateText(L10n.tr("发现新版本"), 19, skin.text, true));
        TextView badge = updateText(L10n.tr("版本 ") + versionName, 12, skin.accent, true);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        badge.setBackground(roundBg(skin.chipBg, 12));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.topMargin = dp(8);
        card.addView(badge, badgeLp);
        if (!notes.isEmpty()) {
            TextView note = updateText(notes, 13, skin.sub, false);
            note.setLineSpacing(dp(3), 1.25f);
            LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            noteLp.topMargin = dp(12);
            card.addView(note, noteLp);
        }
        TextView hint = updateText(L10n.tr(useCached
                        ? "该版本已下载完成，点击“立即安装”后由系统确认；安装成功后自动删除安装包。"
                        : "下载完成后点击确认安装，安装成功后自动删除安装包。"),
                12, skin.sub, false);
        hint.setLineSpacing(dp(2), 1.2f);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(12);
        card.addView(hint, hintLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView cancel = sheetPill(L10n.tr("取消"), skin.sub, skin.chipBg, v -> dialog.dismiss());
        row.addView(cancel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView download = sheetPill(L10n.tr(useCached ? "立即安装" : "下载更新"),
                skin.onAccent, skin.accent, v -> {
                    dialog.dismiss();
                    if (useCached) installUpdateApk(cached);
                    else startUpdateDownload(latest);
                });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dlp.leftMargin = dp(8);
        row.addView(download, dlp);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(18);
        card.addView(row, rowLp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        styleSheetWindow(dialog);
        dialog.show();
    }

    private void startUpdateDownload(final JSONObject latest) {
        if (updateDownloading) return;
        final String apkUrl = latest.optString("apkUrl", "");
        if (apkUrl.isEmpty()) {
            toast(L10n.tr("下载失败，请稍后重试"));
            return;
        }
        updateDownloading = true;
        updateDownloadedCode = latest.optInt("versionCode", 0);
        final boolean[] cancelled = {false};
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(20), dp(12), dp(20), dp(18));
        addSheetHandle(card);
        card.addView(updateText(L10n.tr("正在下载更新"), 19, skin.text, true));
        TextView version = updateText(L10n.tr("版本 ") + latest.optString("versionName", ""),
                12, skin.sub, false);
        LinearLayout.LayoutParams versionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        versionLp.topMargin = dp(6);
        card.addView(version, versionLp);

        final ProgressBar progressBar = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setIndeterminate(false);
        if (Build.VERSION.SDK_INT >= 21) {
            progressBar.setProgressTintList(ColorStateList.valueOf(skin.accent));
            progressBar.setProgressBackgroundTintList(ColorStateList.valueOf(skin.chipBg));
        }
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        progressLp.topMargin = dp(16);
        card.addView(progressBar, progressLp);

        final TextView progressText = updateText(L10n.tr("正在准备下载…"), 12, skin.sub, false);
        progressText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textLp.topMargin = dp(8);
        card.addView(progressText, textLp);

        TextView cancel = sheetPill(L10n.tr("取消下载"), skin.sub, skin.chipBg, v -> {
            cancelled[0] = true;
            updateDownloading = false;
            dialog.dismiss();
            toast(L10n.tr("已取消下载"));
        });
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelLp.topMargin = dp(10);
        card.addView(cancel, cancelLp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(root);
        dialog.setCancelable(false);
        styleSheetWindow(dialog);
        dialog.show();

        updateExecutor.execute(() -> {
            final File target = new File(getCacheDir(), UPDATE_FILE);
            try {
                UpdateClient.download(apkUrl, target, latest.optString("sha256", ""),
                        new UpdateClient.Progress() {
                            @Override
                            public void onProgress(final long done, final long total) {
                                updateHandler.post(() -> {
                                    if (cancelled[0] || isFinishing()) return;
                                    if (total > 0) {
                                        int percent = (int) Math.min(100, done * 100 / total);
                                        progressBar.setProgress(percent);
                                        progressText.setText(L10n.tr("已下载 ") + percent + "% · "
                                                + formatBytes(done) + " / " + formatBytes(total));
                                    } else {
                                        progressText.setText(L10n.tr("已下载 ") + formatBytes(done));
                                    }
                                });
                            }
                        }, cancelled);
                updateHandler.post(() -> {
                    updateDownloading = false;
                    if (cancelled[0] || isFinishing()) return;
                    markUpdatePending(updateDownloadedCode);
                    dialog.dismiss();
                    showUpdateInstallDialog(target);
                });
            } catch (InterruptedException ignored) {
                updateHandler.post(() -> {
                    updateDownloading = false;
                    if (!cancelled[0] && !isFinishing()) dialog.dismiss();
                });
            } catch (Exception e) {
                updateHandler.post(() -> {
                    updateDownloading = false;
                    if (!cancelled[0] && !isFinishing()) {
                        dialog.dismiss();
                        toast(L10n.tr("下载失败，请稍后重试"));
                    }
                });
            }
        });
    }

    private void showUpdateInstallDialog(final File apk) {
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(20), dp(12), dp(20), dp(18));
        addSheetHandle(card);
        card.addView(updateText(L10n.tr("下载完成"), 19, skin.text, true));
        TextView message = updateText(L10n.tr("新版本已下载。点击“安装”后将打开系统安装确认界面，安装成功后会自动删除安装包，不占用手机存储空间。"),
                13, skin.sub, false);
        message.setLineSpacing(dp(3), 1.25f);
        LinearLayout.LayoutParams messageLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageLp.topMargin = dp(10);
        card.addView(message, messageLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView later = sheetPill(L10n.tr("稍后"), skin.sub, skin.chipBg, v -> dialog.dismiss());
        row.addView(later, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView install = sheetPill(L10n.tr("安装"), skin.onAccent, skin.accent, v -> {
            dialog.dismiss();
            installUpdateApk(apk);
        });
        LinearLayout.LayoutParams installLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        installLp.leftMargin = dp(8);
        row.addView(install, installLp);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(18);
        card.addView(row, rowLp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        styleSheetWindow(dialog);
        dialog.show();
    }

    private void installUpdateApk(File apk) {
        if (!apk.isFile()) {
            toast(L10n.tr("安装包不存在"));
            return;
        }
        if (Build.VERSION.SDK_INT >= 26
                && !getPackageManager().canRequestPackageInstalls()) {
            updateAwaitingInstallPermission = true;
            toast(L10n.tr("请允许本应用安装未知应用后，再点一次安装"));
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        Uri uri = Uri.parse("content://" + UPDATE_AUTHORITY + "/" + apk.getName());
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast(L10n.tr("没有可用的安装器"));
        }
    }

    private TextView updateText(String text, float sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        view.setTypeface(bold ? Typeface.create(skin.face, Typeface.BOLD) : skin.face);
        view.setLineSpacing(0f, 1.25f);
        return view;
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / 1048576.0);
    }

    private void showAbout() {
        hideKeyboard();
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(20), dp(10), dp(20), dp(18));
        addSheetHandle(card);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(L10n.tr("关于"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        title.setTextColor(skin.text);
        title.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        titleRow.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(14);
        card.addView(titleRow, tlp);

        TextView version = new TextView(this);
        String versionName = appVersionName();
        version.setText(L10n.tr("随手记") + (versionName.isEmpty() ? "" : " " + versionName)
                + " · " + BuildInfo.STAMP + L10n.tr("\n作者：xingxi by DSH Go"));
        version.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        version.setTextColor(skin.sub);
        version.setTypeface(skin.face);
        version.setLetterSpacing(0.06f);
        version.setLineSpacing(0f, 1.25f);
        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        metaRow.addView(version, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView catIcon = new ImageView(this);
        catIcon.setImageResource(R.drawable.cat_about);
        catIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        catIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams catLp = new LinearLayout.LayoutParams(dp(64), dp(64));
        catLp.leftMargin = dp(12);
        metaRow.addView(catIcon, catLp);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(10);
        card.addView(metaRow, mlp);

        TextView appearance = new TextView(this);
        appearance.setText(L10n.tr("当前外观：") + skinDisplayName());
        appearance.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        appearance.setTextColor(skin.sub);
        appearance.setTypeface(skin.face);
        appearance.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = dp(2);
        card.addView(appearance, alp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        TextView body = new TextView(this);
        body.setText(L10n.tr("版本记录：\n\n")
                + Changelog.TEXT
                + L10n.tr("\n黄历：lunar-java（MIT，6tail）\n")
                + L10n.tr("字体：霞鹜文楷 (LXGW WenKai, SIL OFL 1.1)"));
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        body.setTextColor(skin.text);
        body.setTypeface(skin.face);
        body.setLineSpacing(0f, 1.38f);
        body.setPadding(dp(2), 0, dp(2), dp(2));
        scroll.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int aboutHeight = Math.round(getResources().getDisplayMetrics().heightPixels * 0.55f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, aboutHeight);
        slp.topMargin = dp(10);
        card.addView(scroll, slp);

        int feedbackBg = mix(skin.chipBg, skin.accent, skin.dark ? 0.26f : 0.18f);
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView checkUpdate = sheetPill(L10n.tr("检查更新"), skin.onAccent, skin.accent, v -> {
            dialog.dismiss();
            checkForUpdate();
        });
        LinearLayout.LayoutParams cup = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actionRow.addView(checkUpdate, cup);
        TextView feedback = sheetPill(L10n.tr("问题反馈"), skin.accent, feedbackBg, v -> {
            dialog.dismiss();
            emailFeedback();
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        flp.leftMargin = dp(10);
        actionRow.addView(feedback, flp);
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionLp.topMargin = dp(14);
        card.addView(actionRow, actionLp);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        TextView ok = sheetPill(L10n.tr("知道了"), skin.onAccent, skin.accent, v -> dialog.dismiss());
        buttons.addView(ok, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(10);
        card.addView(buttons, btnLp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        card.setAlpha(0f);
        card.setTranslationY(dp(64));
        styleSheetWindow(dialog);
        dialog.show();
        animateSheetCard(card);
    }

    private void showEditDialog(final NoteDb.Note n) {
        hideKeyboard();
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(20), dp(10), dp(20), dp(20));
        addSheetHandle(card);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(L10n.tr("改一改"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        title.setTextColor(skin.text);
        title.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        titleRow.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int deleteColor = deleteColor();
        LinearLayout deleteChip = new LinearLayout(this);
        deleteChip.setOrientation(LinearLayout.HORIZONTAL);
        deleteChip.setGravity(Gravity.CENTER_VERTICAL);
        deleteChip.setPadding(dp(10), dp(8), dp(10), dp(8));
        deleteChip.setClickable(true);
        ColorStateList ripple = ColorStateList.valueOf(
                skin.dark ? 0x33FFFFFF : 0x22000000);
        deleteChip.setBackground(new RippleDrawable(ripple,
                roundBg(mix(skin.inputBg, deleteColor, skin.dark ? 0.22f : 0.10f), 14), null));
        ImageView trash = new ImageView(this);
        trash.setImageResource(R.drawable.ic_trash);
        trash.setColorFilter(deleteColor);
        trash.setScaleType(ImageView.ScaleType.CENTER);
        deleteChip.addView(trash, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView deleteText = new TextView(this);
        deleteText.setText(L10n.tr("删除"));
        deleteText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        deleteText.setTextColor(deleteColor);
        deleteText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams dtlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dtlp.leftMargin = dp(5);
        deleteChip.addView(deleteText, dtlp);
        deleteChip.setOnClickListener(v -> {
            dialog.dismiss();
            confirmDelete(n);
        });
        titleRow.addView(deleteChip);
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trlp.topMargin = dp(14);
        card.addView(titleRow, trlp);

        TextView sub = new TextView(this);
        sub.setText(L10n.tr("改完保存，会重新识别提醒时间"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(skin.sub);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(4);
        card.addView(sub, slp);

        final EditText edit = new EditText(this);
        edit.setText(n.text);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp(17));
        edit.setTextColor(skin.text);
        edit.setTypeface(skin.face);
        edit.setLineSpacing(0f, 1.32f);
        edit.setBackground(roundBgStroke(skin.chipBg,
                mix(skin.chipBg, skin.accent, 0.20f), 16));
        edit.setPadding(dp(15), dp(13), dp(15), dp(13));
        edit.setMinLines(3);
        edit.setMaxLines(6);
        edit.setGravity(Gravity.TOP | Gravity.START);
        edit.setVerticalScrollBarEnabled(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setSelection(edit.getText().length());
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = dp(14);
        card.addView(edit, elp);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(16);
        card.addView(buttons, blp);

        TextView cancel = sheetPill(L10n.tr("取消"), skin.text, skin.chipBg, v -> dialog.dismiss());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        buttons.addView(cancel, lp);

        TextView save = sheetPill(L10n.tr("保存"), skin.onAccent, skin.accent, v -> {
            String text = edit.getText().toString().trim();
            if (text.isEmpty()) {
                toast(L10n.tr("不能留空"));
                return;
            }
            db.updateText(n.id, text);
            LocalDateTime target = TimeParser.parse(text, LocalDateTime.now());
            long remindAt = target == null ? 0L
                    : target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            db.updateRemind(n.id, remindAt);
            n.text = text;
            n.remindAt = remindAt;
            ReminderScheduler.cancelNote(this, n.id);
            if (!n.done && remindAt > System.currentTimeMillis()) {
                ReminderScheduler.scheduleNote(this, n);
            }
            dialog.dismiss();
            refresh(0, true);
        });
        lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(10);
        buttons.addView(save, lp);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.BOTTOM;
        root.addView(card, cardLp);
        // “改一改”面板永远停在键盘弹出后的位置：底部预留约三分之一屏高，
        // 键盘收起时也保持这个位置，打开键盘时面板不再移动。
        int fixedKeyboardReserve = Math.round(
                getResources().getDisplayMetrics().heightPixels * 0.42f);
        root.setPadding(dp(12), 0, dp(12), fixedKeyboardReserve + dp(8));
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(false);

        // 这个面板之后要全屏透明地承接键盘 inset，所以窗口属性必须在 show
        // 之前一次性设好；show 之后再把窗口从 wrap_content 改到全屏，会让
        // 整个对话框跳一下、闪一下。
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams wlp = window.getAttributes();
            wlp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            wlp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            wlp.gravity = Gravity.BOTTOM;
            wlp.dimAmount = 0.42f;
            wlp.windowAnimations = 0;
            window.setAttributes(wlp);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false);
            }
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        }
        card.setAlpha(0f);
        card.setTranslationY(dp(64));
        dialog.show();
        if (window != null) {
            card.animate().alpha(1f).translationY(0f)
                    .setDuration(220)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void showExitSheet() {
        String draft = input == null ? "" : input.getText().toString().trim();
        String message = draft.isEmpty()
                ? L10n.tr("记录和便签都已经保存，下次打开还在。")
                : L10n.tr("输入框里还有没发送的文字，退出后会丢掉；已经保存的记录和便签不会丢。");
        showConfirmSheet(L10n.tr("退出随手记？"), message, null, L10n.tr("退出"), L10n.tr("继续写"),
                false, R.drawable.ic_exit, this::exitApp);
    }

    private void exitApp() {
        hideKeyboard();
        finishAndRemoveTask();
    }

    private void confirmDelete(final NoteDb.Note n) {
        showConfirmSheet(L10n.tr("删除这条？"), L10n.tr("删掉就找不回来了。"), n.text,
                L10n.tr("删除"), L10n.tr("留着"), true, () -> {
                    db.delete(n.id);
                    ReminderScheduler.cancelNote(this, n.id);
                    refresh(0, true);
                    ReminderScheduler.schedule(this);
                });
    }

    private void showNoteMenu(final NoteDb.Note n) {
        hideKeyboard();
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(18), dp(10), dp(18), dp(16));
        addSheetHandle(card);

        TextView overline = new TextView(this);
        overline.setText(L10n.tr("这条记录"));
        overline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        overline.setTextColor(skin.sub);
        overline.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(14);
        card.addView(overline, olp);

        TextView preview = notePreview(n);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(8);
        card.addView(preview, plp);

        int deleteColor = deleteColor();
        int deleteBg = mix(skin.chipBg, deleteColor, skin.dark ? 0.20f : 0.10f);
        LinearLayout editRow = sheetActionRow(L10n.tr("改一改"), R.drawable.ic_edit, skin.accent,
                skin.chipBg, v -> {
                    dialog.dismiss();
                    showEditDialog(n);
                });
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(14);
        card.addView(editRow, rowLp);

        LinearLayout memoRow = sheetActionRow(L10n.tr("移到便签"), R.drawable.ic_memo, skin.accent,
                skin.chipBg, v -> {
                    dialog.dismiss();
                    confirmMoveToMemo(n);
                });
        rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(10);
        card.addView(memoRow, rowLp);

        LinearLayout deleteRow = sheetActionRow(L10n.tr("删除"), R.drawable.ic_trash, deleteColor,
                deleteBg, v -> {
                    dialog.dismiss();
                    confirmDelete(n);
                });
        rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(10);
        card.addView(deleteRow, rowLp);

        TextView cancel = sheetPill(L10n.tr("取消"), skin.sub, skin.chipBg, v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(12);
        card.addView(cancel, clp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        card.setAlpha(0f);
        card.setTranslationY(dp(64));
        styleSheetWindow(dialog);
        dialog.show();
        animateSheetCard(card);
    }

    private void confirmMoveToMemo(final NoteDb.Note n) {
        showConfirmSheet(L10n.tr("移到便签？"), L10n.tr("会从日期页移除，放进便签抽屉；提醒也会取消。"), n.text,
                L10n.tr("移过去"), L10n.tr("算了"), false, () -> moveToMemo(n));
    }

    private boolean memoSearchActive() {
        return memoSearch != null && !memoSearch.getText().toString().trim().isEmpty();
    }

    private void startMemoDrag(final View card, final NoteDb.Memo m) {
        if (memoSearchActive()) {
            toast(L10n.tr("清空搜索后可以拖动排序"));
            return;
        }
        draggingMemoId = m.id;
        dragViewportY = 0f;
        stopMemoDragScroll();
        hideKeyboard();
        ClipData data = ClipData.newPlainText("memo", String.valueOf(m.id));
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(card);
        card.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        boolean started = card.startDragAndDrop(data, shadow, null, 0);
        if (!started) {
            draggingMemoId = -1L;
            toast(L10n.tr("拖动失败，请再试一次"));
            return;
        }
        card.setAlpha(0.35f);
    }

    private boolean handleMemoDrag(View v, DragEvent event) {
        if (draggingMemoId < 0) return false;
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                return true;
            case DragEvent.ACTION_DRAG_LOCATION:
                dragViewportY = event.getY();
                updateMemoDragScroll(dragViewportY);
                reorderMemoForFinger(dragViewportY);
                return true;
            case DragEvent.ACTION_DRAG_ENTERED:
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                stopMemoDragScroll();
                return true;
            case DragEvent.ACTION_DROP:
                dragViewportY = event.getY();
                reorderMemoForFinger(dragViewportY);
                stopMemoDragScroll();
                return true;
            case DragEvent.ACTION_DRAG_ENDED:
                stopMemoDragScroll();
                draggingMemoId = -1L;
                dragViewportY = 0f;
                refreshDrawerList();
                return true;
            default:
                return true;
        }
    }

    private void updateMemoDragScroll(float viewportY) {
        if (drawerScroll == null) return;
        int h = drawerScroll.getHeight();
        int edge = dp(64);
        int dir = 0;
        if (h > edge * 2) {
            if (viewportY < edge) dir = -1;
            else if (viewportY > h - edge) dir = 1;
        }
        if (dir != dragScrollDir) {
            dragScrollDir = dir;
            dragScrollHandler.removeCallbacks(dragScrollRunnable);
            if (dir != 0) dragScrollHandler.post(dragScrollRunnable);
        }
    }

    private void stopMemoDragScroll() {
        dragScrollDir = 0;
        dragScrollHandler.removeCallbacks(dragScrollRunnable);
    }

    private void reorderMemoForFinger(float viewportY) {
        if (draggingMemoId < 0 || drawerScroll == null || drawerList == null) return;
        List<NoteDb.Memo> all = db.listMemos();
        ArrayList<Long> order = new ArrayList<>();
        int draggedIndex = -1;
        for (int i = 0; i < all.size(); i++) {
            long id = all.get(i).id;
            order.add(id);
            if (id == draggingMemoId) draggedIndex = i;
        }
        if (draggedIndex < 0) return;
        float listY = viewportY + drawerScroll.getScrollY() - drawerList.getTop();
        int target = 0;
        for (int i = 0; i < drawerList.getChildCount(); i++) {
            View child = drawerList.getChildAt(i);
            Object tag = child.getTag();
            if (!(tag instanceof Long)) continue;
            long id = (Long) tag;
            if (id == draggingMemoId) continue;
            float center = child.getTop() + child.getHeight() / 2f;
            if (center < listY) target++;
        }
        ArrayList<Long> reordered = new ArrayList<>(order);
        reordered.remove(draggedIndex);
        if (target < 0) target = 0;
        if (target > reordered.size()) target = reordered.size();
        reordered.add(target, draggingMemoId);
        if (!reordered.equals(order)) {
            db.reorderMemos(reordered);
            refreshDrawerList();
        }
    }

    private void confirmDeleteMemo(final NoteDb.Memo m) {
        showConfirmSheet(L10n.tr("删除这条便签？"), L10n.tr("删掉就找不回来了。"), m.text,
                L10n.tr("删除"), L10n.tr("留着"), true, () -> {
                    MemoImages.deleteBlocks(this,
                            MemoDoc.parse(m.blocks, m.text));
                    db.deleteMemo(m.id);
                    refreshDrawerList();
                    MemoImages.cleanupAfterDelete(getApplicationContext());
                });
    }

    private void showConfirmSheet(String title, String message, String snippet,
                                  String positive, String negative, boolean destructive,
                                  Runnable onYes) {
        showConfirmSheet(title, message, snippet, positive, negative, destructive,
                destructive ? R.drawable.ic_trash : R.drawable.ic_memo, onYes);
    }

    private void showConfirmSheet(String title, String message, String snippet,
                                  String positive, String negative, boolean destructive,
                                  int iconRes, Runnable onYes) {
        showConfirmSheet(title, message, snippet, positive, negative, destructive,
                iconRes, onYes, null);
    }

    private void showConfirmSheet(String title, String message, String snippet,
                                  String positive, String negative, boolean destructive,
                                  int iconRes, Runnable onYes, Runnable onNo) {
        hideKeyboard();
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(22), dp(10), dp(22), dp(22));
        addSheetHandle(card);

        int accentColor = destructive ? deleteColor() : skin.accent;
        ImageView badge = new ImageView(this);
        badge.setImageResource(iconRes);
        badge.setColorFilter(destructive ? Color.WHITE : skin.onAccent);
        badge.setScaleType(ImageView.ScaleType.CENTER);
        badge.setBackground(roundBg(accentColor, 22));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(44), dp(44));
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        blp.topMargin = dp(16);
        card.addView(badge, blp);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        titleView.setTextColor(skin.text);
        titleView.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        titleView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(12);
        card.addView(titleView, tlp);

        TextView msg = new TextView(this);
        msg.setText(message);
        msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        msg.setTextColor(skin.sub);
        msg.setGravity(Gravity.CENTER);
        tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(6);
        card.addView(msg, tlp);

        if (!TextUtils.isEmpty(snippet)) {
            TextView preview = previewText(snippet);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = dp(14);
            card.addView(preview, plp);
        }

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(18);
        card.addView(buttons, btnLp);

        TextView noBtn = sheetPill(negative, skin.text, skin.chipBg, v -> {
            dialog.dismiss();
            if (onNo != null) onNo.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        buttons.addView(noBtn, lp);

        TextView yesBtn = sheetPill(positive,
                destructive ? Color.WHITE : skin.onAccent, accentColor, v -> {
                    dialog.dismiss();
                    onYes.run();
                });
        lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(10);
        buttons.addView(yesBtn, lp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        if (onNo != null) dialog.setOnCancelListener(d -> onNo.run());
        card.setAlpha(0f);
        card.setTranslationY(dp(64));
        styleSheetWindow(dialog);
        dialog.show();
        animateSheetCard(card);
    }

    private int deleteColor() {
        return skin.dark ? 0xFFF08A7D : 0xFFC8473A;
    }

    private FrameLayout sheetRoot() {
        FrameLayout root = new FrameLayout(this);
        root.setPadding(dp(12), dp(16), dp(12), dp(16));
        return root;
    }

    private LinearLayout sheetCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundBgStroke(skin.inputBg,
                mix(skin.inputBg, skin.accent, 0.18f), 26));
        card.setElevation(dp(18));
        return card;
    }

    private void addSheetHandle(LinearLayout card) {
        View handle = new View(this);
        handle.setBackground(roundBg(mix(skin.inputBg, skin.sub, 0.35f), 2));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(handle, hp);
    }

    private void styleSheetWindow(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) return;
        // 在 show 之前把窗口定到底部再显示；如果 show 之后再改 gravity 和尺寸，
        // 面板会先闪一下默认位置，再跳到最终位置。
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.gravity = Gravity.CENTER;
        lp.dimAmount = 0.42f;
        lp.windowAnimations = 0;
        window.setAttributes(lp);
        window.setWindowAnimations(0);
    }

    private void animateSheetCard(LinearLayout card) {
        card.animate().alpha(1f).translationY(0f)
                .setDuration(220)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private TextView notePreview(NoteDb.Note n) {
        return previewText(n.text == null ? "" : n.text);
    }

    private TextView previewText(String text) {
        TextView preview = new TextView(this);
        String snippet = text == null ? "" : text.trim();
        preview.setText(snippet);
        preview.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp(15));
        preview.setTextColor(skin.text);
        preview.setTypeface(skin.face);
        preview.setLineSpacing(0f, 1.25f);
        preview.setMaxLines(2);
        preview.setEllipsize(TextUtils.TruncateAt.END);
        preview.setPadding(dp(14), dp(12), dp(14), dp(12));
        preview.setBackground(roundBg(skin.chipBg, 16));
        return preview;
    }

    private TextView sheetPill(String text, int textColor, int bgColor, View.OnClickListener click) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        v.setTextColor(textColor);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(16), dp(13), dp(16), dp(13));
        v.setClickable(true);
        ColorStateList ripple = ColorStateList.valueOf(
                skin.dark ? 0x33FFFFFF : 0x22000000);
        v.setBackground(new RippleDrawable(ripple, roundBg(bgColor, 18), null));
        v.setOnClickListener(click);
        return v;
    }

    private LinearLayout sheetActionRow(String label, int iconRes, int tint, int bgColor,
                                       View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(15), dp(16), dp(15));
        row.setClickable(true);
        ColorStateList ripple = ColorStateList.valueOf(
                skin.dark ? 0x33FFFFFF : 0x22000000);
        row.setBackground(new RippleDrawable(ripple, roundBg(bgColor, 16), null));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(tint);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        row.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        text.setTextColor(tint == skin.accent ? skin.text : tint);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        row.addView(text, tlp);
        row.setOnClickListener(click);
        return row;
    }

    private LinearLayout sheetTextRow(String label, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(15), dp(16), dp(15));
        row.setClickable(true);
        ColorStateList ripple = ColorStateList.valueOf(
                skin.dark ? 0x33FFFFFF : 0x22000000);
        row.setBackground(new RippleDrawable(ripple, roundBg(skin.chipBg, 16), null));
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        text.setTextColor(skin.text);
        text.setTypeface(skin.face);
        row.addView(text, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setGravity(Gravity.CENTER);
        arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        arrow.setTextColor(skin.sub);
        row.addView(arrow, new LinearLayout.LayoutParams(
                dp(24), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(click);
        return row;
    }

    private void showChoiceSheet(String titleText, String[] names, int current,
                                 IntConsumer onPick) {
        hideKeyboard();
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = sheetRoot();
        LinearLayout card = sheetCard();
        card.setPadding(dp(18), dp(10), dp(18), dp(16));
        addSheetHandle(card);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        title.setTextColor(skin.text);
        title.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(14);
        card.addView(title, tlp);

        for (int i = 0; i < names.length; i++) {
            final int which = i;
            LinearLayout row = sheetChoiceRow(names[i], i == current, v -> {
                dialog.dismiss();
                onPick.accept(which);
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(i == 0 ? 12 : 8);
            card.addView(row, rlp);
        }

        TextView cancel = sheetPill(L10n.tr("取消"), skin.sub, skin.chipBg, v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(12);
        card.addView(cancel, clp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        card.setAlpha(0f);
        card.setTranslationY(dp(64));
        styleSheetWindow(dialog);
        dialog.show();
        animateSheetCard(card);
    }

    private LinearLayout sheetChoiceRow(String label, boolean selected,
                                        View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setClickable(true);
        ColorStateList ripple = ColorStateList.valueOf(
                skin.dark ? 0x33FFFFFF : 0x22000000);
        int bg = selected ? mix(skin.chipBg, skin.accent, 0.16f) : skin.chipBg;
        row.setBackground(new RippleDrawable(ripple, roundBg(bg, 16), null));

        FrameLayout radio = new FrameLayout(this);
        View ring = new View(this);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(Color.TRANSPARENT);
        ringBg.setStroke(dp(2), selected ? skin.accent : mix(skin.sub, skin.bg, 0.35f));
        ring.setBackground(ringBg);
        radio.addView(ring, new FrameLayout.LayoutParams(dp(22), dp(22)));
        if (selected) {
            View dot = new View(this);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(skin.accent);
            dot.setBackground(dotBg);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(10), dp(10));
            dlp.gravity = Gravity.CENTER;
            radio.addView(dot, dlp);
        }
        row.addView(radio, new LinearLayout.LayoutParams(dp(26), dp(26)));

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        text.setTextColor(selected ? skin.accent : skin.text);
        text.setTypeface(skin.face);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(10);
        row.addView(text, tlp);
        row.setOnClickListener(click);
        return row;
    }

    private void moveToMemo(final NoteDb.Note n) {
        ReminderScheduler.cancelNote(this, n.id);
        db.insertMemo(n.text);
        db.delete(n.id);
        refresh(0, true);
        ReminderScheduler.schedule(this);
        refreshDrawerList();
        toast(L10n.tr("已移到便签"));
    }

    private void showDatePicker() {
        hideKeyboard();
        final LocalDate today = LocalDate.now();
        DatePickerDialog dialog = new DatePickerDialog(this, dialogTheme(),
                (view, year, month, dayOfMonth) -> {
                    LocalDate picked = LocalDate.of(year, month + 1, dayOfMonth);
                    if (picked.isAfter(today)) picked = today;
                    day = picked;
                    followToday = day.equals(today);
                    refresh(0, false);
                },
                day.getYear(), day.getMonthValue() - 1, day.getDayOfMonth());
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis() + 3600_000L);
        dialog.show();
    }

    private int dialogTheme() {
        return skin.dark ? R.style.DialogDark : R.style.DialogLight;
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !Prefs.notifAsked(this)) {
            Prefs.setNotifAsked(this);
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (requestCode == REQ_AUDIO) {
            if (granted) {
                startVoskVoice();
            } else {
                toast(L10n.tr("没有麦克风权限，只能用文字记"));
            }
        } else if (requestCode == REQ_NOTIF) {
            if (!granted) {
                toast(L10n.tr("没开通知权限，晚上的提醒不会弹出来"));
            } else {
                ReminderScheduler.schedule(this);
            }
        }
    }

    private GradientDrawable micButtonBg(int top, int bottom) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bottom});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(28));
        return g;
    }

    private void setMicState(boolean on) {
        if (micBtn == null) return;
        if (on) {
            micBtn.setImageResource(R.drawable.ic_stop);
            micBtn.setColorFilter(0xFFFFFFFF);
            micBtn.setBackground(micButtonBg(0xFFB23A2E, mix(0xFFB23A2E, 0xFF000000, 0.16f)));
            micBtn.setContentDescription(L10n.tr("停止语音识别"));
        } else {
            micBtn.setImageResource(R.drawable.ic_mic);
            micBtn.setColorFilter(skin.onAccent);
            micBtn.setBackground(micButtonBg(skin.accent,
                    mix(skin.accent, 0xFF000000, 0.16f)));
            micBtn.setContentDescription(L10n.tr("开始语音识别"));
        }
    }

    private void toggleVoice() {
        if (L10n.isEnglish()) return;
        if (voskListening) {
            stopVosk();
            return;
        }
        if (voskPreparing) {
            toast(L10n.tr("语音还在准备中，稍等…"));
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
            return;
        }
        startVoskVoice();
    }

    private void startVoskVoice() {
        if (L10n.isEnglish()) return;
        if (voskPreparing || voskListening) return;
        hideKeyboard();
        input.requestFocus();
        voiceBase = input.getText().toString();
        voiceCommitted = "";
        voicePartial = "";
        voskPreparing = true;
        final int request = ++voiceRequestId;
        toast(L10n.tr("正在准备语音…"));
        new Thread(() -> {
            try {
                OnlineRecognizer loaded = SherpaModelStore.get(getApplicationContext());
                runOnUiThread(() -> {
                    voskModel = loaded;
                    voskPreparing = false;
                    if (request != voiceRequestId || isFinishing() || isDestroyed()) return;
                    beginVoskListening();
                });
            } catch (Throwable t) {
                runOnUiThread(() -> {
                    voskPreparing = false;
                    if (request != voiceRequestId) return;
                    setMicState(false);
                    toast(L10n.tr("语音准备失败：") + shortMessage(t));
                });
            }
        }, "vosk-model").start();
    }

    private void beginVoskListening() {
        if (voskModel == null) return;
        try {
            if (speechService != null) {
                try {
                    speechService.cancel();
                } catch (Exception ignored) {
                }
                try {
                    speechService.shutdown();
                } catch (Exception ignored) {
                }
                speechService = null;
            }
            speechService = new SherpaSpeechService(voskModel, 16000.0f);
            voiceBase = input.getText().toString();
            voiceCommitted = "";
            voicePartial = "";
            final long session = nextVoiceSession++;
            activeVoiceSession = session;
            voskListening = true;
            setMicState(true);
            toast(L10n.tr("正在听，说完再点一下"));
            boolean started = speechService.startListening(new SherpaSpeechService.RecognitionListener() {
                @Override
                public void onPartialResult(String hypothesis) {
                    if (session != activeVoiceSession || !voskListening) return;
                    String partial = cleanChinese(extractJson(hypothesis, "partial"));
                    if (!partial.isEmpty()) {
                        voicePartial = partial;
                        showVoiceText(partial);
                    }
                }

                @Override
                public void onResult(String hypothesis) {
                    if (session != activeVoiceSession || !voskListening) return;
                    String text = cleanChinese(extractJson(hypothesis, "text"));
                    if (!text.isEmpty()) {
                        appendVoiceCommitted(text);
                        voicePartial = "";
                        showVoiceText("");
                    }
                }

                @Override
                public void onFinalResult(String hypothesis) {
                    if (session != activeVoiceSession) return;
                    String text = cleanChinese(extractJson(hypothesis, "text"));
                    if (!text.isEmpty()) {
                        appendVoiceCommitted(text);
                    } else if (!voicePartial.isEmpty()) {
                        appendVoiceCommitted(voicePartial);
                    }
                    voicePartial = "";
                    showVoiceText("");
                    activeVoiceSession = -1L;
                    voskListening = false;
                    setMicState(false);
                    toast(voiceCommitted.isEmpty() ? L10n.tr("没听清，再说一次") : L10n.tr("已转成文字，点 ↑ 保存"));
                }

                @Override
                public void onError(Exception e) {
                    if (session != activeVoiceSession) return;
                    activeVoiceSession = -1L;
                    voskListening = false;
                    setMicState(false);
                    toast(L10n.tr("语音识别出错：") + shortMessage(e));
                }

                @Override
                public void onTimeout() {
                    if (session == activeVoiceSession) stopVosk();
                }
            });
            if (!started) {
                activeVoiceSession = -1L;
                voskListening = false;
                setMicState(false);
                toast(L10n.tr("语音启动失败，请再点一下"));
            }
        } catch (Throwable t) {
            activeVoiceSession = -1L;
            voskListening = false;
            setMicState(false);
            toast(L10n.tr("语音启动失败：") + shortMessage(t));
        }
    }

    private void stopVosk() {
        if (speechService != null) {
            try {
                speechService.stop();
            } catch (Exception ignored) {
            }
        }
        voskListening = false;
        setMicState(false);
    }

    private void cancelVoskVoice() {
        activeVoiceSession = -1L;
        if (voskListening && speechService != null) {
            try {
                speechService.cancel();
            } catch (Exception ignored) {
            }
        }
        voskListening = false;
        if (micBtn != null) setMicState(false);
    }

    private void showVoiceText(String partial) {
        StringBuilder sb = new StringBuilder(voiceBase);
        if (!voiceCommitted.isEmpty()) {
            if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') sb.append(' ');
            sb.append(voiceCommitted);
        }
        if (partial != null && !partial.isEmpty()) {
            if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') sb.append(' ');
            sb.append(partial);
        }
        String text = sb.toString();
        input.setText(text);
        input.setSelection(text.length());
    }

    private void appendVoiceCommitted(String text) {
        if (text == null || text.isEmpty()) return;
        if (voiceCommitted.isEmpty()) {
            voiceCommitted = text;
        } else {
            voiceCommitted = voiceCommitted + " " + text;
        }
    }

    private static String extractJson(String json, String key) {
        if (json == null) return "";
        try {
            return new JSONObject(json).optString(key, "");
        } catch (Exception e) {
            return "";
        }
    }

    private static String cleanChinese(String s) {
        if (s == null) return "";
        s = s.trim();
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\u3000') {
                char prev = out.length() > 0 ? out.charAt(out.length() - 1) : ' ';
                char next = i + 1 < s.length() ? s.charAt(i + 1) : ' ';
                if (isCjk(prev) && isCjk(next)) continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    private static boolean isCjk(char c) {
        return (c >= '\u4e00' && c <= '\u9fff') || (c >= '\u3400' && c <= '\u4dbf');
    }

    private File ensureModelExtracted() throws IOException {
        File base = getFilesDir();
        File top = new File(base, MODEL_DIR_NAME);
        File marker = new File(top, "am" + File.separator + "final.mdl");
        if (marker.exists()) return top;
        deleteRecursive(top);
        ZipInputStream zis = new ZipInputStream(getAssets().open(MODEL_ASSET));
        try {
            ZipEntry entry;
            byte[] buffer = new byte[64 * 1024];
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (name.contains("..")) continue;
                File out = new File(base, name);
                if (entry.isDirectory()) {
                    out.mkdirs();
                } else {
                    File parent = out.getParentFile();
                    if (parent != null) parent.mkdirs();
                    OutputStream os = new FileOutputStream(out);
                    try {
                        int n;
                        while ((n = zis.read(buffer)) > 0) os.write(buffer, 0, n);
                    } finally {
                        os.close();
                    }
                }
                zis.closeEntry();
            }
        } finally {
            zis.close();
        }
        if (marker.exists()) return top;
        File found = findModelDir(base);
        if (found != null) return found;
        throw new IOException(L10n.tr("模型文件不完整"));
    }

    private File findModelDir(File base) {
        if (new File(base, "am/final.mdl").exists()) return base;
        File[] children = base.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory() && new File(child, "am/final.mdl").exists()) return child;
            }
        }
        return null;
    }

    private static void deleteRecursive(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursive(child);
            }
        }
        file.delete();
    }

    private static String shortMessage(Throwable t) {
        if (t == null) return "";
        String m = t.getMessage();
        return (m == null || m.isEmpty()) ? t.getClass().getSimpleName() : m;
    }

    private void shutdownVosk() {
        cancelVoskVoice();
        if (speechService != null) {
            try {
                speechService.shutdown();
            } catch (Exception ignored) {
            }
            speechService = null;
        }
        voskModel = null; // SherpaModelStore keeps the model until the process ends
    }

    private void startVoice() {
        voiceBase = input.getText().toString();
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            fallbackVoiceUi();
            return;
        }
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            if (recognizer == null) {
                fallbackVoiceUi();
                return;
            }
            recognizer.setRecognitionListener(new VoiceListener());
        }
        setInputHint(L10n.tr("正在听…"));
        listening = true;
        setMicState(true);

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN");
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "zh-CN");
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        try {
            recognizer.startListening(intent);
        } catch (Exception e) {
            listening = false;
            setMicState(false);
            setInputHint(hintText());
            toast(L10n.tr("语音识别启动失败，可以改用文字"));
        }
    }

    private void cancelListening() {
        if (recognizer != null) {
            try {
                recognizer.cancel();
            } catch (Exception ignored) {
            }
        }
        listening = false;
        setMicState(false);
        setInputHint(hintText());
    }

    private void finishVoice() {
        listening = false;
        setMicState(false);
        setInputHint(hintText());
    }

    private void setVoiceText(String spoken) {
        String sep = voiceBase.isEmpty() ? "" : " ";
        String text = voiceBase + sep + spoken;
        input.setText(text);
        input.setSelection(text.length());
    }

    private String firstResult(Bundle results) {
        if (results == null) return null;
        ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (list != null && !list.isEmpty()) return list.get(0);
        return null;
    }

    private String voiceError(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_NO_MATCH:
                return L10n.tr("没听清，再说一次");
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return L10n.tr("没等到声音，再说一次");
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return L10n.tr("语音识别要联网，网络不通");
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return L10n.tr("没有麦克风权限");
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return L10n.tr("语音识别正忙，稍后再试");
            case SpeechRecognizer.ERROR_AUDIO:
                return L10n.tr("录音出错了");
            default:
                return L10n.tr("语音识别出错，可以再用文字记");
        }
    }

    private void fallbackVoiceUi() {
        voiceBase = input.getText().toString();
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, L10n.tr("说一句，记下来"));
        try {
            startActivityForResult(intent, REQ_VOICE_UI);
        } catch (ActivityNotFoundException e) {
            toast(L10n.tr("这台手机没有装语音识别服务，只能用文字记"));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VOICE_UI && resultCode == RESULT_OK && data != null) {
            ArrayList<String> list = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (list != null && !list.isEmpty()) {
                setVoiceText(list.get(0));
            }
        } else if (requestCode == REQ_MEMO_EXPORT && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            writeMemoBackup(data.getData());
        } else if (requestCode == REQ_MEMO_IMPORT && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            readMemoBackup(data.getData());
        }
    }

    private class VoiceListener implements RecognitionListener {
        @Override
        public void onReadyForSpeech(Bundle params) {
        }

        @Override
        public void onBeginningOfSpeech() {
        }

        @Override
        public void onRmsChanged(float rmsdB) {
        }

        @Override
        public void onBufferReceived(byte[] buffer) {
        }

        @Override
        public void onEndOfSpeech() {
        }

        @Override
        public void onError(int error) {
            finishVoice();
            toast(voiceError(error));
        }

        @Override
        public void onResults(Bundle results) {
            String spoken = firstResult(results);
            if (spoken != null && !spoken.isEmpty()) {
                setVoiceText(spoken);
            }
            finishVoice();
        }

        @Override
        public void onPartialResults(Bundle partialResults) {
            String spoken = firstResult(partialResults);
            if (spoken != null && !spoken.isEmpty()) {
                setVoiceText(spoken);
            }
        }

        @Override
        public void onEvent(int eventType, Bundle params) {
        }
    }

    private boolean inInputArea(float rawX, float rawY) {
        if (inputBar == null) return false;
        Rect rect = new Rect();
        if (!inputBar.getGlobalVisibleRect(rect)) return false;
        return rect.contains((int) rawX, (int) rawY);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && input != null) {
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        }
        if (input != null) input.clearFocus();
        View focus = getCurrentFocus();
        if (focus != null && focus != input) focus.clearFocus();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (drawerOpen) return super.dispatchTouchEvent(ev);
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = ev.getRawX();
            downY = ev.getRawY();
            trackingSwipe = !inInputArea(downX, downY);
        } else if (action == MotionEvent.ACTION_UP) {
            if (trackingSwipe) {
                trackingSwipe = false;
                float dx = ev.getRawX() - downX;
                float dy = ev.getRawY() - downY;
                if (Math.abs(dx) > dp(64) && Math.abs(dx) > Math.abs(dy) * 1.6f) {
                    MotionEvent cancel = MotionEvent.obtain(ev);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    hideKeyboard();
                    if (dx < 0) {
                        day = day.minusDays(1);
                        followToday = day.equals(LocalDate.now());
                        refresh(-1, false);
                    } else if (day.isBefore(LocalDate.now())) {
                        day = day.plusDays(1);
                        followToday = day.equals(LocalDate.now());
                        refresh(1, false);
                    }
                    return true;
                }
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            trackingSwipe = false;
        }
        return super.dispatchTouchEvent(ev);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    static class DoneView extends View {
        private final boolean done;
        private final int accent;
        private final int onAccent;
        private final int sub;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DoneView(Context context, boolean done, Skin skin) {
            super(context);
            this.done = done;
            this.accent = skin.accent;
            this.onAccent = skin.onAccent;
            this.sub = skin.sub;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float density = getResources().getDisplayMetrics().density;
            float r = Math.min(w, h) / 2f - 3f * density;

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f * density);
            paint.setColor(sub);
            canvas.drawCircle(cx, cy, r, paint);

            if (done) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(accent);
                canvas.drawCircle(cx, cy, r, paint);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2f * density);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setColor(onAccent);
                Path path = new Path();
                path.moveTo(cx - r * 0.45f, cy + r * 0.02f);
                path.lineTo(cx - r * 0.10f, cy + r * 0.36f);
                path.lineTo(cx + r * 0.48f, cy - r * 0.34f);
                canvas.drawPath(path, paint);
            }
        }
    }
}
