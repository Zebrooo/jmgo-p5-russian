package org.jmgo.remote;

/** Position of the on-screen cursor the phone touchpad drives. */
final class PointerState {
    private final int width;
    private final int height;
    private int x;
    private int y;

    PointerState(int width, int height) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.x = this.width / 2;
        this.y = this.height / 2;
    }

    synchronized void move(int dx, int dy) {
        x = clamp(x + dx, width - 1);
        y = clamp(y + dy, height - 1);
    }

    synchronized int x() { return x; }
    synchronized int y() { return y; }

    /** Where a swipe that starts at the cursor ends, kept inside the screen. */
    synchronized int[] swipeEnd(int dx, int dy) {
        return new int[] {clamp(x + dx, width - 1), clamp(y + dy, height - 1)};
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }
}
