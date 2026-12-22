package com.xingxi.shousuiji;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** Full-screen image viewer with pinch zoom, double-tap zoom and pan. */
public class ZoomImageView extends View {
    public interface TapListener {
        void onSingleTap();
    }

    private static final float MAX_ZOOM = 4f;

    private Bitmap bitmap;
    private final Matrix matrix = new Matrix();
    private final Matrix baseMatrix = new Matrix();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;
    private float baseScale = 1f;
    private float lastX;
    private float lastY;
    private TapListener tapListener;

    public ZoomImageView(Context context) {
        super(context);
        setBackgroundColor(0xFF000000);
        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        if (bitmap == null) return false;
                        float current = relativeScale();
                        float target = clamp(current * detector.getScaleFactor(), 1f, MAX_ZOOM);
                        float factor = target / current;
                        matrix.postScale(factor, factor,
                                detector.getFocusX(), detector.getFocusY());
                        constrain();
                        invalidate();
                        return true;
                    }
                });
        gestureDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onSingleTapConfirmed(MotionEvent e) {
                        if (tapListener != null) tapListener.onSingleTap();
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        if (bitmap == null) return false;
                        if (relativeScale() > 1.1f) {
                            fit();
                        } else {
                            zoomAround(2.4f, e.getX(), e.getY());
                        }
                        return true;
                    }
                });
    }

    public void setBitmap(Bitmap bitmap) {
        this.bitmap = bitmap;
        fit();
    }

    public void setTapListener(TapListener listener) {
        this.tapListener = listener;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fit();
    }

    private void fit() {
        if (bitmap == null || getWidth() <= 0 || getHeight() <= 0) return;
        baseScale = Math.min(getWidth() / (float) bitmap.getWidth(),
                getHeight() / (float) bitmap.getHeight());
        if (baseScale <= 0f) return;
        baseMatrix.reset();
        baseMatrix.setScale(baseScale, baseScale);
        baseMatrix.postTranslate(
                (getWidth() - bitmap.getWidth() * baseScale) / 2f,
                (getHeight() - bitmap.getHeight() * baseScale) / 2f);
        matrix.set(baseMatrix);
        invalidate();
    }

    private float relativeScale() {
        if (baseScale <= 0f) return 1f;
        float[] v = new float[9];
        matrix.getValues(v);
        return v[Matrix.MSCALE_X] / baseScale;
    }

    private void zoomAround(float target, float focusX, float focusY) {
        float current = relativeScale();
        if (current <= 0f) return;
        float factor = target / current;
        matrix.postScale(factor, factor, focusX, focusY);
        constrain();
        invalidate();
    }

    private void constrain() {
        if (bitmap == null) return;
        RectF r = new RectF(0, 0, bitmap.getWidth(), bitmap.getHeight());
        matrix.mapRect(r);
        float dx = 0f;
        float dy = 0f;
        if (r.width() <= getWidth()) {
            dx = (getWidth() - r.width()) / 2f - r.left;
        } else if (r.left > 0f) {
            dx = -r.left;
        } else if (r.right < getWidth()) {
            dx = getWidth() - r.right;
        }
        if (r.height() <= getHeight()) {
            dy = (getHeight() - r.height()) / 2f - r.top;
        } else if (r.top > 0f) {
            dy = -r.top;
        } else if (r.bottom < getHeight()) {
            dy = getHeight() - r.bottom;
        }
        if (dx != 0f || dy != 0f) matrix.postTranslate(dx, dy);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap != null) canvas.drawBitmap(bitmap, matrix, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        boolean handled = scaleDetector.onTouchEvent(event);
        handled = gestureDetector.onTouchEvent(event) || handled;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            lastX = event.getX();
            lastY = event.getY();
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (!scaleDetector.isInProgress() && event.getPointerCount() == 1) {
                float x = event.getX();
                float y = event.getY();
                matrix.postTranslate(x - lastX, y - lastY);
                constrain();
                invalidate();
                lastX = x;
                lastY = y;
            }
        }
        return true;
    }
}
