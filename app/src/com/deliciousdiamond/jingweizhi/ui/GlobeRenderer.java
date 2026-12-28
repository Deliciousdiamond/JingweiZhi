package com.deliciousdiamond.jingweizhi.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Orthographic globe graticule used by the hero globe and the loading scanner. */
public final class GlobeRenderer {
    private GlobeRenderer() {}

    /** Returns {xNorm, yNorm, visible(1|0)} in the unit disc. */
    public static double[] project(double latDeg, double lonDeg, double lat0Deg, double lon0Deg) {
        double lat = Math.toRadians(latDeg);
        double lon = Math.toRadians(lonDeg);
        double lat0 = Math.toRadians(lat0Deg);
        double lon0 = Math.toRadians(lon0Deg);
        double dlon = lon - lon0;
        double cosLat = Math.cos(lat), sinLat = Math.sin(lat);
        double cosLat0 = Math.cos(lat0), sinLat0 = Math.sin(lat0);
        double cosC = sinLat0 * sinLat + cosLat0 * cosLat * Math.cos(dlon);
        if (cosC <= 0.015) return new double[]{0, 0, 0};
        double x = cosLat * Math.sin(dlon);
        double y = -(cosLat0 * sinLat - sinLat0 * cosLat * Math.cos(dlon));
        return new double[]{x, y, 1};
    }

    public static void drawGraticule(Canvas canvas, float cx, float cy, float radius,
                                     double lat0Deg, double lon0Deg,
                                     Paint linePaint, Paint dotPaint) {
        Path path = new Path();
        // Parallels
        for (int lat = -60; lat <= 60; lat += 30) {
            path.reset();
            boolean down = false;
            for (int lon = -180; lon <= 180; lon += 6) {
                double[] p = project(lat, lon, lat0Deg, lon0Deg);
                if (p[2] > 0) {
                    float x = cx + (float) (p[0] * radius);
                    float y = cy + (float) (p[1] * radius);
                    if (!down) { path.moveTo(x, y); down = true; } else path.lineTo(x, y);
                } else {
                    down = false;
                }
            }
            canvas.drawPath(path, linePaint);
        }
        // Meridians
        for (int lon = -180; lon < 180; lon += 30) {
            path.reset();
            boolean down = false;
            for (int lat = -80; lat <= 80; lat += 4) {
                double[] p = project(lat, lon, lat0Deg, lon0Deg);
                if (p[2] > 0) {
                    float x = cx + (float) (p[0] * radius);
                    float y = cy + (float) (p[1] * radius);
                    if (!down) { path.moveTo(x, y); down = true; } else path.lineTo(x, y);
                } else {
                    down = false;
                }
            }
            canvas.drawPath(path, linePaint);
        }
        // Dots on the graticule intersections
        float dr = Math.max(radius * 0.017f, 1.1f);
        for (int lat = -60; lat <= 60; lat += 30) {
            for (int lon = -180; lon < 180; lon += 30) {
                double[] p = project(lat, lon, lat0Deg, lon0Deg);
                if (p[2] > 0) {
                    canvas.drawCircle(cx + (float) (p[0] * radius), cy + (float) (p[1] * radius), dr, dotPaint);
                }
            }
        }
    }
}
