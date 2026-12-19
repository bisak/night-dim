package io.github.bisak.nightdim;

import java.time.LocalDate;

final class Sun {
    private Sun() {}

    static long[] riseSet(LocalDate date, double lat, double lon) {
        double day = date.toEpochDay() - 10957 + 0.0008 - lon / 360.0;
        double anomalyDeg = (357.5291 + 0.98560028 * day) % 360.0;
        double anomaly = Math.toRadians(anomalyDeg);
        double center = 1.9148 * Math.sin(anomaly) + 0.02 * Math.sin(2 * anomaly) + 0.0003 * Math.sin(3 * anomaly);
        double longitude = Math.toRadians((anomalyDeg + center + 180.0 + 102.9372) % 360.0);
        double transit = 2451545.0 + day + 0.0053 * Math.sin(anomaly) - 0.0069 * Math.sin(2 * longitude);
        double sinDeclination = Math.sin(longitude) * Math.sin(Math.toRadians(23.4397));
        double cosDeclination = Math.cos(Math.asin(sinDeclination));
        double phi = Math.toRadians(lat);
        double cosHour = (Math.sin(Math.toRadians(-0.833)) - Math.sin(phi) * sinDeclination)
                / (Math.cos(phi) * cosDeclination);
        if (cosHour < -1 || cosHour > 1) return null;
        double half = Math.toDegrees(Math.acos(cosHour)) / 360.0;
        return new long[] {toMillis(transit - half), toMillis(transit + half)};
    }

    private static long toMillis(double julian) {
        return Math.round((julian - 2440587.5) * 86400000.0);
    }
}
