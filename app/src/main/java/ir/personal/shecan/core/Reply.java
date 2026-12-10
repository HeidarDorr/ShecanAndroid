package ir.personal.shecan.core;

import java.net.InetAddress;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Conservative classification compatible with the supplied Windows 1.1.4 parser.
 * Bare IPv4 and exact "ok" are accepted there as well as the existing tokens.
 * Unknown HTML/JSON/text is never accepted just because HTTP was 200.
 * Evidence contains only fixed categories; never retain the body or an IP address. */
public final class Reply {
    public enum Kind { SUCCESS, AUTH_ERROR, RETRY, UNKNOWN, CANCELLED }
    public enum Evidence { NOT_INSPECTED, HTTP_AUTH, HTTP_RETRY, HTTP_UNEXPECTED,
        EMPTY, TOO_LARGE, TOKEN_SUCCESS, TOKEN_OK, IPV4_LITERAL, DYNDNS_WITH_IP,
        TOKEN_AUTH, TOKEN_RETRY, HTML_UNRECOGNIZED, JSON_UNRECOGNIZED, TEXT_UNRECOGNIZED }
    public final Evidence evidence;
    public final Kind kind;
    public final int httpCode;
    public final long retryAfterMs;
    public Reply(Kind kind, int code, long retryAfterMs) {
        this(kind, code, retryAfterMs, Evidence.NOT_INSPECTED);
    }
    public Reply(Kind kind, int code, long retryAfterMs, Evidence evidence) {
        this.kind = kind; this.httpCode = code; this.retryAfterMs = Math.max(0, retryAfterMs);
        this.evidence = evidence;
    }
    public static Reply parse(int code, String body, String retryAfter, long wallNow) {
        long delay = parseRetryAfter(retryAfter, wallNow);
        if (code == 401 || code == 403) return new Reply(Kind.AUTH_ERROR, code, delay, Evidence.HTTP_AUTH);
        if (code == 408 || code == 429 || code >= 500)
            return new Reply(Kind.RETRY, code, delay, Evidence.HTTP_RETRY);
        if (code < 200 || code >= 300 || code == 204 || code == 205)
            return new Reply(Kind.UNKNOWN, code, delay, Evidence.HTTP_UNEXPECTED);
        if (body == null) return new Reply(Kind.UNKNOWN, code, delay, Evidence.EMPTY);
        if (body.length() > 4096) return new Reply(Kind.UNKNOWN, code, delay, Evidence.TOO_LARGE);
        String s = body.trim();
        if (s.startsWith("\ufeff")) s = s.substring(1).trim();
        s = s.toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return new Reply(Kind.UNKNOWN, code, delay, Evidence.EMPTY);
        if (s.equals("good") || s.equals("nochg") || s.equals("success") || s.equals("updated"))
            return new Reply(Kind.SUCCESS, code, delay, Evidence.TOKEN_SUCCESS);
        if (s.equals("ok")) return new Reply(Kind.SUCCESS, code, delay, Evidence.TOKEN_OK);
        // Exact dotted-quad only. No DNS resolution, JSON search or substring match.
        if (ipv4Literal(s)) return new Reply(Kind.SUCCESS, code, delay, Evidence.IPV4_LITERAL);
        if (s.startsWith("good ") && ipLiteral(s.substring(5).trim())
                || s.startsWith("nochg ") && ipLiteral(s.substring(6).trim()))
            return new Reply(Kind.SUCCESS, code, delay, Evidence.DYNDNS_WITH_IP);
        if (s.equals("badauth") || s.equals("forbidden") || s.equals("notfqdn") || s.equals("nohost")
                || s.equals("invalid") || s.equals("unauthorized") || s.equals("abuse"))
            return new Reply(Kind.AUTH_ERROR, code, delay, Evidence.TOKEN_AUTH);
        if (s.equals("dnserr") || s.equals("911"))
            return new Reply(Kind.RETRY, code, delay, Evidence.TOKEN_RETRY);
        Evidence shape = s.startsWith("<") ? Evidence.HTML_UNRECOGNIZED
                : s.startsWith("{") || s.startsWith("[") ? Evidence.JSON_UNRECOGNIZED : Evidence.TEXT_UNRECOGNIZED;
        return new Reply(Kind.UNKNOWN, code, delay, shape);
    }
    private static boolean ipLiteral(String s) {
        if (s.length() > 45 || s.isEmpty()) return false;
        if (s.indexOf(':') >= 0) {
            // Character allowlist makes this an address-only parse, never a DNS lookup.
            if (!s.matches("[0-9a-f:.]+")) return false;
            try { InetAddress.getByName(s); return true; } catch (Exception ignored) { return false; }
        }
        return ipv4Literal(s);
    }
    private static boolean ipv4Literal(String s) {
        if (s.length() < 7 || s.length() > 15) return false;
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
