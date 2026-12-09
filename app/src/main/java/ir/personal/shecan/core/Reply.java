package ir.personal.shecan.core;

import java.net.InetAddress;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Conservative reply classification, based on the visible tokens in the supplied executable.
 * Unknown HTML/JSON/text is never accepted just because HTTP was 200. */
public final class Reply {
    public enum Kind { SUCCESS, AUTH_ERROR, RETRY, UNKNOWN, CANCELLED }
    public final Kind kind;
    public final int httpCode;
    public final long retryAfterMs;
    public Reply(Kind kind, int code, long retryAfterMs) {
        this.kind = kind; this.httpCode = code; this.retryAfterMs = Math.max(0, retryAfterMs);
    }
    public static Reply parse(int code, String body, String retryAfter, long wallNow) {
        long delay = parseRetryAfter(retryAfter, wallNow);
        if (code == 401 || code == 403) return new Reply(Kind.AUTH_ERROR, code, delay);
        if (code == 429 || code >= 500) return new Reply(Kind.RETRY, code, delay);
        if (code < 200 || code >= 300 || body == null || body.length() > 4096)
            return new Reply(Kind.UNKNOWN, code, delay);
        String s = body.trim();
        if (s.startsWith("\ufeff")) s = s.substring(1).trim();
        s = s.toLowerCase(Locale.ROOT);
        if (s.equals("good") || s.equals("nochg") || s.equals("success") || s.equals("updated"))
            return new Reply(Kind.SUCCESS, code, delay);
        if (s.startsWith("good ") && ipLiteral(s.substring(5).trim())
                || s.startsWith("nochg ") && ipLiteral(s.substring(6).trim()))
            return new Reply(Kind.SUCCESS, code, delay);
        if (s.equals("badauth") || s.equals("forbidden") || s.equals("notfqdn") || s.equals("nohost")
                || s.equals("invalid") || s.equals("unauthorized") || s.equals("abuse"))
            return new Reply(Kind.AUTH_ERROR, code, delay);
        if (s.equals("dnserr") || s.equals("911")) return new Reply(Kind.RETRY, code, delay);
        return new Reply(Kind.UNKNOWN, code, delay);
    }
    private static boolean ipLiteral(String s) {
        if (s.length() > 45 || s.isEmpty()) return false;
        if (s.indexOf(':') >= 0) {
            // Character allowlist makes this an address-only parse, never a DNS lookup.
            if (!s.matches("[0-9a-f:.]+")) return false;
            try { InetAddress.getByName(s); return true; } catch (Exception ignored) { return false; }
        }
        String[] parts = s.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 3 || !p.matches("[0-9]+")) return false;
            if (p.length() > 1 && p.charAt(0) == '0') return false;
            if (Integer.parseInt(p) > 255) return false;
        }
        return true;
    }
    public static long parseRetryAfter(String header, long wallNow) {
        if (header == null || header.length() > 128) return 0;
        String h = header.trim();
        try {
            if (h.matches("[0-9]+")) {
                long seconds = Long.parseLong(h);
                return seconds > Long.MAX_VALUE / 1000 ? Long.MAX_VALUE : seconds * 1000;
            }
            long at = ZonedDateTime.parse(h, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
            return at <= wallNow ? 0 : at - wallNow;
        } catch (Exception ignored) {
            // Absurdly long numeric server delays must not become an immediate retry.
            return h.matches("[0-9]+") ? Long.MAX_VALUE : 0;
        }
    }
    public static long addSaturated(long a, long b) {
        return b > Long.MAX_VALUE - a ? Long.MAX_VALUE : a + b;
    }
}
