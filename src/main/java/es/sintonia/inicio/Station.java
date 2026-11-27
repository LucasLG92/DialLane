package es.sintonia.inicio;

import android.net.Uri;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

final class Station {
    private static final String IDENTIFIER = "AMFM_FREQUENCY";
    private static final String PROGRAM = "broadcastradio://program/";

    final String name;
    final Uri uri;
    final String mediaId;
    final int kilohertz;

    Station(String name, Uri uri, String mediaId) {
        this.name = name;
        this.uri = uri;
        this.mediaId = mediaId;
        kilohertz = frequency(uri);
    }

    static Station manual(String name, int kilohertz) {
        return new Station(name, Uri.parse(PROGRAM + IDENTIFIER + "/" + kilohertz), null);
    }

    static boolean isProgram(Uri uri) {
        return uri != null && "broadcastradio".equals(uri.getScheme())
                && "program".equals(uri.getHost()) && uri.getPathSegments().size() == 2;
    }

    static boolean isFm(int kilohertz) {
        return kilohertz >= 76000 && kilohertz <= 108000;
    }

    boolean isFmProgram() {
        return kilohertz != 0 || (isProgram(uri) && "RDS_PI".equals(uri.getPathSegments().get(0)));
    }

    static boolean isFmUri(Uri uri) {
        return isProgram(uri) && (frequency(uri) != 0 || "RDS_PI".equals(uri.getPathSegments().get(0)));
    }

    private static int frequency(Uri uri) {
        if (!isProgram(uri)) {
            return 0;
        }
        List<String> path = uri.getPathSegments();
        if (IDENTIFIER.equals(path.get(0))) {
            return parseFrequency(path.get(1));
        }
        int frequency = 0;
        for (String alternative : uri.getQueryParameters(IDENTIFIER)) {
            int candidate = parseFrequency(alternative);
            if (candidate != 0) {
                if (frequency != 0 && frequency != candidate) {
                    return 0;
                }
                frequency = candidate;
            }
        }
        return frequency;
    }

    private static int parseFrequency(String value) {
        try {
            int parsed = value.regionMatches(true, 0, "0x", 0, 2)
                    ? Integer.parseInt(value.substring(2), 16) : Integer.parseInt(value);
            return isFm(parsed) ? parsed : 0;
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }

    String frequencyLabel() {
        if (kilohertz == 0) {
            return "";
        }
        DecimalFormat decimal = new DecimalFormat("0.0##",
                DecimalFormatSymbols.getInstance(Locale.getDefault()));
        return decimal.format(kilohertz / 1000d);
    }

    String bandLabel() {
        return kilohertz == 0 ? "FM" : frequencyLabel() + " FM";
    }

    boolean matches(Station other) {
        if (other == null) {
            return false;
        }
        if (kilohertz > 0 && other.kilohertz > 0 && kilohertz != other.kilohertz) return false;
        List<String> identifier = uri.getPathSegments();
        return identifier.equals(other.uri.getPathSegments())
                || (kilohertz != 0 && kilohertz == other.kilohertz
                && (IDENTIFIER.equals(identifier.get(0))
                || IDENTIFIER.equals(other.uri.getPathSegments().get(0))));
    }
}
