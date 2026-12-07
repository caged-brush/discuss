package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.PointF;
import android.view.MotionEvent;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;

import java.util.List;

/**
 * Treasure-map routes between Pirate Age icons: an inked dashed trail ending in a red X. Straight by
 * default; in edit mode the owner drags the handle at the middle of a route to bend it.
 */
final class RouteOverlay extends Overlay {
    static final class Route {
        String id;
        GeoPoint from;
        GeoPoint to;
        /** Quadratic control point, or null for a straight line. */
        GeoPoint control;
        boolean own;
    }

    interface Listener {
        void bent(Route route, GeoPoint control);

        void tapped(Route route);
    }

    private final List<Route> routes;
    private final Listener listener;
    private final float density;
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cross = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean editing;
    private Route dragging;
    private PointF dragControl;
    private float downX;
    private float downY;
    private boolean moved;

    RouteOverlay(Context context, List<Route> routes, Listener listener) {
        this.routes = routes;
        this.listener = listener;
        density = context.getResources().getDisplayMetrics().density;
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setColor(0xF0402512);
        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeCap(Paint.Cap.ROUND);
        halo.setStrokeWidth(7f * density);
        halo.setColor(0xB3F3E3B8);
        cross.setStyle(Paint.Style.STROKE);
        cross.setStrokeWidth(3.8f * density);
        cross.setStrokeCap(Paint.Cap.ROUND);
        cross.setColor(0xFFA3261A);
        handleFill.setStyle(Paint.Style.FILL);
        handleFill.setColor(0xFFF2C46D);
        handleRing.setStyle(Paint.Style.STROKE);
        handleRing.setStrokeWidth(2f * density);
        handleRing.setColor(0xFF5A3A1E);
    }

    private PointF controlOf(MapView map, Route route, PointF a, PointF b) {
        if (route == dragging && dragControl != null) return dragControl;
        if (route.control == null) return new PointF((a.x + b.x) / 2f, (a.y + b.y) / 2f);
        Point c = map.getProjection().toPixels(route.control, null);
        return new PointF(c.x, c.y);
    }

    private PointF pixel(MapView map, GeoPoint point) {
        Point p = map.getProjection().toPixels(point, null);
        return new PointF(p.x, p.y);
    }

    /** The point halfway along the curve, where the drag handle sits. */
    private static PointF middle(PointF a, PointF c, PointF b) {
        return new PointF(0.25f * a.x + 0.5f * c.x + 0.25f * b.x, 0.25f * a.y + 0.5f * c.y + 0.25f * b.y);
    }

    @Override
    public void draw(Canvas canvas, MapView map, boolean shadow) {
        if (shadow) return;
        for (Route route : routes) {
            PointF a = pixel(map, route.from);
            PointF b = pixel(map, route.to);
            PointF c = controlOf(map, route, a, b);
            long seed = route.id == null ? 1L : route.id.hashCode();
            inkTrail(canvas, a, c, b, seed);
            if (editing && route.own) {
                PointF m = middle(a, c, b);
                canvas.drawCircle(m.x, m.y, 11f * density, handleFill);
                canvas.drawCircle(m.x, m.y, 11f * density, handleRing);
            }
        }
    }

    /**
     * A hand-inked trail: the curve is cut into short dashes of uneven length and spacing, and each
     * dash is a tiny bowed stroke with a wobbly end, in the spirit of Rough.js's sketchy lines. The
     * jitter is seeded per route so the trail does not shimmer between frames.
     */
    private void inkTrail(Canvas canvas, PointF a, PointF c, PointF b, long seed) {
        final int steps = 96;
        float[] xs = new float[steps + 1];
        float[] ys = new float[steps + 1];
        float[] length = new float[steps + 1];
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float u = 1f - t;
            xs[i] = u * u * a.x + 2 * u * t * c.x + t * t * b.x;
            ys[i] = u * u * a.y + 2 * u * t * c.y + t * t * b.y;
            if (i > 0) length[i] = length[i - 1] + (float) Math.hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]);
        }
        float total = length[steps];
        float start = 24f * density;
        float stop = total - 20f * density;
        if (stop - start < 6f * density) return;
        java.util.Random random = new java.util.Random(seed);
        float position = start;
        while (position < stop) {
            float end = Math.min(stop, position + (8f + random.nextFloat() * 7f) * density);
            if (end - position > 3f * density) {
                PointF from = along(xs, ys, length, position);
                PointF to = along(xs, ys, length, end);
                PointF mid = along(xs, ys, length, (position + end) / 2f);
                float wobble = density * 0.9f;
                Path dash = new Path();
                dash.moveTo(from.x + jitter(random, wobble), from.y + jitter(random, wobble));
                dash.quadTo(mid.x + jitter(random, wobble * 1.4f), mid.y + jitter(random, wobble * 1.4f),
                        to.x + jitter(random, wobble), to.y + jitter(random, wobble));
                ink.setStrokeWidth((2.1f + random.nextFloat() * 1.1f) * density);
                canvas.drawPath(dash, ink);
            }
            position = end + (6f + random.nextFloat() * 5f) * density;
        }
    }

    /** An X drawn like a pen would: each arm is stroked twice, slightly off, so it looks inked by hand. */
    private void inkCross(Canvas canvas, PointF at, long seed) {
        java.util.Random random = new java.util.Random(seed * 31 + 7);
        float reach = 9f * density;
        float wobble = 1.4f * density;
        for (int arm = 0; arm < 2; arm++) {
            float sign = arm == 0 ? 1f : -1f;
            for (int pass = 0; pass < 2; pass++) {
                Path stroke = new Path();
                float x0 = at.x - reach + jitter(random, wobble);
                float y0 = at.y - sign * reach + jitter(random, wobble);
                float x1 = at.x + reach + jitter(random, wobble);
                float y1 = at.y + sign * reach + jitter(random, wobble);
                stroke.moveTo(x0, y0);
                stroke.quadTo(at.x + jitter(random, wobble * 1.5f), at.y + jitter(random, wobble * 1.5f), x1, y1);
                if (pass == 0) {
                    halo.setStrokeWidth(cross.getStrokeWidth() + 3f * density);
                    canvas.drawPath(stroke, halo);
                }
                canvas.drawPath(stroke, cross);
            }
        }
    }

    private static float jitter(java.util.Random random, float amount) {
        return (random.nextFloat() * 2f - 1f) * amount;
    }

    private static PointF along(float[] xs, float[] ys, float[] length, float distance) {
        int i = 1;
        while (i < length.length - 1 && length[i] < distance) i++;
        float span = length[i] - length[i - 1];
        float f = span <= 0 ? 0 : (distance - length[i - 1]) / span;
        return new PointF(xs[i - 1] + (xs[i] - xs[i - 1]) * f, ys[i - 1] + (ys[i] - ys[i - 1]) * f);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event, MapView map) {
        if (!editing) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                for (Route route : routes) {
                    if (!route.own) continue;
                    PointF a = pixel(map, route.from);
                    PointF b = pixel(map, route.to);
                    PointF m = middle(a, controlOf(map, route, a, b), b);
                    if (Math.hypot(event.getX() - m.x, event.getY() - m.y) <= 28f * density) {
                        dragging = route;
                        downX = event.getX();
                        downY = event.getY();
                        moved = false;
                        return true;
                    }
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (dragging == null) return false;
                if (Math.hypot(event.getX() - downX, event.getY() - downY) > 8f * density) moved = true;
                if (moved) {
                    PointF a = pixel(map, dragging.from);
                    PointF b = pixel(map, dragging.to);
                    // The finger holds the middle of the curve; solve for the control point behind it.
                    dragControl = new PointF(2f * event.getX() - (a.x + b.x) / 2f, 2f * event.getY() - (a.y + b.y) / 2f);
                    map.invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging == null) return false;
                Route done = dragging;
                PointF control = dragControl;
                dragging = null;
                dragControl = null;
                if (moved && control != null) {
                    listener.bent(done, new GeoPoint(map.getProjection().fromPixels(Math.round(control.x), Math.round(control.y))));
                } else if (!moved) {
                    listener.tapped(done);
                }
                map.invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                boolean held = dragging != null;
                dragging = null;
                dragControl = null;
                map.invalidate();
                return held;
            default:
                return dragging != null;
        }
    }
}
