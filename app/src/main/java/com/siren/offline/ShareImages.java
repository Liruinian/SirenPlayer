package com.siren.offline;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

final class ShareImages {
    private static final int WIDTH = 1080;
    private static final int INSET = 72;
    private static final int ACCENT = 0xfff0bc84;
    private static final int TEXT = 0xfff4eee8;
    private static final int MUTED = 0xffb2adb5;
    private static final long EXPIRY = 24 * 60 * 60 * 1000L;

    private ShareImages() {}

    static File render(Context context, Catalog.Track track, Bitmap artwork, boolean showTitle,
                       String qrLink, String excerpt) throws Exception {
        boolean poster = excerpt == null;
        int column = WIDTH - 2 * INSET;
        StaticLayout title = layout(showTitle ? track.name() : "", 61, TEXT, true, column, 3);
        StaticLayout artist = layout(showTitle ? track.artist() : "", 32, MUTED, false, column, 2);
        StaticLayout words = excerpt == null ? null : layout(excerpt, 46, TEXT, false, column, 24);
        int contentHeight = INSET * 2 + 100;
        if (artwork != null) contentHeight += column + 44;
        if (showTitle) contentHeight += title.getHeight() + artist.getHeight() + 20;
        if (words != null) contentHeight += words.getHeight() + 44;
        if (qrLink != null) contentHeight += 250;

        Bitmap bitmap = Bitmap.createBitmap(WIDTH, contentHeight, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            paint.setShader(new LinearGradient(0, 0, WIDTH, contentHeight,
                    0xff202536, 0xff12131b, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, WIDTH, contentHeight, paint);
            paint.setShader(null);
            paint.setColor(ACCENT);
            canvas.drawRoundRect(INSET, INSET, INSET + 48, INSET + 7, 3f, 3f, paint);
            draw(canvas, layout(poster ? context.getString(R.string.monster_siren_records_track) : context.getString(R.string.monster_siren_records_lyrics), 32, ACCENT, true, column, 1),
                    INSET, INSET + 24);
            int y = INSET + 100;
            if (artwork != null) {
                RectF area = new RectF(INSET, y, INSET + column, y + column);
                Path clip = new Path();
                clip.addRoundRect(area, 32, 32, Path.Direction.CW);
                canvas.save();
                canvas.clipPath(clip);
                int edge = Math.min(artwork.getWidth(), artwork.getHeight());
                int left = (artwork.getWidth() - edge) / 2;
                int top = (artwork.getHeight() - edge) / 2;
                canvas.drawBitmap(artwork, new android.graphics.Rect(left, top, left + edge, top + edge), area, paint);
                canvas.restore();
                y += column + 44;
            }
            if (words != null) {
                draw(canvas, words, INSET, y);
                y += words.getHeight() + 44;
            }
            if (showTitle) {
                draw(canvas, title, INSET, y);
                y += title.getHeight() + 8;
                draw(canvas, artist, INSET, y);
                y += artist.getHeight() + 12;
            }
            if (qrLink != null) {
                int qrSize = 216;
                var code = new QRCodeWriter().encode(qrLink, BarcodeFormat.QR_CODE, qrSize, qrSize);
                y += 28;
                paint.setColor(Color.WHITE);
                canvas.drawRect(INSET, y, INSET + code.getWidth(), y + code.getHeight(), paint);
                paint.setColor(Color.BLACK);
                paint.setAntiAlias(false);
                for (int row = 0; row < code.getHeight(); row++) {
                    for (int col = 0; col < code.getWidth(); col++) {
                        if (code.get(col, row)) canvas.drawRect(INSET + col, y + row,
                                INSET + col + 1, y + row + 1, paint);
                    }
                }
                draw(canvas, layout(context.getString(R.string.scan_to_open_the_official_track), 31, MUTED, false, column - qrSize - 32, 2),
                        INSET + qrSize + 32, y + 83);
            }
            return save(context, bitmap);
        } finally {
            bitmap.recycle();
        }
    }

    private static StaticLayout layout(String text, int size, int color, boolean bold, int width, int max) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(size);
        paint.setColor(color);
        paint.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(max)
                .setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(5, 1.08f).build();
    }

    private static void draw(Canvas canvas, StaticLayout text, int x, int y) {
        canvas.save();
        canvas.translate(x, y);
        text.draw(canvas);
        canvas.restore();
    }

    private static synchronized File save(Context context, Bitmap bitmap) throws IOException {
        File directory = directory(context);
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException(context.getString(R.string.could_not_create_the_share_folder));
        File[] expired = directory.listFiles((dir, name) -> name.endsWith(".png"));
        long cutoff = System.currentTimeMillis() - EXPIRY;
        if (expired != null) for (File file : expired) if (file.lastModified() < cutoff) file.delete();
        File output = File.createTempFile("siren-", ".png", directory);
        boolean saved = false;
        try (FileOutputStream stream = new FileOutputStream(output)) {
            saved = bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            if (!saved) throw new IOException(context.getString(R.string.could_not_save_the_share_image));
            return output;
        } finally {
            if (!saved) output.delete();
        }
    }

    static synchronized long usage(Context context, boolean clear) {
        File[] images = directory(context).listFiles((dir, name) -> name.endsWith(".png"));
        long remaining = 0;
        if (images != null) {
            for (File file : images) if (!clear || !file.delete()) remaining += file.length();
        }
        return remaining;
    }

    private static File directory(Context context) { return new File(context.getCacheDir(), "share"); }
}

