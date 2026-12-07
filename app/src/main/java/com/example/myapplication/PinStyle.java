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
}
