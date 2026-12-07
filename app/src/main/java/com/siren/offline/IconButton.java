package com.siren.offline;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.widget.ImageButton;

final class IconButton extends ImageButton {
    enum Icon {
        BACK(R.drawable.ic_back),
        PLAY(R.drawable.ic_play),
        PAUSE(R.drawable.ic_pause),
        PREVIOUS(R.drawable.ic_previous),
        NEXT(R.drawable.ic_next),
        HEART(R.drawable.ic_heart),
        HEART_ON(R.drawable.ic_heart_on),
        DOWNLOAD(R.drawable.ic_download),
        DONE(R.drawable.ic_done),
        SELECT(R.drawable.ic_select),
        SELECTED(R.drawable.ic_selected),
        SETTINGS(R.drawable.ic_settings),
        REFRESH(R.drawable.ic_refresh),
        QUEUE(R.drawable.ic_queue),
        LYRICS(R.drawable.ic_lyrics),
        SHARE(R.drawable.ic_share),
        SHUFFLE(R.drawable.ic_shuffle),
        ORDER(R.drawable.ic_order),
        REPEAT(R.drawable.ic_repeat),
        REPEAT_ONE(R.drawable.ic_repeat_one),
        MORE(R.drawable.ic_more),
        SEARCH(R.drawable.ic_search),
        CLOSE(R.drawable.ic_close);

        final int drawable;
        Icon(int drawable) { this.drawable = drawable; }
    }

    private Icon icon;
    private int color;
    private boolean passive;

    IconButton(Context context) {
        super(context);
        setScaleType(ScaleType.CENTER);
    }

    void setPassive() {
        passive = true;
        setClickable(false);
        setLongClickable(false);
        setFocusable(false);
        setTooltipText(null);
    }

    void tint(int tint) {
        if (color == tint) return;
        color = tint;
        setImageTintList(ColorStateList.valueOf(tint));
    }

    void show(Icon next, CharSequence description, int tint) {
        if (!passive && !TextUtils.equals(getContentDescription(), description)) {
            setContentDescription(description);
            setTooltipText(description);
        }
        if (icon != next) {
            icon = next;
            setImageResource(next.drawable);
        }
        if (color != tint) {
            color = tint;
            setImageTintList(ColorStateList.valueOf(tint));
        }
    }
}
