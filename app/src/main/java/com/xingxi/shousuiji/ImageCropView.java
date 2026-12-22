package com.xingxi.shousuiji;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Fit-to-screen image preview with a drag-selected crop rectangle. */
public class ImageCropView extends View {
    private static final float MIN_CROP_DP = 28f;

    private Bitmap bitmap;
    private final Matrix fitMatrix = new Matrix();
    private final RectF displayRect = new RectF();
    private final RectF cropRect = new RectF();
    private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint dimPaint = new Paint();
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean cropMode;
    private float downX;
    private float downY;

    public ImageCropView(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);
        dimPaint.setColor(0xA6000000);
        borderPaint.setColor(Color.WHITE);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(dp(2));
        gridPaint.setColor(0x66FFFFFF);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(dp(1));
    }

    public void setBitmap(Bitmap bitmap) {
        this.bitmap = bitmap;
        cropMode = false;
        cropRect.setEmpty();
        computeFit();
        invalidate();
    }

    public void setCropMode(boolean enabled) {
        if (cropMode == enabled) return;
        cropMode = enabled;
        if (enabled) {
            computeFit();
            cropRect.set(displayRect);
        } else {
            cropRect.setEmpty();
        }
        invalidate();
    }

    public boolean isCropMode() {
        return cropMode;
    }

    public Rect getCropRectInBitmap() {
        if (!cropMode || bitmap == null || cropRect.isEmpty()) return null;
        Matrix inverse = new Matrix();
        if (!fitMatrix.invert(inverse)) return null;
        RectF r = new RectF(cropRect);
        inverse.mapRect(r);
        int left = Math.max(0, Math.round(r.left));
        int top = Math.max(0, Math.round(r.top));
        int right = Math.min(bitmap.getWidth(), Math.round(r.right));
        int bottom = Math.min(bitmap.getHeight(), Math.round(r.bottom));
        if (right <= left || bottom <= top) return null;
        return new Rect(left, top, right, bottom);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        computeFit();
        if (cropMode) cropRect.set(displayRect);
    }

    private void computeFit() {
        if (bitmap == null || getWidth() <= 0 || getHeight() <= 0) return;
        float scale = Math.min(getWidth() / (float) bitmap.getWidth(),
                getHeight() / (float) bitmap.getHeight());
        fitMatrix.reset();
        fitMatrix.setScale(scale, scale);
        float dx = (getWidth() - bitmap.getWidth() * scale) / 2f;
        float dy = (getHeight() - bitmap.getHeight() * scale) / 2f;
        fitMatrix.postTranslate(dx, dy);
        displayRect.set(dx, dy, dx + bitmap.getWidth() * scale,
                dy + bitmap.getHeight() * scale);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null) return;
        canvas.drawBitmap(bitmap, fitMatrix, imagePaint);
        if (!cropMode || cropRect.isEmpty()) return;
        int width = getWidth();
        int height = getHeight();
        canvas.drawRect(0, 0, width, cropRect.top, dimPaint);
        canvas.drawRect(0, cropRect.bottom, width, height, dimPaint);
        canvas.drawRect(0, cropRect.top, cropRect.left, cropRect.bottom, dimPaint);
        canvas.drawRect(cropRect.right, cropRect.top, width, cropRect.bottom, dimPaint);
        canvas.drawRect(cropRect, borderPaint);
        float thirdW = cropRect.width() / 3f;
        float thirdH = cropRect.height() / 3f;
        canvas.drawLine(cropRect.left + thirdW, cropRect.top,
                cropRect.left + thirdW, cropRect.bottom, gridPaint);
        canvas.drawLine(cropRect.left + thirdW * 2f, cropRect.top,
                cropRect.left + thirdW * 2f, cropRect.bottom, gridPaint);
        canvas.drawLine(cropRect.left, cropRect.top + thirdH,
                cropRect.right, cropRect.top + thirdH, gridPaint);
        canvas.drawLine(cropRect.left, cropRect.top + thirdH * 2f,
                cropRect.right, cropRect.top + thirdH * 2f, gridPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!cropMode || bitmap == null) return false;
        float x = clamp(event.getX(), displayRect.left, displayRect.right);
        float y = clamp(event.getY(), displayRect.top, displayRect.bottom);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                cropRect.set(x, y, x, y);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                cropRect.set(Math.min(downX, x), Math.min(downY, y),
                        Math.max(downX, x), Math.max(downY, y));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (cropRect.width() < dp(MIN_CROP_DP)
                        || cropRect.height() < dp(MIN_CROP_DP)) {
                    cropRect.set(displayRect);
                }
                invalidate();
                return true;
            default:
                return true;
        }
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
