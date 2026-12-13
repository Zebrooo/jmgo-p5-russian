package org.jmgo.remote;

import java.util.Locale;

/** Apps the phone page can start. A fixed list: the phone never names a package itself. */
public enum AppShortcut {
    BROWSER("com.yandex.browser"),
    RUTUBE("ru.rutube.app"),
    VK_VIDEO("com.vk.tv"),
    KINOPOISK("ru.kinopoisk.tv"),
    YOUTUBE("org.smarttube.stable");

    private final String packageName;

    AppShortcut(String packageName) {
        this.packageName = packageName;
    }

    public String packageName() { return packageName; }

    public static AppShortcut parse(String value) {
        if (value == null) return null;
        String name = value.trim().toUpperCase(Locale.ROOT);
        for (AppShortcut shortcut : values()) {
            if (shortcut.name().equals(name)) return shortcut;
        }
        return null;
    }
}
