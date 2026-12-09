package ir.personal.shecan.core;

import java.net.URI;
import java.net.URISyntaxException;

/** Strict, non-network URL parser. Never put its input in an exception or log. */
public final class Endpoint {
    private Endpoint() {}
    public static String normalize(String input) {
        if (input == null || input.length() > 4096) throw invalid();
        String s = input.trim();
        if (s.isEmpty()) throw invalid();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= 32 || c >= 127 || c == '\\') throw invalid();
        }
        try {
            URI u = new URI(s);
            String scheme = u.getScheme();
            if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) throw invalid();
            if (!"ddns.shecan.ir".equalsIgnoreCase(u.getHost()) || u.getRawUserInfo() != null
                    || u.getRawFragment() != null || !"/update".equals(u.getRawPath())) throw invalid();
            int port = u.getPort();
            if (!(port == -1 || port == 443 || (port == 80 && "http".equalsIgnoreCase(scheme)))) throw invalid();
            String q = u.getRawQuery();
            if (q == null || !q.startsWith("password=")) throw invalid();
            String token = q.substring(9);
            if (token.isEmpty() || token.length() > 2048) throw invalid();
            // Exactly one opaque credential. Encoded characters remain encoded.
            for (int i = 0; i < token.length(); i++) {
                char c = token.charAt(i);
                if (isTokenChar(c)) continue;
                if (c == '%' && i + 2 < token.length()) {
                    int a = Character.digit(token.charAt(i+1), 16);
                    int b = Character.digit(token.charAt(i+2), 16);
                    int v = a * 16 + b;
                    if (a < 0 || b < 0 || v < 33 || v == 127) throw invalid();
                    i += 2;
                } else throw invalid();
            }
            return "https://ddns.shecan.ir/update?password=" + token;
        } catch (URISyntaxException e) { throw invalid(); }
    }
    private static boolean isTokenChar(char c) {
        return c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9'
                || "-._~+=/".indexOf(c) >= 0;
    }
    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid personal Shecan update URL");
    }
}
