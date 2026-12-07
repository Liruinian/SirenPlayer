package com.siren.offline;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextUtils;
import android.widget.TextView;

final class MarqueeLabel extends TextView {
    private static final int HOLD_START = 1600;
    private static final int HOLD_END = 1100;
    private static final int FADE = 360;
    private final Paint opacity = new Paint();
    private final Paint edgeMask = new Paint();
    private boolean marqueeEnabled = true;
    private CharSequence previous;
    private StaticLayout display;
    private int available;
    private int maskFlags = -1;
    private long started;

    MarqueeLabel(Context context) {
        super(context);
        setSingleLine(true);
        setEllipsize(TextUtils.TruncateAt.END);
        edgeMask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    void setMarqueeEnabled(boolean enabled) {
        if (marqueeEnabled == enabled) return;
        marqueeEnabled = enabled;
        started = 0;
        maskFlags = -1;
        invalidate();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        started = 0;
        if (visibility == VISIBLE) invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        int left = getCompoundPaddingLeft();
        int right = getWidth() - getCompoundPaddingRight();
        int width = right - left;
        CharSequence raw = getText();
        if (!marqueeEnabled || width <= 0 || TextUtils.isEmpty(raw) || !isShown() || !ValueAnimator.areAnimatorsEnabled()) {
            super.onDraw(canvas);
            return;
        }
        if (!TextUtils.equals(previous, raw) || width != available) {
            previous = raw.toString();
            available = width;
            CharSequence text = getTransformationMethod() == null ? raw
                    : getTransformationMethod().getTransformation(raw, this);
            int measured = (int) Math.ceil(Layout.getDesiredWidth(text, getPaint())) + 1;
            display = measured > width + 1
                    ? StaticLayout.Builder.obtain(text, 0, text.length(), getPaint(), measured)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(1).build()
                    : null;
            maskFlags = -1;
            started = 0;
        }
        if (display == null) {
            super.onDraw(canvas);
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (started == 0) started = now;
        int distance = display.getWidth() - width;
        long travel = Math.max(800, Math.round(distance * 1000f / (26 * getResources().getDisplayMetrics().density)));
        long t1 = HOLD_START;
        long t2 = t1 + travel;
        long t3 = t2 + HOLD_END;
        long t4 = t3 + FADE;
        long total = t4 + FADE;
        long elapsed = (now - started) % total;

        float offset = 0;
        float alpha = 1;
        if (elapsed < t1) {
            offset = 0;
        } else if (elapsed < t2) {
            offset = -distance * (elapsed - t1) / (float) travel;
        } else if (elapsed < t3) {
            offset = -distance;
        } else if (elapsed < t4) {
            offset = -distance;
            alpha = 1f - (elapsed - t3) / (float) FADE;
        } else {
            offset = 0;
            alpha = (elapsed - t4) / (float) FADE;
        }

        boolean fadeLeft = offset < -1f;
        boolean fadeRight = offset > -distance + 1f;
        int flags = (fadeLeft ? 1 : 0) | (fadeRight ? 2 : 0);
        if (flags != maskFlags) {
            maskFlags = flags;
            float fade = Math.min(width / 4f, 14 * getResources().getDisplayMetrics().density) / width;
            edgeMask.setShader(new LinearGradient(left, 0, right, 0,
                    new int[]{fadeLeft ? 0x00ffffff : 0xffffffff, 0xffffffff, 0xffffffff, fadeRight ? 0x00ffffff : 0xffffffff},
                    new float[]{0f, fade, 1f - fade, 1f}, Shader.TileMode.CLAMP));
        }

        opacity.setAlpha(Math.round(alpha * 255));
        int layer = canvas.saveLayer(left, 0, right, getHeight(), opacity);
        canvas.clipRect(left, 0, right, getHeight());
        int saved = canvas.save();
        canvas.translate(left + offset, Math.max(0, getBaseline() - display.getLineBaseline(0)));
        getPaint().setColor(getCurrentTextColor());
        display.draw(canvas);
        canvas.restoreToCount(saved);
        if (flags != 0) canvas.drawRect(left, 0, right, getHeight(), edgeMask);
        canvas.restoreToCount(layer);

        if (elapsed < t1) postInvalidateDelayed(t1 - elapsed);
        else if (elapsed >= t2 && elapsed < t3) postInvalidateDelayed(t3 - elapsed);
        else postInvalidateOnAnimation();
    }
}
