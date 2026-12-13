package org.jmgo.remote;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/** Decides what the phone may ask the projector's browser to open. */
final class LinkPolicy {
    static final int MAX_LENGTH = 2048;
    static final int MAX_QUERY_LENGTH = 200;
    static final String SEARCH_URL = "https://yandex.ru/search/?text=";

    private LinkPolicy() {}

    /**
     * Returns an http(s) address, or null. Only web links are opened: other schemes
     * (intent:, file:, content:, tel:, app deep links) could start arbitrary apps or read files.
     */
    static String normalize(String input) {
        if (input == null) return null;
        String link = input.trim();
        if (link.isEmpty() || link.length() > MAX_LENGTH) return null;
        for (int i = 0; i < link.length(); i++) {
            char c = link.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) return null;
        }
        String lower = link.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return hasHost(link.substring(link.indexOf("://") + 3)) ? link : null;
        }
        if (link.contains("://") || schemeBeforeHost(link)) return null;
        return hasHost(link) && link.contains(".") ? "https://" + link : null;
    }

    /**
     * Like {@link #normalize}, but plain words become a web search, so the phone can search
     * without aiming at the browser's address bar. Other schemes are still refused, not searched.
     */
    static String linkOrSearch(String input) {
        String link = normalize(input);
        if (link != null || input == null) return link;
        String query = input.trim();
        if (query.isEmpty() || query.length() > MAX_QUERY_LENGTH) return null;
        if (query.contains("://") || (!query.contains(" ") && schemeBeforeHost(query))) return null;
        for (int i = 0; i < query.length(); i++) {
            if (Character.isISOControl(query.charAt(i))) return null;
        }
        try {
            return SEARCH_URL + URLEncoder.encode(query, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return null;
        }
    }

    /** True for "mailto:x", "intent:#..." and the like, false for "example.com:8080/path". */
    private static boolean schemeBeforeHost(String link) {
        int colon = link.indexOf(':');
        if (colon <= 0) return false;
        int slash = link.indexOf('/');
        if (slash >= 0 && slash < colon) return false;
        String afterColon = link.substring(colon + 1);
        int end = afterColon.indexOf('/');
        String port = end < 0 ? afterColon : afterColon.substring(0, end);
        if (port.isEmpty()) return true;
        for (int i = 0; i < port.length(); i++) {
            if (!Character.isDigit(port.charAt(i))) return true;
        }
        return false;
    }

    private static boolean hasHost(String rest) {
        if (rest.isEmpty()) return false;
        char first = rest.charAt(0);
        return first != '/' && first != '?' && first != '#' && first != ':' && first != '.';
    }
}
