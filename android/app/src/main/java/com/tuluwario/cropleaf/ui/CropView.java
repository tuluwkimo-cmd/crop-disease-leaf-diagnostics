package com.tuluwario.cropleaf.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Shows a photo with a box that can be moved, or resized by its corners, around the leaf. */
public class CropView extends View {
    private Bitmap photo;
    private final RectF image = new RectF();   // where the photo is drawn
    private final RectF box = new RectF();     // selection, in fractions of the photo
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint();
    private final Paint handle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float grab;
    private int corner = -1;
    private boolean moving;
    private float lastX, lastY;

    public CropView(Context c) {
        super(c);
        float d = c.getResources().getDisplayMetrics().density;
        grab = 32 * d;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2 * d);
        line.setColor(0xFFF9A825);
        shade.setColor(0x88000000);
        handle.setColor(0xFFF9A825);
    }

    void setPhoto(Bitmap b, RectF selection) {
        photo = b;
        box.set(selection == null ? new RectF(0, 0, 1, 1) : selection);
        place();
        invalidate();
    }

    RectF selection() {
        return new RectF(box);
    }

    /** The part of the photo inside the box. */
    static Bitmap crop(Bitmap b, RectF f) {
        int x = Math.max(0, Math.round(f.left * b.getWidth()));
        int y = Math.max(0, Math.round(f.top * b.getHeight()));
        int w = Math.max(1, Math.min(b.getWidth() - x, Math.round(f.width() * b.getWidth())));
        int h = Math.max(1, Math.min(b.getHeight() - y, Math.round(f.height() * b.getHeight())));
        return Bitmap.createBitmap(b, x, y, w, h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        place();
    }

    private void place() {
        if (photo == null || getWidth() == 0) return;
        float pad = grab / 3;
        float scale = Math.min((getWidth() - 2 * pad) / photo.getWidth(), (getHeight() - 2 * pad) / photo.getHeight());
        float w = photo.getWidth() * scale, h = photo.getHeight() * scale;
        image.set((getWidth() - w) / 2, (getHeight() - h) / 2, (getWidth() + w) / 2, (getHeight() + h) / 2);
    }

    private RectF onScreen() {
        return new RectF(image.left + box.left * image.width(), image.top + box.top * image.height(),
                image.left + box.right * image.width(), image.top + box.bottom * image.height());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (photo == null) return;
        canvas.drawBitmap(photo, null, image, null);
        RectF r = onScreen();
        canvas.drawRect(image.left, image.top, image.right, r.top, shade);
        canvas.drawRect(image.left, r.bottom, image.right, image.bottom, shade);
        canvas.drawRect(image.left, r.top, r.left, r.bottom, shade);
        canvas.drawRect(r.right, r.top, image.right, r.bottom, shade);
        canvas.drawRect(r, line);
        for (int i = 0; i < 4; i++) {
            canvas.drawCircle((i & 1) == 0 ? r.left : r.right, (i & 2) == 0 ? r.top : r.bottom, grab / 4, handle);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (photo == null) return false;
        float x = e.getX(), y = e.getY();
        RectF r = onScreen();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                corner = -1;
                for (int i = 0; i < 4; i++) {
                    float cx = (i & 1) == 0 ? r.left : r.right;
                    float cy = (i & 2) == 0 ? r.top : r.bottom;
                    if (Math.hypot(x - cx, y - cy) < grab) corner = i;
                }
                moving = corner < 0 && r.contains(x, y);
                if (corner < 0 && !moving) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = (x - lastX) / image.width(), dy = (y - lastY) / image.height();
                float min = 0.15f;
                if (corner >= 0) {
                    if ((corner & 1) == 0) box.left = clamp(box.left + dx, 0, box.right - min);
                    else box.right = clamp(box.right + dx, box.left + min, 1);
                    if ((corner & 2) == 0) box.top = clamp(box.top + dy, 0, box.bottom - min);
                    else box.bottom = clamp(box.bottom + dy, box.top + min, 1);
                } else if (moving) {
                    box.offset(clamp(dx, -box.left, 1 - box.right), clamp(dy, -box.top, 1 - box.bottom));
                }
                invalidate();
                break;
            default:
                break;
        }
        lastX = x;
        lastY = y;
        return true;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
