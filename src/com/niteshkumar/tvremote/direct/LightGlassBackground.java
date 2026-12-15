package com.niteshkumar.tvremote.direct;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Light-glass shell background (v2.1.5): a vertical pale
 * gradient with two non-clickable decorative gradient circles
 * behind the content — top-right blue (~28%), bottom-left
 * violet (~22%). No blur anywhere; frost is opacity.
 * Replaces the old dark shellGradient().
 */
public final class LightGlassBackground extends Drawable {
    private final Paint bgPaint = new Paint();
    private final Paint orbTopRightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orbBottomLeftPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public LightGlassBackground() {
        orbTopRightPaint.setColor(LightGlassTheme.ORB_TOP_RIGHT);
        orbBottomLeftPaint.setColor(LightGlassTheme.ORB_BOTTOM_LEFT);
    }

    @Override
    public void draw(Canvas canvas) {
        android.graphics.Rect bounds = getBounds();
        int w = bounds.width();
        int h = bounds.height();
        if (w <= 0 || h <= 0) {
            return;
        }
        bgPaint.setShader(new LinearGradient(0, 0, 0, h,
                LightGlassTheme.BG_TOP, LightGlassTheme.BG_BOTTOM,
                Shader.TileMode.CLAMP));
        canvas.drawRect(new RectF(bounds), bgPaint);
        // Top-right blue orb: centre just off the right edge,
        // radius ~28% of the width.
        float r1 = w * 0.28f;
        canvas.drawCircle(w - r1 * 0.35f, -r1 * 0.25f, r1, orbTopRightPaint);
        // Bottom-left violet orb: centre just off the left edge,
        // radius ~22% of the width.
        float r2 = w * 0.22f;
        canvas.drawCircle(r2 * 0.25f, h + r2 * 0.30f, r2, orbBottomLeftPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        bgPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        bgPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return android.graphics.PixelFormat.OPAQUE;
    }
}
