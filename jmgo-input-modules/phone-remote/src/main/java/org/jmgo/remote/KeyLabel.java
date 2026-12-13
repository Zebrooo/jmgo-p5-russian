package org.jmgo.remote;

import java.util.Locale;

/**
 * Recognises keys of an app's own on-screen keyboard by what the key shows. Some TV apps
 * (VK Video) draw the search box as plain text, so the only way in is to press their keys.
 */
final class KeyLabel {
    private KeyLabel() {}

    /** True when a key labelled {@code text} / described as {@code description} types {@code character}. */
    static boolean types(CharSequence text, CharSequence description, char character) {
        if (character == ' ') return isAny(description, "пробел", "space") || isAny(text, "пробел", "space", "␣");
        if (text == null || text.length() != 1) return false;
        return Character.toLowerCase(text.charAt(0)) == Character.toLowerCase(character);
    }

    /** The button that empties the search box; apps show it only while there is text. */
    static boolean isClear(CharSequence text, CharSequence description) {
        return isAny(description, "очистить", "clear") || isAny(text, "очистить", "clear");
    }

    static boolean isSubmit(CharSequence text, CharSequence description) {
        return isAny(description, "поиск", "найти", "search") || isAny(text, "поиск", "найти", "search");
    }

    /** A key that brings up another layout: Cyrillic, Latin, or digits and symbols. */
    static boolean isLayoutSwitch(CharSequence text) {
        return isAny(text, "eng", "en", "рус", "ру", "rus", "ru", "abc", "абв",
                "123", "?123", "!#1", "#&,", "#+=");
    }

    private static boolean isAny(CharSequence value, String... options) {
        if (value == null) return false;
        String normalized = value.toString().trim().toLowerCase(Locale.ROOT);
        for (String option : options) {
            if (normalized.equals(option)) return true;
        }
        return false;
    }
}
