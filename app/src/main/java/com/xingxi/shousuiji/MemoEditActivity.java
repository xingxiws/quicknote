package com.xingxi.shousuiji;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.AbsoluteSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;
import com.k2fsa.sherpa.onnx.OnlineRecognizer;

import java.util.ArrayList;
import java.io.File;
import java.util.List;

public class MemoEditActivity extends Activity {
    private static final int REQ_IMAGE = 51;
    private static final int REQ_CAMERA = 52;
    private static final int REQ_EDIT_IMAGE = 53;
    private static final int REQ_AUDIO = 54;

    private MainActivity.Skin skin;
    private NoteDb db;
    private TextView deleteBtn;
    private TextView actionBtn;
    private TextView hintView;
    private TextView addImageBtn;
    private TextView cameraBtn;
    private ImageView voiceBtn;
    private LinearLayout voiceBar;
    private TextView voiceLabel;
    private ScrollView readView;
    private ScrollView editView;
    private LinearLayout readBlocks;
    private LinearLayout editBlocks;
    private float contentScale = 1f;
    private long memoId;
    private boolean editing;
    private List<MemoDoc.Block> blocks = new ArrayList<>();
    private String lastSavedSignature = "";
    private EditText focusedInput;
    private MemoDoc.Block pendingImageBlock;
    private int pendingSelStart = -1;
    private int pendingSelEnd = -1;
    private File pendingCameraFile;
    private MemoDoc.Block pendingEditBlock;
    private OnlineRecognizer memoVoskModel;
    private SherpaSpeechService memoSpeechService;
    private boolean memoVoskListening;
    private boolean memoVoskPreparing;
    private String memoVoiceCommitted = "";
    private String memoVoicePartial = "";
    private int memoVoiceRequestId;
    private long memoVoiceSession = -1L;
    private long memoNextVoiceSession = 1L;
    private MemoDoc.Block memoVoiceBlock;
    private EditText memoVoiceEditor;
    private String memoVoicePrefix = "";
    private String memoVoiceSuffix = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        skin = MainActivity.skinOf(this, Prefs.skin(this));
        contentScale = Prefs.contentScale(this);
        db = new NoteDb(this);
        long id = getIntent() == null ? 0L : getIntent().getLongExtra("memo_id", 0L);
        boolean isNew = id <= 0L;
        if (!isNew) {
            NoteDb.Memo memo = db.getMemo(id);
            if (memo != null) {
                memoId = memo.id;
                blocks = MemoDoc.parse(memo.blocks, memo.text);
            } else {
                isNew = true;
            }
        }
        lastSavedSignature = MemoDoc.toJson(MemoDoc.normalize(blocks));
        editing = isNew;
        if (!isNew && getIntent() != null && getIntent().getBooleanExtra("edit", false)) {
            editing = true;
        }
        if (savedInstanceState != null) {
            editing = savedInstanceState.getBoolean("editing", editing);
        }
        if (savedInstanceState != null) {
            String pendingCamera = savedInstanceState.getString("camera_pending");
            if (pendingCamera != null && !pendingCamera.isEmpty()) {
                pendingCameraFile = new File(pendingCamera);
            }
        }
        getWindow().setSoftInputMode(
                (isNew ? WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                        : WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
                        | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        buildUi();
        applyEditingState();
        if (savedInstanceState != null && pendingCameraFile != null) {
            restoreCameraTarget(savedInstanceState);
        }
        if (isNew) {
            editView.post(() -> {
                EditText first = firstTextEditor();
                if (first != null) {
                    first.requestFocus();
                    showKeyboard(first);
                }
            });
        } else {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(editView.getWindowToken(), 0);
        }
    }

    private void buildUi() {
        int topColor = mix(skin.bg, skin.accent, skin.dark ? 0.10f : 0.06f);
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

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topColor, skin.bg}));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(18), dp(10), dp(12), dp(6));

        TextView back = new TextView(this);
        back.setText("‹");
        back.setGravity(Gravity.CENTER);
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        back.setTextColor(skin.sub);
        back.setBackground(roundBg(skin.chipBg, 21));
        back.setClickable(true);
        back.setOnClickListener(v -> saveAndFinish());
        back.setContentDescription(L10n.tr("返回并保存"));
        top.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));

        TextView label = new TextView(this);
        label.setText(L10n.tr("便签"));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        label.setTextColor(skin.sub);
        label.setTypeface(skin.face);
        label.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.leftMargin = dp(14);
        top.addView(label, llp);

        deleteBtn = new TextView(this);
        deleteBtn.setText(L10n.tr("删除"));
        deleteBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        deleteBtn.setTextColor(skin.sub);
        deleteBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        deleteBtn.setClickable(true);
        deleteBtn.setOnClickListener(v -> confirmDelete());
        top.addView(deleteBtn);

        actionBtn = new TextView(this);
        actionBtn.setText(L10n.tr("完成"));
        actionBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        actionBtn.setTextColor(skin.accent);
        actionBtn.setTypeface(Typeface.DEFAULT_BOLD);
        actionBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        actionBtn.setClickable(true);
        top.addView(actionBtn);
        root.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        metaRow.setPadding(dp(24), 0, dp(18), dp(2));
        hintView = new TextView(this);
        hintView.setText(L10n.tr("自动保存"));
        hintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hintView.setTextColor(skin.sub);
        metaRow.addView(hintView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        cameraBtn = new TextView(this);
        cameraBtn.setText(L10n.tr("拍照"));
        cameraBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        cameraBtn.setTextColor(skin.accent);
        cameraBtn.setTypeface(skin.face);
        cameraBtn.setPadding(dp(8), dp(6), dp(8), dp(6));
        cameraBtn.setClickable(true);
        cameraBtn.setFocusable(false);
        cameraBtn.setContentDescription(L10n.tr("拍照插入图片"));
        cameraBtn.setOnClickListener(v -> takePhoto());
        metaRow.addView(cameraBtn);

        addImageBtn = new TextView(this);
        addImageBtn.setText(L10n.tr("插图"));
        addImageBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        addImageBtn.setTextColor(skin.accent);
        addImageBtn.setTypeface(skin.face);
        addImageBtn.setPadding(dp(8), dp(6), dp(8), dp(6));
        addImageBtn.setClickable(true);
        addImageBtn.setFocusable(false);
        addImageBtn.setContentDescription(L10n.tr("在光标处插入图片"));
        addImageBtn.setOnClickListener(v -> pickImage());
        metaRow.addView(addImageBtn);

        root.addView(metaRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View editorRule = new View(this);
        editorRule.setBackgroundColor(mix(skin.bg, skin.sub, 0.16f));
        LinearLayout.LayoutParams editorRuleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        editorRuleLp.leftMargin = dp(24);
        editorRuleLp.rightMargin = dp(24);
        root.addView(editorRule, editorRuleLp);

        readView = new ScrollView(this);
        readView.setFillViewport(true);
        readView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        readView.setBackgroundColor(Color.TRANSPARENT);
        readBlocks = new LinearLayout(this);
        readBlocks.setOrientation(LinearLayout.VERTICAL);
        readBlocks.setPadding(dp(24), dp(16), dp(24), dp(28));
        readView.addView(readBlocks, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(readView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        editView = new ScrollView(this);
        editView.setFillViewport(true);
        editView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        editView.setBackgroundColor(Color.TRANSPARENT);
        editBlocks = new LinearLayout(this);
        editBlocks.setOrientation(LinearLayout.VERTICAL);
        editBlocks.setPadding(dp(24), dp(16), dp(24), dp(28));
        editView.addView(editBlocks, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(editView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        voiceBar = new LinearLayout(this);
        voiceBar.setOrientation(LinearLayout.VERTICAL);
        voiceBar.setGravity(Gravity.CENTER_HORIZONTAL);
        voiceBar.setPadding(0, dp(10), 0, dp(18));
        voiceBar.setVisibility(View.GONE);

        voiceBtn = new ImageView(this);
        voiceBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        voiceBtn.setPadding(dp(16), dp(16), dp(16), dp(16));
        voiceBtn.setElevation(dp(2));
        voiceBtn.setClickable(true);
        voiceBtn.setFocusable(false);
        voiceBtn.setOnClickListener(v -> toggleMemoVoice());
        voiceBar.addView(voiceBtn, new LinearLayout.LayoutParams(dp(64), dp(64)));

        voiceLabel = new TextView(this);
        voiceLabel.setText(L10n.tr("语音输入"));
        voiceLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        voiceLabel.setTextColor(skin.accent);
        voiceLabel.setTypeface(skin.face);
        voiceLabel.setGravity(Gravity.CENTER_HORIZONTAL);
        voiceLabel.setPadding(0, dp(7), 0, 0);
        voiceLabel.setClickable(true);
        voiceLabel.setFocusable(false);
        voiceLabel.setOnClickListener(v -> toggleMemoVoice());
        voiceBar.addView(voiceLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(voiceBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
    }

    private void applyEditingState() {
        actionBtn.setText(editing ? L10n.tr("完成") : L10n.tr("编辑"));
        actionBtn.setOnClickListener(v -> {
            if (editing) saveAndFinish();
            else startEditing();
        });
        deleteBtn.setVisibility(editing && memoId > 0L ? View.VISIBLE : View.GONE);
        addImageBtn.setVisibility(editing ? View.VISIBLE : View.GONE);
        cameraBtn.setVisibility(editing ? View.VISIBLE : View.GONE);
        if (voiceBar != null) {
            voiceBar.setVisibility(editing && !L10n.isEnglish() ? View.VISIBLE : View.GONE);
        }
        setMemoVoiceState(false);
        hintView.setText(editing ? L10n.tr("自动保存") : L10n.tr("只读"));
        if (editing) {
            renderEditBlocks();
            readView.setVisibility(View.GONE);
            editView.setVisibility(View.VISIBLE);
        } else {
            renderReadBlocks();
            editView.setVisibility(View.GONE);
            readView.setVisibility(View.VISIBLE);
        }
    }

    private void startEditing() {
        if (editing) return;
        editing = true;
        applyEditingState();
        EditText last = lastTextEditor();
        if (last != null) {
            last.requestFocus();
            last.setSelection(last.length());
            showKeyboard(last);
        }
    }

    private void ensureEditableBlocks() {
        if (blocks.isEmpty()) blocks.add(MemoDoc.Block.text(""));
        if (blocks.get(0).isImage()) blocks.add(0, MemoDoc.Block.text(""));
        if (blocks.get(blocks.size() - 1).isImage()) blocks.add(MemoDoc.Block.text(""));
    }

    private void renderEditBlocks() {
        cancelMemoVoice();
        ensureEditableBlocks();
        editBlocks.removeAllViews();
        focusedInput = null;
        final int linkColor = memoLinkColor();
        for (int i = 0; i < blocks.size(); i++) {
            final MemoDoc.Block block = blocks.get(i);
            if (block.isImage()) {
                editBlocks.addView(makeEditImage(block), spacedParams(true));
            } else {
                EditText edit = new BookLinks.LinkEditText(this);
                edit.setTag(block);
                edit.setBackgroundColor(Color.TRANSPARENT);
                edit.setHintTextColor(skin.sub);
                edit.setTextColor(skin.text);
                edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp(18));
                edit.setTypeface(skin.face);
                edit.setLineSpacing(0f, 1.45f);
                edit.setLetterSpacing(0.015f);
                edit.setGravity(Gravity.TOP | Gravity.START);
                edit.setInputType(InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
                edit.setPadding(0, dp(4), 0, dp(4));
                edit.setMinHeight(dp(30));
                edit.setVerticalScrollBarEnabled(false);
                if (block.text != null && !block.text.isEmpty()) {
                    edit.setText(block.text);
                } else {
                    setEditHint(edit, L10n.tr("写点什么…"));
                }
                BookLinks.styleEditable(edit.getText(), linkColor);
                edit.addTextChangedListener(new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    }

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {
                    }

                    @Override
                    public void afterTextChanged(Editable s) {
                        block.text = s.toString();
                        BookLinks.styleEditable(s, linkColor);
                    }
                });
                edit.setOnFocusChangeListener((v, hasFocus) -> {
                    if (hasFocus) focusedInput = (EditText) v;
                });
                editBlocks.addView(edit, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }
    }

    private View makeEditImage(final MemoDoc.Block block) {
        FrameLayout holder = new FrameLayout(this);
        holder.setTag(block);
        holder.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Bitmap bitmap = MemoImages.load(this, block.file, 1200);
        if (bitmap != null) {
            ImageView image = new ImageView(this);
            image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setBackground(roundBg(skin.chipBg, 14));
            image.setContentDescription(L10n.tr("便签图片"));
            image.setImageBitmap(bitmap);
            image.setOnClickListener(v -> showImageViewer(block.file));
            holder.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            TextView missing = new TextView(this);
            missing.setText(L10n.tr("图片不见了"));
            missing.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            missing.setTextColor(skin.sub);
            missing.setGravity(Gravity.CENTER);
            missing.setBackground(roundBg(skin.chipBg, 14));
            missing.setMinHeight(dp(100));
            holder.addView(missing, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(100)));
        }

        TextView del = new TextView(this);
        del.setText(L10n.tr("删图"));
        del.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        del.setTextColor(Color.WHITE);
        del.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        del.setPadding(dp(8), dp(4), dp(8), dp(4));
        del.setBackground(roundBg(0xAA000000, 12));
        del.setClickable(true);
        del.setContentDescription(L10n.tr("删除图片"));
        del.setOnClickListener(v -> deleteImageBlock(block));
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        dlp.topMargin = dp(8);
        dlp.rightMargin = dp(8);
        holder.addView(del, dlp);
        holder.bringChildToFront(del);
        del.setElevation(dp(4));

        TextView edit = new TextView(this);
        edit.setText(L10n.tr("编辑"));
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        edit.setTextColor(Color.WHITE);
        edit.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        edit.setPadding(dp(8), dp(4), dp(8), dp(4));
        edit.setBackground(roundBg(0xAA000000, 12));
        edit.setClickable(true);
        edit.setContentDescription(L10n.tr("编辑图片"));
        edit.setOnClickListener(v -> openImageEditor(block));
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        elp.bottomMargin = dp(8);
        elp.rightMargin = dp(8);
        holder.addView(edit, elp);
        edit.setElevation(dp(4));

        TextView drag = new TextView(this);
        drag.setText(L10n.tr("拖动"));
        drag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        drag.setTextColor(Color.WHITE);
        drag.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        drag.setPadding(dp(8), dp(4), dp(8), dp(4));
        drag.setBackground(roundBg(0xAA000000, 12));
        drag.setClickable(true);
        drag.setContentDescription(L10n.tr("按住拖动排序"));
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        glp.topMargin = dp(8);
        glp.leftMargin = dp(8);
        holder.addView(drag, glp);
        drag.setElevation(dp(4));
        installDragHandle(drag, holder, block);
        return holder;
    }

    private void installDragHandle(View drag, final View holder, final MemoDoc.Block block) {
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        drag.setOnTouchListener(new View.OnTouchListener() {
            private float downRawY;
            private boolean dragging;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawY = event.getRawY();
                        dragging = false;
                        if (v.getParent() != null) {
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dy = event.getRawY() - downRawY;
                        if (!dragging && Math.abs(dy) > slop) {
                            dragging = true;
                            hideKeyboard();
                            holder.setAlpha(0.86f);
                            holder.setElevation(dp(12));
                        }
                        if (dragging) {
                            holder.setTranslationY(dy);
                            autoScrollDuringDrag(event.getRawY());
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (v.getParent() != null) {
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                        }
                       if (dragging) {
                            int dropIndex = dropTargetIndex(holder, event.getRawY());
                            resetDraggedHolder(holder);
                            moveImageBlock(block, dropIndex);
                        } else {
                            resetDraggedHolder(holder);
                        }
                        dragging = false;
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        if (v.getParent() != null) {
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                        }
                        resetDraggedHolder(holder);
                        dragging = false;
                        return true;
                    default:
                        return true;
                }
            }
        });
    }

    private void resetDraggedHolder(View holder) {
        holder.setTranslationY(0f);
        holder.setAlpha(1f);
        holder.setElevation(0f);
    }

    private void autoScrollDuringDrag(float rawY) {
        if (editView == null) return;
        int[] loc = new int[2];
        editView.getLocationOnScreen(loc);
        float y = rawY - loc[1];
        int margin = dp(64);
        int step = dp(10);
        if (y < margin) editView.scrollBy(0, -step);
        else if (y > editView.getHeight() - margin) editView.scrollBy(0, step);
    }

    private int dropTargetIndex(View draggedHolder, float rawY) {
        if (editBlocks == null) return -1;
        int[] loc = new int[2];
        editBlocks.getLocationOnScreen(loc);
        float y = rawY - loc[1];
        int dropIndex = 0;
        for (int i = 0; i < editBlocks.getChildCount(); i++) {
            View child = editBlocks.getChildAt(i);
            if (child == draggedHolder) continue;
            float center = child.getTop() + child.getHeight() / 2f;
            if (y > center) dropIndex++;
        }
        return dropIndex;
    }

    private void moveImageBlock(MemoDoc.Block block, int dropIndex) {
        if (block == null || dropIndex < 0) return;
        int from = blocks.indexOf(block);
        if (from < 0) return;
        blocks.remove(from);
        int insert = Math.max(0, Math.min(dropIndex, blocks.size()));
        blocks.add(insert, block);
        renderEditBlocks();
        saveIfNeeded();
    }

    private View makeReadImage(final MemoDoc.Block block) {
        Bitmap bitmap = MemoImages.load(this, block.file, 1200);
        if (bitmap != null) {
            ImageView image = new ImageView(this);
            image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setBackground(roundBg(skin.chipBg, 14));
            image.setContentDescription(L10n.tr("便签图片"));
            image.setImageBitmap(bitmap);
            image.setOnClickListener(v -> showImageViewer(block.file));
            return image;
        }
        TextView missing = new TextView(this);
        missing.setText(L10n.tr("图片不见了"));
        missing.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        missing.setTextColor(skin.sub);
        missing.setGravity(Gravity.CENTER);
        missing.setBackground(roundBg(skin.chipBg, 14));
        missing.setMinHeight(dp(100));
        return missing;
    }

    private LinearLayout.LayoutParams spacedParams(boolean topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (topMargin) {
            lp.topMargin = dp(12);
            lp.bottomMargin = dp(12);
        }
        return lp;
    }

    private void renderReadBlocks() {
        readBlocks.removeAllViews();
        boolean first = true;
        for (MemoDoc.Block block : blocks) {
            if (block.isImage()) {
                View image = makeReadImage(block);
                LinearLayout.LayoutParams lp = spacedParams(true);
                if (first) {
                    lp.topMargin = 0;
                    first = false;
                }
                readBlocks.addView(image, lp);
            } else {
                String value = block.text == null ? "" : block.text.trim();
                if (value.isEmpty()) continue;
                TextView text = new TextView(this);
                text.setText(BookLinks.styled(value, memoLinkColor(), false));
                text.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp(18));
                text.setTextColor(skin.text);
                text.setTypeface(skin.face);
                text.setLineSpacing(0f, 1.45f);
                text.setLetterSpacing(0.015f);
                text.setGravity(Gravity.TOP | Gravity.START);
                text.setTextIsSelectable(true);
                text.setPadding(0, dp(4), 0, dp(4));
                BookLinks.enable(text);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                readBlocks.addView(text, lp);
                first = false;
            }
        }
    }

    private void pickImage() {
        if (!editing) return;
        capturePendingTarget();
        hideKeyboard();
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQ_IMAGE);
        } catch (ActivityNotFoundException e) {
            toast(L10n.tr("这台手机没有图片选择器"));
        }
    }

    private void capturePendingTarget() {
        EditText targetEditor = focusedInput;
        if (targetEditor == null || !(targetEditor.getTag() instanceof MemoDoc.Block)) {
            targetEditor = lastTextEditor();
        }
        if (targetEditor == null) {
            ensureEditableBlocks();
            renderEditBlocks();
            targetEditor = firstTextEditor();
        }
        pendingImageBlock = targetEditor == null ? null : (MemoDoc.Block) targetEditor.getTag();
        if (targetEditor != null) {
            int start = targetEditor.getSelectionStart();
            int end = targetEditor.getSelectionEnd();
            if (start < 0) start = targetEditor.length();
            if (end < start) end = start;
            pendingSelStart = start;
            pendingSelEnd = end;
        } else {
            pendingSelStart = -1;
            pendingSelEnd = -1;
        }
    }

    private void takePhoto() {
        if (!editing) return;
        capturePendingTarget();
        File file;
        try {
            file = MemoImages.newCameraFile(this);
        } catch (Exception e) {
            toast(L10n.tr("无法准备拍照"));
            return;
        }
        pendingCameraFile = file;
        Uri uri = MemoCameraProvider.uriFor(file);
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri(L10n.tr("拍照"), uri));
        for (ResolveInfo info : getPackageManager().queryIntentActivities(
                intent, PackageManager.MATCH_DEFAULT_ONLY)) {
            if (info.activityInfo != null) {
                grantUriPermission(info.activityInfo.packageName, uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            }
        }
        hideKeyboard();
        try {
            startActivityForResult(intent, REQ_CAMERA);
        } catch (ActivityNotFoundException e) {
            file.delete();
            pendingCameraFile = null;
            toast(L10n.tr("这台手机没有相机应用"));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EDIT_IMAGE) {
            MemoDoc.Block target = pendingEditBlock;
            pendingEditBlock = null;
            if (resultCode == RESULT_OK && data != null) {
                String newFile = data.getStringExtra("file");
                String oldFile = data.getStringExtra("old_file");
                if (target == null && oldFile != null) {
                    for (MemoDoc.Block block : blocks) {
                        if (block.isImage() && oldFile.equals(block.file)) {
                            target = block;
                            break;
                        }
                    }
                }
                if (target != null && newFile != null && blocks.indexOf(target) >= 0) {
                    String old = target.file;
                    target.file = newFile;
                    target.width = data.getIntExtra("width", target.width);
                    target.height = data.getIntExtra("height", target.height);
                    if (editing) renderEditBlocks();
                    else renderReadBlocks();
                    saveIfNeeded();
                    if (old != null && !old.equals(newFile)) {
                        MemoImages.delete(this, old);
                    }
                    toast(L10n.tr("图片已更新"));
                }
            }
            return;
        }
        if (requestCode == REQ_CAMERA) {
            final File file = pendingCameraFile;
            pendingCameraFile = null;
            if (file == null) {
                if (resultCode == RESULT_OK) toast(L10n.tr("拍照没有返回图片"));
                return;
            }
            if (!file.exists() || file.length() <= 0) {
                file.delete();
                if (resultCode == RESULT_OK) toast(L10n.tr("拍照没有返回图片"));
                return;
            }
            new Thread(() -> {
                try {
                    final MemoImages.Incoming incoming = MemoImages.importFile(
                            getApplicationContext(), file);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        insertImage(incoming);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            toast(L10n.tr("拍照图片处理失败"));
                        }
                    });
                } finally {
                    file.delete();
                }
            }, "memo-camera-import").start();
            return;
        }
        if (requestCode != REQ_IMAGE || resultCode != RESULT_OK || data == null) return;
        final Uri uri = data.getData();
        if (uri == null) return;
        new Thread(() -> {
            try {
                final MemoImages.Incoming incoming = MemoImages.importFromUri(
                        getApplicationContext(), uri);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    insertImage(incoming);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) toast(L10n.tr("图片添加失败"));
                });
            }
        }, "memo-image-import").start();
    }

    private void insertImage(MemoImages.Incoming incoming) {
        if (!editing) return;
        MemoDoc.Block image = MemoDoc.Block.image(incoming.name, incoming.width, incoming.height);
        MemoDoc.Block target = pendingImageBlock;
        int index = target == null ? -1 : blocks.indexOf(target);
        MemoDoc.Block afterBlock = null;
        if (index >= 0) {
            String text = target.text == null ? "" : target.text;
            int start = Math.max(0, Math.min(pendingSelStart, text.length()));
            int end = Math.max(start, Math.min(pendingSelEnd, text.length()));
            String before = text.substring(0, start);
            String after = text.substring(end);
            blocks.remove(index);
            if (!before.isEmpty()) blocks.add(index++, MemoDoc.Block.text(before));
            blocks.add(index++, image);
            afterBlock = MemoDoc.Block.text(after);
            blocks.add(index, afterBlock);
        } else {
            blocks.add(image);
            afterBlock = MemoDoc.Block.text("");
            blocks.add(afterBlock);
        }
        renderEditBlocks();
        saveIfNeeded();
        if (afterBlock != null) {
            focusBlock(afterBlock, 0, true);
        }
    }

    private void deleteImageBlock(MemoDoc.Block block) {
        int index = blocks.indexOf(block);
        if (index < 0) return;
        blocks.remove(index);
        MemoImages.delete(this, block.file);
        blocks = MemoDoc.normalize(blocks);
        ensureEditableBlocks();
        renderEditBlocks();
        saveIfNeeded();
        focusLastTextBlock(true);
    }

    private EditText firstTextEditor() {
        for (int i = 0; i < editBlocks.getChildCount(); i++) {
            View v = editBlocks.getChildAt(i);
            if (v instanceof EditText) return (EditText) v;
        }
        return null;
    }

    private EditText lastTextEditor() {
        for (int i = editBlocks.getChildCount() - 1; i >= 0; i--) {
            View v = editBlocks.getChildAt(i);
            if (v instanceof EditText) return (EditText) v;
        }
        return null;
    }

    private EditText editorForBlock(MemoDoc.Block block) {
        for (int i = 0; i < editBlocks.getChildCount(); i++) {
            View v = editBlocks.getChildAt(i);
            if (v instanceof EditText && v.getTag() == block) return (EditText) v;
        }
        return null;
    }

    private void focusBlock(MemoDoc.Block block, int pos, boolean showKeyboard) {
        EditText editor = editorForBlock(block);
        if (editor == null) return;
        editor.post(() -> {
            editor.requestFocus();
            editor.setSelection(Math.max(0, Math.min(pos, editor.length())));
            if (showKeyboard) showKeyboard(editor);
        });
    }

    private void focusLastTextBlock(boolean showKeyboard) {
        EditText last = lastTextEditor();
        if (last == null) return;
        last.post(() -> {
            last.requestFocus();
            last.setSelection(last.length());
            if (showKeyboard) showKeyboard(last);
        });
    }

    private void showKeyboard(EditText edit) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(editView.getWindowToken(), 0);
    }

    private void showImageViewer(String fileName) {
        Bitmap bitmap = MemoImages.load(this, fileName, 2400);
        if (bitmap == null) {
            toast(L10n.tr("图片不见了"));
            return;
        }
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        ZoomImageView zoom = new ZoomImageView(this);
        zoom.setBitmap(bitmap);
        zoom.setTapListener(dialog::dismiss);
        root.addView(zoom, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.setOnClickListener(v -> dialog.dismiss());
        TextView hint = new TextView(this);
        hint.setText(L10n.tr("双指缩放 · 点一下返回"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setTextColor(0x99FFFFFF);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(16), dp(12), dp(16), dp(16));
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        root.addView(hint, hlp);
        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 1f;
            window.setAttributes(lp);
            window.setWindowAnimations(0);
        }
        dialog.show();
    }

    private void openImageEditor(MemoDoc.Block block) {
        if (!editing || block == null || !block.isImage()) return;
        pendingEditBlock = block;
        hideKeyboard();
        Intent intent = new Intent(this, ImageEditorActivity.class);
        intent.putExtra("file", block.file);
        try {
            startActivityForResult(intent, REQ_EDIT_IMAGE);
        } catch (ActivityNotFoundException e) {
            pendingEditBlock = null;
            toast(L10n.tr("图片编辑页打不开"));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_AUDIO) return;
        boolean granted = grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (granted) {
            startMemoVoice();
        } else {
            toast(L10n.tr("没有麦克风权限，不能语音输入"));
        }
    }

    private void setMemoVoiceState(boolean on) {
        if (voiceBtn == null) return;
        if (on) {
            voiceBtn.setImageResource(R.drawable.ic_stop);
            voiceBtn.setColorFilter(0xFFFFFFFF);
            voiceBtn.setBackground(micButtonBg(0xFFB23A2E, mix(0xFFB23A2E, 0xFF000000, 0.16f), 18));
            voiceBtn.setContentDescription(L10n.tr("停止语音输入"));
            if (voiceLabel != null) {
                voiceLabel.setText(L10n.tr("正在听，点方块结束"));
                voiceLabel.setTextColor(deleteColor());
            }
        } else {
            voiceBtn.setImageResource(R.drawable.ic_mic);
            voiceBtn.setColorFilter(skin.onAccent);
            voiceBtn.setBackground(micButtonBg(skin.accent, mix(skin.accent, 0xFF000000, 0.16f), 32));
            voiceBtn.setContentDescription(L10n.tr("语音输入到光标处"));
            if (voiceLabel != null) {
                voiceLabel.setText(L10n.tr("语音输入"));
                voiceLabel.setTextColor(skin.accent);
            }
        }
    }

    private GradientDrawable micButtonBg(int top, int bottom, int radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bottom});
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private void toggleMemoVoice() {
        if (L10n.isEnglish()) return;
        if (memoVoskListening) {
            stopMemoVoice();
            return;
        }
        if (memoVoskPreparing) {
            toast(L10n.tr("语音还在准备中，稍等…"));
            return;
        }
        if (!editing) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
            return;
        }
        startMemoVoice();
    }

    private EditText memoVoiceTargetEditor() {
        EditText target = focusedInput;
        if (target != null) {
            Object tag = target.getTag();
            if (!(tag instanceof MemoDoc.Block) || !blocks.contains(tag)) target = null;
        }
        if (target == null) target = lastTextEditor();
        if (target == null && editing) {
            ensureEditableBlocks();
            renderEditBlocks();
            target = lastTextEditor();
        }
        return target;
    }

    private void startMemoVoice() {
        if (L10n.isEnglish()) return;
        if (memoVoskPreparing || memoVoskListening) return;
        EditText target = memoVoiceTargetEditor();
        if (target == null) {
            toast(L10n.tr("先点一下要输入文字的位置"));
            return;
        }
        target.requestFocus();
        hideKeyboard();
        target.requestFocus();
        Object tag = target.getTag();
        if (!(tag instanceof MemoDoc.Block)) return;
        MemoDoc.Block block = (MemoDoc.Block) tag;
        if (!blocks.contains(block)) return;
        int start = target.getSelectionStart();
        int end = target.getSelectionEnd();
        if (start < 0) {
            start = target.length();
            end = start;
        }
        if (end < start) {
            int tmp = start;
            start = end;
            end = tmp;
        }
        String current = target.getText().toString();
        start = Math.min(start, current.length());
        end = Math.min(end, current.length());
        memoVoiceBlock = block;
        memoVoiceEditor = target;
        memoVoicePrefix = current.substring(0, start);
        memoVoiceSuffix = current.substring(end);
        memoVoiceCommitted = "";
        memoVoicePartial = "";
        focusedInput = target;
        memoVoskPreparing = true;
        final int request = ++memoVoiceRequestId;
        toast(L10n.tr("正在准备语音…"));
        new Thread(() -> {
            try {
                final OnlineRecognizer loaded = SherpaModelStore.get(getApplicationContext());
                runOnUiThread(() -> {
                    memoVoskPreparing = false;
                    if (request != memoVoiceRequestId || isFinishing() || isDestroyed()) return;
                    memoVoskModel = loaded;
                    beginMemoVoiceListening();
                });
            } catch (Throwable t) {
                runOnUiThread(() -> {
                    memoVoskPreparing = false;
                    if (request != memoVoiceRequestId) return;
                    setMemoVoiceState(false);
                    toast(L10n.tr("语音准备失败：") + shortMessage(t));
                });
            }
        }, "memo-vosk-model").start();
    }

    private void beginMemoVoiceListening() {
        if (memoVoskModel == null) return;
        try {
            if (memoSpeechService != null) {
                try {
                    memoSpeechService.cancel();
                } catch (Exception ignored) {
                }
                try {
                    memoSpeechService.shutdown();
                } catch (Exception ignored) {
                }
                memoSpeechService = null;
            }
            memoSpeechService = new SherpaSpeechService(memoVoskModel, 16000.0f);
            memoVoiceCommitted = "";
            memoVoicePartial = "";
            final long session = memoNextVoiceSession++;
            memoVoiceSession = session;
            memoVoskListening = true;
            setMemoVoiceState(true);
            toast(L10n.tr("正在听，说完再点一下"));
            boolean started = memoSpeechService.startListening(new SherpaSpeechService.RecognitionListener() {
                @Override
                public void onPartialResult(String hypothesis) {
                    if (session != memoVoiceSession || !memoVoskListening) return;
                    String partial = cleanChinese(extractJson(hypothesis, "partial"));
                    if (!partial.isEmpty()) {
                        memoVoicePartial = partial;
                        showMemoVoiceText(partial);
                    }
                }

                @Override
                public void onResult(String hypothesis) {
                    if (session != memoVoiceSession) return;
                    String text = cleanChinese(extractJson(hypothesis, "text"));
                    if (!text.isEmpty()) {
                        appendMemoVoiceCommitted(text);
                        memoVoicePartial = "";
                        showMemoVoiceText("");
                    }
                }

                @Override
                public void onFinalResult(String hypothesis) {
                    if (session != memoVoiceSession) return;
                    String text = cleanChinese(extractJson(hypothesis, "text"));
                    if (!text.isEmpty()) {
                        appendMemoVoiceCommitted(text);
                    } else if (!memoVoicePartial.isEmpty()) {
                        appendMemoVoiceCommitted(memoVoicePartial);
                    }
                    boolean hadText = !memoVoiceCommitted.isEmpty();
                    memoVoicePartial = "";
                    if (hadText) showMemoVoiceText("");
                    memoVoiceSession = -1L;
                    memoVoskListening = false;
                    setMemoVoiceState(false);
                    saveIfNeeded();
                    toast(hadText ? L10n.tr("已转成文字，可以继续编辑") : L10n.tr("没听清，再说一次"));
                }

                @Override
                public void onError(Exception e) {
                    if (session != memoVoiceSession) return;
                    memoVoiceSession = -1L;
                    memoVoskListening = false;
                    setMemoVoiceState(false);
                    toast(L10n.tr("语音识别出错：") + shortMessage(e));
                }

                @Override
                public void onTimeout() {
                    if (session == memoVoiceSession) stopMemoVoice();
                }
            });
            if (!started) {
                memoVoiceSession = -1L;
                memoVoskListening = false;
                setMemoVoiceState(false);
                toast(L10n.tr("语音启动失败，请再点一下"));
            }
        } catch (Throwable t) {
            memoVoiceSession = -1L;
            memoVoskListening = false;
            setMemoVoiceState(false);
            toast(L10n.tr("语音启动失败：") + shortMessage(t));
        }
    }

    private void stopMemoVoice() {
        if (memoSpeechService != null) {
            try {
                memoSpeechService.stop();
            } catch (Exception ignored) {
            }
        }
        memoVoskListening = false;
        setMemoVoiceState(false);
    }

    private void cancelMemoVoice() {
        memoVoiceRequestId++;
        memoVoiceSession = -1L;
        if (memoSpeechService != null) {
            try {
                memoSpeechService.cancel();
            } catch (Exception ignored) {
            }
        }
        memoVoskListening = false;
        memoVoskPreparing = false;
        setMemoVoiceState(false);
    }

    private void shutdownMemoVoice() {
        cancelMemoVoice();
        if (memoSpeechService != null) {
            try {
                memoSpeechService.shutdown();
            } catch (Exception ignored) {
            }
            memoSpeechService = null;
        }
        memoVoskModel = null;
    }

    private void showMemoVoiceText(String partial) {
        MemoDoc.Block block = memoVoiceBlock;
        EditText editor = memoVoiceEditor;
        if (block == null || editor == null || !blocks.contains(block)) return;
        memoVoicePartial = partial == null ? "" : partial;
        StringBuilder inserted = new StringBuilder();
        if (!memoVoiceCommitted.isEmpty()) inserted.append(memoVoiceCommitted);
        if (!memoVoicePartial.isEmpty()) {
            if (inserted.length() > 0) {
                char a = inserted.charAt(inserted.length() - 1);
                char b = memoVoicePartial.charAt(0);
                if (needsSpace(a, b)) inserted.append(' ');
            }
            inserted.append(memoVoicePartial);
        }
        String text = memoVoicePrefix + inserted + memoVoiceSuffix;
        editor.setText(text);
        int pos = Math.min(memoVoicePrefix.length() + inserted.length(), text.length());
        editor.setSelection(pos);
    }

    private void appendMemoVoiceCommitted(String text) {
        if (text == null || text.isEmpty()) return;
        if (memoVoiceCommitted.isEmpty()) {
            memoVoiceCommitted = text;
        } else {
            char a = memoVoiceCommitted.charAt(memoVoiceCommitted.length() - 1);
            char b = text.charAt(0);
            memoVoiceCommitted = memoVoiceCommitted + (needsSpace(a, b) ? " " : "") + text;
        }
    }

    private static boolean needsSpace(char a, char b) {
        return isAsciiWord(a) && isAsciiWord(b);
    }

    private static boolean isAsciiWord(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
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

    private static String shortMessage(Throwable t) {
        if (t == null) return "";
        String m = t.getMessage();
        return (m == null || m.isEmpty()) ? t.getClass().getSimpleName() : m;
    }

    private int memoLinkColor() {
        return skin.dark ? 0xFF7FB2FF : 0xFF1F5FCC;
    }

    private void saveAndFinish() {
        cancelMemoVoice();
        saveIfNeeded();
        finish();
    }

    private void saveIfNeeded() {
        if (db == null) return;
        List<MemoDoc.Block> normalized = MemoDoc.normalize(blocks);
        String json = MemoDoc.toJson(normalized);
        if (json.equals(lastSavedSignature)) return;
        if (normalized.isEmpty()) {
            if (memoId > 0L) {
                db.deleteMemo(memoId);
                memoId = 0L;
                MemoImages.cleanupAfterDelete(getApplicationContext());
            }
            lastSavedSignature = json;
            if (deleteBtn != null) deleteBtn.setVisibility(View.GONE);
            return;
        }
        String text = MemoDoc.plainText(normalized);
        if (memoId > 0L) {
            db.updateMemo(memoId, text, json);
        } else {
            long now = System.currentTimeMillis();
            memoId = db.insertMemoWithTime(text, json, now, now);
        }
        lastSavedSignature = json;
        if (deleteBtn != null) {
            deleteBtn.setVisibility(editing && memoId > 0L ? View.VISIBLE : View.GONE);
        }
    }

    private void confirmDelete() {
        if (memoId <= 0L) return;
        hideKeyboard();
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = new FrameLayout(this);
        root.setPadding(dp(12), dp(16), dp(12), dp(16));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundBgStroke(skin.inputBg,
                mix(skin.inputBg, skin.accent, 0.18f), 26));
        card.setElevation(dp(18));
        card.setPadding(dp(22), dp(10), dp(22), dp(22));
        addSheetHandle(card);

        int deleteColor = deleteColor();
        ImageView badge = new ImageView(this);
        badge.setImageResource(R.drawable.ic_trash);
        badge.setColorFilter(Color.WHITE);
        badge.setScaleType(ImageView.ScaleType.CENTER);
        badge.setBackground(roundBg(deleteColor, 22));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(44), dp(44));
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        blp.topMargin = dp(16);
        card.addView(badge, blp);

        TextView title = new TextView(this);
        title.setText(L10n.tr("删除这条便签？"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(skin.text);
        title.setTypeface(Typeface.create(skin.face, Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(12);
        card.addView(title, tlp);

        TextView message = new TextView(this);
        message.setText(L10n.tr("删掉就找不回来了。"));
        message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        message.setTextColor(skin.sub);
        message.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(6);
        card.addView(message, mlp);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        TextView noBtn = sheetPill(L10n.tr("留着"), skin.text, skin.chipBg, v -> dialog.dismiss());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        buttons.addView(noBtn, lp);
        TextView yesBtn = sheetPill(L10n.tr("删除"), Color.WHITE, deleteColor, v -> {
            dialog.dismiss();
            deleteMemoNow();
        });
        lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(10);
        buttons.addView(yesBtn, lp);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(18);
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

    private void deleteMemoNow() {
        MemoImages.deleteBlocks(this, blocks);
        db.deleteMemo(memoId);
        memoId = 0L;
        lastSavedSignature = "";
        blocks.clear();
        inputCleanup();
        MemoImages.cleanupAfterDelete(getApplicationContext());
        finish();
    }

    private void inputCleanup() {
        readBlocks.removeAllViews();
        editBlocks.removeAllViews();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("editing", editing);
        if (pendingCameraFile != null) {
            outState.putString("camera_pending", pendingCameraFile.getAbsolutePath());
            int targetIndex = blocks.indexOf(pendingImageBlock);
            outState.putInt("camera_target_index", targetIndex);
            outState.putInt("camera_sel_start", pendingSelStart);
            outState.putInt("camera_sel_end", pendingSelEnd);
            if (pendingImageBlock != null && pendingImageBlock.isText()) {
                outState.putString("camera_target_text", pendingImageBlock.text);
            }
        }
    }

    private void restoreCameraTarget(Bundle state) {
        int index = state.getInt("camera_target_index", -1);
        String targetText = state.getString("camera_target_text");
        MemoDoc.Block target = null;
        if (index >= 0 && index < blocks.size() && blocks.get(index).isText()
                && (targetText == null || targetText.equals(blocks.get(index).text))) {
            target = blocks.get(index);
        }
        if (target == null && targetText != null) {
            for (MemoDoc.Block block : blocks) {
                if (block.isText() && targetText.equals(block.text)) {
                    target = block;
                    break;
                }
            }
        }
        if (target != null) {
            pendingImageBlock = target;
            pendingSelStart = state.getInt("camera_sel_start", target.text.length());
            pendingSelEnd = state.getInt("camera_sel_end", pendingSelStart);
        }
    }

    @Override
    protected void onPause() {
        cancelMemoVoice();
        super.onPause();
        saveIfNeeded();
    }

    @Override
    public void onBackPressed() {
        saveAndFinish();
    }

    @Override
    protected void onDestroy() {
        shutdownMemoVoice();
        if (db != null) db.close();
        super.onDestroy();
    }

    private int deleteColor() {
        return skin.dark ? 0xFFF08A7D : 0xFFC8473A;
    }

    private void addSheetHandle(LinearLayout card) {
        View handle = new View(this);
        handle.setBackground(roundBg(mix(skin.inputBg, skin.sub, 0.35f), 2));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(handle, hp);
    }

    private TextView sheetPill(String text, int textColor, int bgColor,
                               View.OnClickListener click) {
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

    private void styleSheetWindow(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) return;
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

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private float contentSp(float baseSp) {
        return baseSp * contentScale;
    }

    private void setEditHint(EditText edit, String text) {
        SpannableString hint = new SpannableString(text);
        int px = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                18f, getResources().getDisplayMetrics()));
        hint.setSpan(new AbsoluteSizeSpan(px), 0, hint.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        edit.setHint(hint);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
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

    private static int mix(int base, int other, float ratio) {
        int r = Math.round(Color.red(base) * (1f - ratio) + Color.red(other) * ratio);
        int g = Math.round(Color.green(base) * (1f - ratio) + Color.green(other) * ratio);
        int b = Math.round(Color.blue(base) * (1f - ratio) + Color.blue(other) * ratio);
        return Color.rgb(r, g, b);
    }
}
