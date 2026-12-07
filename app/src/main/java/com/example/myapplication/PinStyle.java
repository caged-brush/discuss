package com.example.myapplication;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

/** Draws map pins with a small name tag above them, so a place can be read without tapping it. */
final class PinStyle {
    private PinStyle() {}

    /** The pin glyph with an optional name chip above it. The pin's tip is the bottom centre. */
    static Drawable pin(Context context, boolean legend, String label) {
        float density = context.getResources().getDisplayMetrics().density;
        Drawable glyph = ContextCompat.getDrawable(context, legend ? R.drawable.ic_pin_legend : R.drawable.ic_pin_real);
        int pinSize = Math.round(36 * density);
        if (label == null || label.trim().isEmpty()) {
            Bitmap bitmap = Bitmap.createBitmap(pinSize, pinSize, Bitmap.Config.ARGB_8888);
            glyph.setBounds(0, 0, pinSize, pinSize);
            glyph.draw(new Canvas(bitmap));
            return new BitmapDrawable(context.getResources(), bitmap);
        }

        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface face = ResourcesCompat.getFont(context, R.font.tinos);
        text.setTypeface(Typeface.create(face, Typeface.BOLD));
        text.setTextSize(13 * density);
        text.setColor(legend ? 0xFFF6E7C1 : 0xFF12332F);
        String shown = label;
        float maxText = 140 * density;
        while (shown.length() > 3 && text.measureText(shown) > maxText) shown = shown.substring(0, shown.length() - 2);
        if (!shown.equals(label)) shown = shown.trim() + "…";

        float padX = 9 * density;
        float padY = 4 * density;
        float chipW = text.measureText(shown) + 2 * padX;
        Paint.FontMetrics metrics = text.getFontMetrics();
        float chipH = metrics.descent - metrics.ascent + 2 * padY;
        float gap = 2 * density;
        int width = Math.max(pinSize, (int) Math.ceil(chipW) + 2);
        int height = (int) Math.ceil(chipH + gap) + pinSize + 2;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        float left = (width - chipW) / 2f;
        RectF chip = new RectF(left, 1, left + chipW, 1 + chipH);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(legend ? 0xEB221637 : 0xF2FFFFFF);
        canvas.drawRoundRect(chip, 10 * density, 10 * density, fill);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.2f * density);
        stroke.setColor(legend ? 0xFFF2C46D : 0xFF2A9D8F);
        canvas.drawRoundRect(chip, 10 * density, 10 * density, stroke);
        canvas.drawText(shown, left + padX, 1 + padY - metrics.ascent, text);

        int pinLeft = (width - pinSize) / 2;
        int pinTop = (int) Math.ceil(chipH + gap) + 1;
        glyph.setBounds(pinLeft, pinTop, pinLeft + pinSize, pinTop + pinSize);
        glyph.draw(canvas);
        return new BitmapDrawable(context.getResources(), bitmap);
    }

    private static Paint emojiPaint(float sizePx) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(sizePx);
        paint.setTextAlign(Paint.Align.CENTER);
        return paint;
    }

    /** A world-coloured pin with the world's emblem; sealed pins are grey with a lock. */
    static Drawable legend(Context context, World world, String label, boolean sealed) {
        float d = context.getResources().getDisplayMetrics().density;
        float radius = 15 * d;
        float headCenterY = 0;
        Paint text = null;
        float chipH = 0;
        float chipW = 0;
        String shown = label;
        Paint.FontMetrics metrics = null;
        float gap = 2 * d;
        if (label != null && !label.trim().isEmpty()) {
            text = new Paint(Paint.ANTI_ALIAS_FLAG);
            text.setTypeface(Typeface.create(ResourcesCompat.getFont(context, R.font.tinos), Typeface.BOLD));
            text.setTextSize(13 * d);
            text.setColor(0xFFF6E7C1);
            while (shown.length() > 3 && text.measureText(shown) > 140 * d) shown = shown.substring(0, shown.length() - 2);
            if (!shown.equals(label)) shown = shown.trim() + "…";
            metrics = text.getFontMetrics();
            chipW = text.measureText(shown) + 18 * d;
            chipH = metrics.descent - metrics.ascent + 8 * d;
        }
        int pinH = Math.round(radius * 2 + 12 * d);
        int width = Math.max(Math.round(radius * 2 + 4 * d), (int) Math.ceil(chipW) + 2);
        int height = (int) Math.ceil(chipH == 0 ? 0 : chipH + gap) + pinH + 2;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        int accent = sealed ? 0xFF6B6B7A : world.color;

        if (text != null) {
            float left = (width - chipW) / 2f;
            RectF chip = new RectF(left, 1, left + chipW, 1 + chipH);
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setColor(0xEB221637);
            canvas.drawRoundRect(chip, 10 * d, 10 * d, fill);
            Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(1.2f * d);
            stroke.setColor(sealed ? 0xFF8A8A99 : accent);
            canvas.drawRoundRect(chip, 10 * d, 10 * d, stroke);
            canvas.drawText(shown, left + 9 * d, 1 + 4 * d - metrics.ascent, text);
            headCenterY = chipH + gap + 1;
        }
        float cx = width / 2f;
        float cy = headCenterY + radius + 1;
        android.graphics.Path tail = new android.graphics.Path();
        tail.moveTo(cx - radius * 0.55f, cy + radius * 0.8f);
        tail.lineTo(cx, cy + radius + 11 * d);
        tail.lineTo(cx + radius * 0.55f, cy + radius * 0.8f);
        tail.close();
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setColor(accent);
        canvas.drawPath(tail, body);
        canvas.drawCircle(cx, cy, radius, body);
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(1.6f * d);
        ring.setColor(0xFFF2C46D);
        canvas.drawCircle(cx, cy, radius, ring);
        Paint emoji = emojiPaint(17 * d);
        Paint.FontMetrics fm = emoji.getFontMetrics();
        canvas.drawText(sealed ? "🔒" : world.emoji, cx, cy - (fm.ascent + fm.descent) / 2f, emoji);
        return new BitmapDrawable(context.getResources(), bitmap);
    }

    /** A reader-placed emoji: a round sticker ringed in its world's colour, centred on its spot. */
    static Drawable sticker(Context context, World world, String emoji, float scale) {
        return sticker(context, world, emoji, scale, false);
    }

    /** With {@code deletable}, a red X badge marks the icon as removable. */
    static Drawable sticker(Context context, World world, String emoji, float scale, boolean deletable) {
        float d = context.getResources().getDisplayMetrics().density * scale;
        int size = Math.round(40 * d);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(0xE6180F28);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2 * d, fill);
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2.4f * d);
        ring.setColor(world.color);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2 * d, ring);
        Drawable glyph = Glyphs.drawable(context, emoji);
        if (glyph != null) {
            int inset = Math.round(9 * d);
            glyph.setBounds(inset, inset, size - inset, size - inset);
            glyph.setTint(0xFFF3E3B8);
            glyph.draw(canvas);
        } else {
            Paint paint = emojiPaint(22 * d);
            Paint.FontMetrics fm = paint.getFontMetrics();
            canvas.drawText(emoji, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, paint);
        }
        if (deletable) {
            float r = size * 0.22f;
            float cx = size - r, cy = r;
            Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
            badge.setColor(0xFFE53935);
            canvas.drawCircle(cx, cy, r, badge);
            Paint x = new Paint(Paint.ANTI_ALIAS_FLAG);
            x.setColor(0xFFFFFFFF);
            x.setStrokeWidth(2f * d);
            x.setStrokeCap(Paint.Cap.ROUND);
            float k = r * 0.5f;
            canvas.drawLine(cx - k, cy - k, cx + k, cy + k, x);
            canvas.drawLine(cx - k, cy + k, cx + k, cy - k, x);
        }
        return new BitmapDrawable(context.getResources(), bitmap);
    }
}
