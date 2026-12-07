package com.example.myapplication;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Cover pictures for stories. The database holds text, so a picture is shrunk to a small JPEG and
 * stored as a base64 string in its own node, beside the story but not inside it, so listing
 * stories never downloads pictures.
 */
final class Covers {
    static final int MAX_EDGE = 900;
    static final int QUALITY = 72;
    /** Matches the database rule on the images node. */
    static final int MAX_CHARS = 250_000;

    private Covers() {}

    /** Reads, shrinks and encodes a picture; returns null when it cannot be read or stays too large. */
    static String encode(Context context, Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(bounds.outWidth, bounds.outHeight) / MAX_EDGE));
            Bitmap bitmap;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                bitmap = BitmapFactory.decodeStream(in, null, options);
            }
            if (bitmap == null) return null;
            float scale = Math.min(1f, (float) MAX_EDGE / Math.max(bitmap.getWidth(), bitmap.getHeight()));
            if (scale < 1f) {
                bitmap = Bitmap.createScaledBitmap(bitmap, Math.round(bitmap.getWidth() * scale),
                        Math.round(bitmap.getHeight() * scale), true);
            }
            for (int quality = QUALITY; quality >= 40; quality -= 12) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out);
                String text = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
                if (text.length() <= MAX_CHARS) return text;
            }
            return null;
        } catch (IOException | SecurityException | OutOfMemoryError e) {
            return null;
        }
    }

    static Bitmap decode(String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
