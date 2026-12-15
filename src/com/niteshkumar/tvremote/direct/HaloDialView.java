package com.niteshkumar.tvremote.direct;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Halo-Dial logo (v2.2.0). The approved mark, drawn originally
 * in code — no copied artwork: a ring with four directional
 * notches, a raised central OK disc, and a small green light at
 * the centre. The proportions come from HaloDial (pure Java,
 * desktop-tested); this view only draws them. Square by
 * construction: onMeasure takes the smaller of width/height. */
public class HaloDialView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public HaloDialView(Context context) {
        super(context);
    }

    public HaloDialView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = Math.min(MeasureSpec.getSize(widthMeasureSpec),
                MeasureSpec.getSize(heightMeasureSpec));
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float half = Math.min(w, h) / 2f;
        if (half <= 0) {
            return;
        }
        float ringR = half * HaloDial.RING_RADIUS;
        float stroke = half * HaloDial.RING_STROKE;
        float okR = half * HaloDial.OK_RADIUS;
        float dotR = half * HaloDial.DOT_RADIUS;

        // Outer ring: metallic, light silver at the top fading to
        // dark steel at the bottom.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setShader(new LinearGradient(cx, cy - ringR, cx, cy + ringR,
                Color.argb(255, 226, 232, 240),
                Color.argb(255, 100, 116, 139), Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, ringR, paint);
        paint.setShader(null);

        // Four directional notches on the ring: small rounded
        // bars at up / right / down / left, pointing in.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(255, 203, 213, 225));
        float notchW = half * HaloDial.NOTCH_WIDTH;
        float notchL = half * HaloDial.NOTCH_LENGTH;
        for (float angle : HaloDial.notchAngles()) {
            double rad = Math.toRadians(angle);
            float nx = (float) (cx + Math.cos(rad) * (ringR - notchL / 2f));
            float ny = (float) (cy + Math.sin(rad) * (ringR - notchL / 2f));
            canvas.save();
            canvas.rotate(angle + 90f, nx, ny);
            canvas.drawRoundRect(new RectF(nx - notchW / 2f, ny - notchL / 2f,
                    nx + notchW / 2f, ny + notchL / 2f),
                    notchW / 2f, notchW / 2f, paint);
            canvas.restore();
        }

        // Raised central OK disc: radial gradient, lighter at the
        // top-left, so it reads as a button standing proud of the
        // ring. A thin dark rim separates it from the ring.
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx - okR * 0.35f, cy - okR * 0.35f,
                okR * 1.4f,
                Color.argb(255, 71, 85, 105),
                Color.argb(255, 30, 41, 59), Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, okR, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, half * 0.02f));
        paint.setColor(Color.argb(255, 15, 23, 42));
        canvas.drawCircle(cx, cy, okR, paint);

        // Green centre light: a small glowing dot at the centre of
        // the OK disc — the "on" light of the remote.
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy, dotR * 1.6f,
                Color.argb(255, 141, 217, 138),
                Color.argb(255, 0, 82, 33), Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, dotR, paint);
        paint.setShader(null);
        // Specular dot on the light, so it reads as lit, not flat.
        paint.setColor(Color.argb(180, 255, 255, 255));
        canvas.drawCircle(cx - dotR * 0.3f, cy - dotR * 0.3f, dotR * 0.28f, paint);
    }
}
