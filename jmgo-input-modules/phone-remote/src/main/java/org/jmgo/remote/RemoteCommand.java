package org.jmgo.remote;

import java.util.Locale;

/** Buttons the phone page can press. Names are the wire format of {@code /key?c=...}. */
public enum RemoteCommand {
    UP, DOWN, LEFT, RIGHT, OK, BACK, HOME, VOLUME_UP, VOLUME_DOWN, MUTE, PLAY_PAUSE;

    /** Returns null for anything that is not a known button, so callers can answer 400. */
    public static RemoteCommand parse(String value) {
        if (value == null) return null;
        String name = value.trim().toUpperCase(Locale.ROOT);
        for (RemoteCommand command : values()) {
            if (command.name().equals(name)) return command;
        }
        return null;
    }
}
