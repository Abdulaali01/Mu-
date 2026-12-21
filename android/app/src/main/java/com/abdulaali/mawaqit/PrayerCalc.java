package com.abdulaali.mawaqit;

/** حساب مواقيت الصلاة (نفس خوارزمية الصفحة). يرجع الدقائق من منتصف الليل:
 *  [الفجر، الشروق، الظهر، العصر، المغرب، العشاء] */
public final class PrayerCalc {
    private static double rad(double d) { return d * Math.PI / 180; }
    private static double sin(double d) { return Math.sin(rad(d)); }
    private static double cos(double d) { return Math.cos(rad(d)); }
    private static double tan(double d) { return Math.tan(rad(d)); }
    private static double asin(double x) { return Math.toDegrees(Math.asin(x)); }
    private static double acos(double x) { return Math.toDegrees(Math.acos(x)); }
    private static double atan2(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }
    private static double acot(double x) { return Math.toDegrees(Math.atan(1 / x)); }
    private static double fix(double a, double b) { a = a - b * Math.floor(a / b); return a < 0 ? a + b : a; }

    private static double julian(int y, int m, int d) {
        if (m <= 2) { y--; m += 12; }
        double A = Math.floor(y / 100.0), B = 2 - A + Math.floor(A / 4);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + B - 1524.5;
    }

    private static double[] sunPos(double jd) {
        double n = jd - 2451545, g = fix(357.529 + .98560028 * n, 360), q = fix(280.459 + .98564736 * n, 360);
        double L = fix(q + 1.915 * sin(g) + .02 * sin(2 * g), 360), e = 23.439 - .00000036 * n;
        double RA = fix(atan2(cos(e) * sin(L), cos(L)) / 15, 24);
        return new double[]{asin(sin(e) * sin(L)), q / 15 - RA};
    }

    private final double jd, lat;
    private PrayerCalc(double jd, double lat) { this.jd = jd; this.lat = lat; }
    private double mid(double t) { return fix(12 - sunPos(jd + t)[1], 24); }
    private double ang(double a, double t, boolean ccw) {
        double dc = sunPos(jd + t)[0];
        double T = acos((-sin(a) - sin(dc) * sin(lat)) / (cos(dc) * cos(lat))) / 15;
        return mid(t) + (ccw ? -T : T);
    }
    private double asr(double f, double t) {
        double dc = sunPos(jd + t)[0];
        return ang(-acot(f + tan(Math.abs(lat - dc))), t, false);
    }

    /** ishaAngle = NaN إذا العشاء بالدقائق بعد المغرب (ishaMin). maghribAngle = NaN للغروب. */
    public static int[] compute(int y, int m, int d, double lat, double lng, double tz,
                                double fajrAngle, double ishaAngle, double ishaMin, double maghribAngle, double asrFactor) {
        PrayerCalc c = new PrayerCalc(julian(y, m, d) - lng / (15 * 24), lat);
        double[] D = {5, 6, 12, 13, 18, 18, 18};
        double[] T = D.clone(); // fajr, sunrise, dhuhr, asr, sunset, maghrib, isha
        boolean ishaByMin = Double.isNaN(ishaAngle);
        for (int k = 0; k < 2; k++) {
            double[] p = new double[7];
            for (int i = 0; i < 7; i++) p[i] = T[i] / 24;
            double[] N = new double[7];
            N[0] = c.ang(fajrAngle, p[0], true);
            N[1] = c.ang(.833, p[1], true);
            N[2] = c.mid(p[2]);
            N[3] = c.asr(asrFactor, p[3]);
            N[4] = c.ang(.833, p[4], false);
            N[5] = Double.isNaN(maghribAngle) ? c.ang(.833, p[5], false) : c.ang(maghribAngle, p[5], false);
            N[6] = ishaByMin ? N[5] + ishaMin / 60 : c.ang(ishaAngle, p[6], false);
            if (k == 0) for (int i = 0; i < 7; i++) if (Double.isNaN(N[i])) N[i] = D[i];
            T = N;
        }
        for (int i = 0; i < 7; i++) T[i] += tz - lng / 15;
        double night = fix(T[1] - T[4], 24);
        double fp = fajrAngle / 60 * night;
        if (Double.isNaN(T[0]) || fix(T[1] - T[0], 24) > fp) T[0] = T[1] - fp;
        if (!ishaByMin) {
            double ip = ishaAngle / 60 * night;
            if (Double.isNaN(T[6]) || fix(T[6] - T[4], 24) > ip) T[6] = T[4] + ip;
        }
        int[] idx = {0, 1, 2, 3, 5, 6};
        int[] out = new int[6];
        for (int i = 0; i < 6; i++) out[i] = (int) (Math.round(fix(T[idx[i]], 24) * 60) % 1440);
        return out;
    }
}
