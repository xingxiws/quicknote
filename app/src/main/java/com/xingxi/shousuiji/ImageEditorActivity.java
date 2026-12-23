package com.xingxi.shousuiji;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Full-screen crop / rotate editor. Saves a new image file and returns its name. */
public class ImageEditorActivity extends Activity {
    private static final int MAX_EDIT_SIDE = 2400;

    private ImageCropView cropView;
    private TextView hintView;
    private TextView cropBtn;
    private Bitmap currentBitmap;
    private boolean dirty;
    private String originalFile;
    private MainActivity.Skin skin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        skin = MainActivity.skinOf(this, Prefs.skin(this));
        originalFile = getIntent().getStringExtra("file");
        currentBitmap = MemoImages.load(this, originalFile, MAX_EDIT_SIDE);
        if (currentBitmap == null) {
            Toast.makeText(this, L10n.tr("图片不见了"), Toast.LENGTH_SHORT).show();
            setResult(RESULT_CANCELED);
            finish();
            return;
        }

        Window win = getWindow();
        win.setStatusBarColor(Color.BLACK);
        win.setNavigationBarColor(Color.BLACK);
        int vis = win.getDecorView().getSystemUiVisibility();
        vis &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        win.getDecorView().setSystemUiVisibility(vis);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(16), dp(10), dp(16), dp(6));

        TextView cancel = button(L10n.tr("取消"), 0xFFB8B8B8, 16);
        cancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        top.addView(cancel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView title = new TextView(this);
        title.setText(L10n.tr("编辑图片"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(Color.WHITE);
        title.setTypeface(skin.face);
        title.setGravity(Gravity.CENTER);
        top.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView spacer = new TextView(this);
        spacer.setText(L10n.tr("取消"));
        spacer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        spacer.setTextColor(Color.TRANSPARENT);
        spacer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        top.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        cropView = new ImageCropView(this);
        cropView.setBitmap(currentBitmap);
        root.addView(cropView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        hintView = new TextView(this);
        hintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hintView.setTextColor(0xFFB8B8B8);
        hintView.setTypeface(skin.face);
        hintView.setGravity(Gravity.CENTER);
        hintView.setPadding(dp(16), dp(8), dp(16), dp(8));
        root.addView(hintView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(dp(8), dp(4), dp(8), dp(14));
        ImageView rotateLeft = rotationButton(R.drawable.ic_rotate_left, L10n.tr("向左旋转"));
        rotateLeft.setOnClickListener(v -> rotate(-90));
        ImageView rotateRight = rotationButton(R.drawable.ic_rotate_right, L10n.tr("向右旋转"));
        rotateRight.setOnClickListener(v -> rotate(90));
        cropBtn = button(L10n.tr("裁剪"), Color.WHITE, 16);
        cropBtn.setOnClickListener(v -> toggleCrop());
        TextView save = button(L10n.tr("保存"), skin.accent, 16);
        save.setOnClickListener(v -> saveAndFinish());
        bottom.addView(rotateLeft, toolParams());
        bottom.addView(rotateRight, toolParams());
        bottom.addView(cropBtn, toolParams());
        bottom.addView(save, toolParams());
        root.addView(bottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        updateHint();
    }

    private TextView button(String text, int color, int sizeSp) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextColor(color);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        button.setTypeface(skin.face);
        button.setGravity(Gravity.CENTER);
        button.setClickable(true);
        button.setFocusable(false);
        button.setPadding(dp(6), dp(12), dp(6), dp(12));
        return button;
    }

    private ImageView rotationButton(int drawable, String description) {
        ImageView button = new ImageView(this);
        button.setImageResource(drawable);
        button.setColorFilter(Color.WHITE);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setContentDescription(description);
        button.setClickable(true);
        button.setFocusable(false);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        return button;
    }

    private LinearLayout.LayoutParams toolParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(2);
        return lp;
    }

    private void updateHint() {
        if (cropView.isCropMode()) {
            hintView.setText(L10n.tr("在图片上拖出要保留的区域，再点「完成裁剪」"));
            cropBtn.setText(L10n.tr("完成裁剪"));
        } else if (dirty) {
            hintView.setText(L10n.tr("可继续旋转或裁剪，完成后点保存"));
            cropBtn.setText(L10n.tr("裁剪"));
        } else {
            hintView.setText(L10n.tr("用两侧箭头调整方向；点「裁剪」框选保留区域"));
            cropBtn.setText(L10n.tr("裁剪"));
        }
    }

    private void toggleCrop() {
        if (cropView.isCropMode()) {
            applyCrop();
        } else {
            cropView.setCropMode(true);
        }
        updateHint();
    }

    private void applyCrop() {
        Rect rect = cropView.getCropRectInBitmap();
        cropView.setCropMode(false);
        if (rect == null || currentBitmap == null) return;
        if (rect.left == 0 && rect.top == 0
                && rect.right == currentBitmap.getWidth()
                && rect.bottom == currentBitmap.getHeight()) {
            return;
        }
        Bitmap cropped = Bitmap.createBitmap(currentBitmap, rect.left, rect.top,
                rect.width(), rect.height());
        if (cropped != currentBitmap) {
            currentBitmap.recycle();
            currentBitmap = cropped;
            dirty = true;
            cropView.setBitmap(currentBitmap);
        }
    }

    private void rotate(int degrees) {
        if (currentBitmap == null) return;
        if (cropView.isCropMode()) applyCrop();
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        Bitmap rotated = Bitmap.createBitmap(currentBitmap, 0, 0,
                currentBitmap.getWidth(), currentBitmap.getHeight(), matrix, true);
        if (rotated != currentBitmap) {
            currentBitmap.recycle();
            currentBitmap = rotated;
        }
        dirty = true;
        cropView.setBitmap(currentBitmap);
        updateHint();
    }

    private void saveAndFinish() {
        if (cropView.isCropMode()) applyCrop();
        if (!dirty || currentBitmap == null) {
            setResult(RESULT_CANCELED);
            finish();
            return;
        }
        try {
            MemoImages.Incoming incoming = MemoImages.saveBitmap(this, currentBitmap);
            Intent result = new Intent();
            result.putExtra("file", incoming.name);
            result.putExtra("old_file", originalFile);
            result.putExtra("width", incoming.width);
            result.putExtra("height", incoming.height);
            setResult(RESULT_OK, result);
            finish();
        } catch (Exception e) {
            Toast.makeText(this, L10n.tr("图片保存失败"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (currentBitmap != null) {
            currentBitmap.recycle();
            currentBitmap = null;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
