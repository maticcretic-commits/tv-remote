package com.niteshkumar.tvremote.direct;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Stateful 3D surface (v2.2.0, HD pass v2.1.6). One drawable
 * for every button, chip, card and pill in the app: a deep-blue
 * drop shadow (three offset layers, no blur pass — cheap on a
 * low-end phone), a three-stop face gradient (white -&gt; fill
 * -&gt; darker blue-grey), a 45% gloss over the top quarter, a
 * 1dp white upper rim and a darker lower bevel. The pressed
 * state (state_pressed, delivered by the view itself) drops the
 * elevation to 0dp and darkens the face, so the surface dips
 * under the finger. Selected / important states are set
 * explicitly by the app (setDepthState) and paint the accent
 * container at 4dp / the bright accent at 5dp. v2.1.5 adds a
 * gradient-fill mode: the face is a diagonal multi-stop gradient
 * (blue to violet for the active discs) with the same shadows,
 * sheen, border and pressed behaviour — the gradient is only the
 * fill, not a new depth system. A radius equal to half the
 * view's size turns the rounded rect into a circle, which is
 * how every raised circular button in the app is drawn. v2.1.6
 * adds a per-surface elevation override (the dish is 8dp, OK
 * 10dp, the bottom nav 12dp — the synthesis elevations) and a
 * recessed state (0dp, darker inset surface for the centre
 * panel). The numbers come from DepthStyle; this class only
 * draws them. */
public class DepthDrawable extends Drawable {

    /** Resting surface: 2dp. */
    public static final int STATE_RESTING = 0;
    /** Selected surface (chip / nav button / tile on): 4dp. */
    public static final int STATE_SELECTED = 1;
    /** Important surface (the one primary action): 5dp. */
    public static final int STATE_IMPORTANT = 2;
    /** Recessed surface (v2.1.6): 0dp, no shadow — a darker
     * inset panel (the centre panel behind the D-pad). */
    public static final int STATE_RECESSED = 3;

    private final int fill;
    private final int[] gradientStops;
    private final int radiusPx;
    private final float density;
    private final int strokeArgb;
    private final int elevationOverrideDp;
    private int depthState;
    private boolean pressed;
    private boolean enabled = true;
    private int alpha = 255;
    private ColorFilter colorFilter;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DepthDrawable(int fill, int radiusPx, float density, int depthState) {
        this(fill, radiusPx, density, depthState, 0x388AA0C8);
    }

    public DepthDrawable(int fill, int radiusPx, float density, int depthState,
                         int strokeArgb) {
        this(fill, radiusPx, density, depthState, strokeArgb, -1);
    }

    /** Elevation-override surface (v2.1.6): the resting
     * elevation is {@code elevationDp} instead of the
     * state-mapped value — the dish (8dp), OK (10dp) and
     * bottom nav (12dp) lift higher than ordinary buttons. */
    public DepthDrawable(int fill, int radiusPx, float density, int depthState,
                         int strokeArgb, int elevationOverrideDp) {
        this.fill = fill;
        this.gradientStops = null;
        this.radiusPx = radiusPx;
        this.density = density > 0 ? density : 1f;
        this.depthState = depthState;
        this.strokeArgb = strokeArgb;
        this.elevationOverrideDp = elevationOverrideDp;
    }

    /** Gradient-fill surface (v2.1.5): the face is a diagonal
     * multi-stop gradient instead of the single-fill vertical
     * gradient. Same shadow layers, top sheen, border and
     * pressed behaviour as the single-fill surface — the
     * gradient is only the fill, not a new depth system. The
     * stops array is copied; null or empty stops are rejected. */
    public DepthDrawable(int[] gradientStops, int radiusPx, float density,
                         int depthState) {
        this(gradientStops, radiusPx, density, depthState, 0x388AA0C8);
    }

    public DepthDrawable(int[] gradientStops, int radiusPx, float density,
                         int depthState, int strokeArgb) {
        this(gradientStops, radiusPx, density, depthState, strokeArgb, -1);
    }

    /** Gradient-fill surface with an elevation override
     * (v2.1.6): same gradient face, custom resting elevation. */
    public DepthDrawable(int[] gradientStops, int radiusPx, float density,
                         int depthState, int strokeArgb, int elevationOverrideDp) {
        if (gradientStops == null || gradientStops.length == 0) {
            throw new IllegalArgumentException("gradientStops must not be empty");
        }
        this.fill = gradientStops[0];
        this.gradientStops = gradientStops.clone();
        this.radiusPx = radiusPx;
        this.density = density > 0 ? density : 1f;
        this.depthState = depthState;
        this.strokeArgb = strokeArgb;
        this.elevationOverrideDp = elevationOverrideDp;
    }

    /** Resting surface in {@code fill} (glass, tinted glass, or a
     * solid container colour). */
    public static DepthDrawable resting(int fill, int radiusPx, float density) {
        return new DepthDrawable(fill, radiusPx, density, STATE_RESTING);
    }

    /** Selected surface in {@code fill} (the green container). */
    public static DepthDrawable selected(int fill, int radiusPx, float density) {
        return new DepthDrawable(fill, radiusPx, density, STATE_SELECTED);
    }

    /** Important surface in {@code fill} (the bright primary green). */
    public static DepthDrawable important(int fill, int radiusPx, float density) {
        return new DepthDrawable(fill, radiusPx, density, STATE_IMPORTANT);
    }

    /** Gradient surface (v2.1.5): the active blue-to-violet disc.
     * Same depth state scale; the stops come from
     * LightGlassTheme.gradientStops(). */
    public static DepthDrawable gradient(int[] stops, int radiusPx, float density,
                                         int depthState) {
        return new DepthDrawable(stops, radiusPx, density, depthState);
    }

    /** Resting surface at a custom elevation (v2.1.6): the
     * dish (8dp), the bottom nav (12dp) and the top pill
     * (4dp) lift higher than ordinary buttons. */
    public static DepthDrawable restingElevated(int fill, int radiusPx,
                                                float density, int elevationDp) {
        return new DepthDrawable(fill, radiusPx, density, STATE_RESTING,
                0x388AA0C8, elevationDp);
    }

    /** Gradient surface at a custom elevation (v2.1.6): the OK
     * disc (10dp) and pressed sound/number discs (5dp). */
    public static DepthDrawable gradientElevated(int[] stops, int radiusPx,
                                                 float density, int depthState,
                                                 int elevationDp) {
        return new DepthDrawable(stops, radiusPx, density, depthState,
                0x388AA0C8, elevationDp);
    }

    /** Recessed surface (v2.1.6): 0dp, no shadow — a darker
     * inset panel (the centre panel behind the D-pad). */
    public static DepthDrawable recessed(int fill, int radiusPx, float density) {
        return new DepthDrawable(fill, radiusPx, density, STATE_RECESSED);
    }

    /** The gradient stops of a gradient-fill surface, or null
     * for a single-fill surface. The returned array is a copy. */
    public int[] getGradientStops() {
        return gradientStops == null ? null : gradientStops.clone();
    }

    /** Switches the depth state (resting / selected / important)
     * and repaints. Pressed is handled by the state mechanism,
     * not by this call. */
    public void setDepthState(int state) {
        if (this.depthState != state) {
            this.depthState = state;
            invalidateSelf();
        }
    }

    public int getDepthState() {
        return depthState;
    }

    private int elevationDp() {
        if (pressed || !enabled) {
            return DepthStyle.PRESSED_DP;
        }
        if (depthState == STATE_RECESSED) {
            return DepthStyle.PRESSED_DP;
        }
        if (elevationOverrideDp >= 0) {
            return elevationOverrideDp;
        }
        if (depthState == STATE_SELECTED) {
            return DepthStyle.SELECTED_DP;
        }
        if (depthState == STATE_IMPORTANT) {
            return DepthStyle.IMPORTANT_DP;
        }
        return DepthStyle.RESTING_DP;
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(int[] stateSet) {
        boolean newPressed = false;
        boolean newEnabled = true;
        for (int state : stateSet) {
            if (state == android.R.attr.state_pressed) {
                newPressed = true;
            } else if (state == -android.R.attr.state_enabled) {
                newEnabled = false;
            }
        }
        boolean changed = (newPressed != pressed) || (newEnabled != enabled);
        pressed = newPressed;
        enabled = newEnabled;
        if (changed) {
            invalidateSelf();
        }
        return changed;
    }

    @Override
    public void draw(Canvas canvas) {
        RectF bounds = new RectF(getBounds());
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            return;
        }
        int elevation = elevationDp();
        paint.setAlpha(alpha);
        paint.setColorFilter(colorFilter);

        // Shadow (v2.1.6 HD): three deep-blue layers, offset
        // down-right from a fixed top-left light — contact
        // (y=2dp, alpha 51), ambient (y=6dp, alpha 41), soft
        // (y=10dp). Each layer is the same rounded rect
        // shifted down-right, so the visible shadow is a soft
        // crescent under the face. The v2.1.5 black shadows
        // (max alpha 28) were too faint to read on the phone.
        int[] alphas = DepthStyle.shadowAlphasHd(elevation);
        int sr = (DepthStyle.HD_SHADOW_RGB >> 16) & 0xFF;
        int sg = (DepthStyle.HD_SHADOW_RGB >> 8) & 0xFF;
        int sb = DepthStyle.HD_SHADOW_RGB & 0xFF;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        for (int i = 0; i < alphas.length; i++) {
            if (alphas[i] <= 0) {
                continue;
            }
            float dx = DepthStyle.shadowDxDpHd(elevation, i) * density;
            float dy = DepthStyle.shadowOffsetDpHd(elevation, i) * density;
            paint.setColor(Color.argb(alphas[i], sr, sg, sb));
            canvas.drawRoundRect(new RectF(bounds.left + dx, bounds.top + dy,
                    bounds.right + dx, bounds.bottom + dy), radiusPx, radiusPx, paint);
        }

        // Face: three-stop vertical gradient — white-ish top,
        // the fill in the middle, darker blue-grey at the
        // bottom (stops 0 / .45 / 1) — or, for a gradient-fill
        // surface, the diagonal multi-stop gradient (blue to
        // violet for the active discs). Pressed darkens the
        // face either way; the gloss below still applies.
        int face = pressed ? DepthStyle.pressedFill(fill)
                : !enabled ? DepthStyle.disabledFill(fill) : fill;
        if (gradientStops != null) {
            int[] stops = pressed ? DepthStyle.pressedStops(gradientStops)
                    : !enabled ? DepthStyle.disabledStops(gradientStops) : gradientStops;
            paint.setShader(new LinearGradient(bounds.left, bounds.top,
                    bounds.right, bounds.bottom, stops, null,
                    Shader.TileMode.CLAMP));
        } else {
            int[] stops = pressed ? DepthStyle.pressedStops(DepthStyle.faceStops(face))
                    : !enabled ? DepthStyle.disabledStops(DepthStyle.faceStops(face))
                    : DepthStyle.faceStops(face);
            paint.setShader(new LinearGradient(0, bounds.top, 0, bounds.bottom,
                    stops, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.drawRoundRect(bounds, radiusPx, radiusPx, paint);
        paint.setShader(null);

        // Top gloss: a 45%-white wash over the top quarter of
        // the face, fading to transparent — the bevel
        // highlight. (v2.1.5 used 14% over the top 45%; the
        // stronger, shorter gloss is what makes the curve read.)
        paint.setShader(new LinearGradient(0, bounds.top, 0,
                bounds.top + bounds.height() * DepthStyle.GLOSS_FRACTION,
                Color.argb(DepthStyle.GLOSS_ALPHA, 255, 255, 255),
                Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(bounds, radiusPx, radiusPx, paint);
        paint.setShader(null);

        // Upper rim: a 1dp white highlight along the top edge
        // (the light catching the curve); lower rim: a 1dp
        // blue-grey line along the bottom edge; bottom bevel:
        // a 2dp darker arc along the bottom-right, so the edge
        // reads as a bevel, not a flat outline. Angles are
        // measured from 3 o'clock clockwise: top is 200-340
        // degrees (through 270), bottom is 20-160 (through 90).
        RectF oval = new RectF(bounds.left, bounds.top, bounds.right, bounds.bottom);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density));
        paint.setColor(Color.argb(DepthStyle.RIM_ALPHA, 255, 255, 255));
        canvas.drawArc(oval, 200, 140, false, paint);
        paint.setColor(DepthStyle.RIM_LOWER_ARGB);
        canvas.drawArc(oval, 20, 140, false, paint);
        paint.setStrokeWidth(Math.max(1f, 2f * density));
        int bevel = DepthStyle.darken(face, 0.18f);
        paint.setColor(Color.argb(128, (bevel >> 16) & 0xFF,
                (bevel >> 8) & 0xFF, bevel & 0xFF));
        canvas.drawArc(oval, 20, 140, false, paint);

        // 1dp light border, so the surface edge reads on the
        // pale gradient behind it.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density));
        paint.setColor(strokeArgb);
        canvas.drawRoundRect(bounds, radiusPx, radiusPx, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = alpha;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        this.colorFilter = colorFilter;
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
