package com.siren.offline;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

final class PlaybackMotion extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean playing;
    private long started;

    public PlaybackMotion(Context context) {
        this(context, android.graphics.Color.WHITE);
    }

    PlaybackMotion(Context context, int color) {
        super(context);
        paint.setColor(color);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setPlaying(boolean value) {
        if (playing == value) return;
        playing = value;
        started = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        boolean animate = playing && isShown() && getWindowVisibility() == VISIBLE
                && ValueAnimator.areAnimatorsEnabled();
        float phase = (SystemClock.uptimeMillis() - started) / 175f;
        float bar = getWidth() / 10f;
        float middle = getHeight() / 2f;
        for (int i = 0; i < 5; i++) {
            float value = animate ? 0.25f + 0.65f * (float) Math.abs(Math.sin(phase + i * 0.78))
                    : 0.18f + (2 - Math.abs(i - 2)) * 0.08f;
            float x = (i * 2 + 0.5f) * bar;
            canvas.drawRoundRect(x, middle * (1f - value), x + bar, middle * (1f + value),
                    bar / 2f, bar / 2f, paint);
        }
        if (animate) postInvalidateOnAnimation();
    }
}
