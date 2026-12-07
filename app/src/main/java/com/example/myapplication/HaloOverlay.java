package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.RectF;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;

import java.util.List;

/**
 * The look of the Both layer: where a legend and a real story share a place, a faint thread joins
 * them, and every legend sends slow ripples across the ground beneath its pin.
 */
final class HaloOverlay extends Overlay {
    private final List<GeoPoint> legends;
    private final List<GeoPoint> reals;
    private final float density;
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thread = new Paint(Paint.ANTI_ALIAS_FLAG);

    HaloOverlay(Context context, List<GeoPoint> legends, List<GeoPoint> reals) {
        this.legends = legends;
        this.reals = reals;
        density = context.getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2f * density);
        glow.setStyle(Paint.Style.FILL);
        thread.setStyle(Paint.Style.STROKE);
        thread.setStrokeWidth(1.6f * density);
        thread.setPathEffect(new DashPathEffect(new float[]{8 * density, 6 * density}, 0));
        thread.setColor(0xB0F2C46D);
    }

    @Override
    public void draw(Canvas canvas, MapView map, boolean shadow) {
        if (shadow) return;
        float phase = (System.currentTimeMillis() % 3000) / 3000f;
        Point a = new Point();
        Point b = new Point();
        for (GeoPoint legend : legends) {
            map.getProjection().toPixels(legend, a);
            for (GeoPoint real : reals) {
                if (legend.distanceToAsDouble(real) > 150_000) continue;
                map.getProjection().toPixels(real, b);
                Path line = new Path();
                line.moveTo(a.x, a.y);
                line.quadTo((a.x + b.x) / 2f, Math.min(a.y, b.y) - 40 * density, b.x, b.y);
                canvas.drawPath(line, thread);
            }
        }
        for (GeoPoint legend : legends) {
            map.getProjection().toPixels(legend, a);
            glow.setColor(0x338B6CE0);
            canvas.drawOval(new RectF(a.x - 26 * density, a.y - 10 * density, a.x + 26 * density, a.y + 10 * density), glow);
            for (int i = 0; i < 2; i++) {
                float p = (phase + i * 0.5f) % 1f;
                float rx = (10 + 44 * p) * density;
                float ry = rx * 0.38f;
                ring.setColor(((int) (150 * (1 - p)) << 24) | 0xF2C46D);
                canvas.drawOval(new RectF(a.x - rx, a.y - ry, a.x + rx, a.y + ry), ring);
            }
        }
        // Keep the ripples moving only while this layer is on screen.
        map.postInvalidateDelayed(50);
    }
}
