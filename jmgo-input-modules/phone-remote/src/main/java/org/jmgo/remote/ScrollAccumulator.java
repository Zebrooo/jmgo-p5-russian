package org.jmgo.remote;

/**
 * Turns finger travel into whole scroll steps. Without a touchscreen the system refuses
 * injected swipes, so scrolling is done with accessibility scroll actions, which move the
 * content by a fixed step each time.
 */
final class ScrollAccumulator {
    enum Step { NONE, FORWARD, BACKWARD, LEFT, RIGHT }

    private final int threshold;
    private int x;
    private int y;

    ScrollAccumulator(int threshold) {
        this.threshold = threshold;
    }

    /** Dragging the content up (negative dy) scrolls forward, like on a phone. */
    synchronized Step add(int dx, int dy) {
        x += dx;
        y += dy;
        if (Math.abs(y) >= threshold && Math.abs(y) >= Math.abs(x)) {
            Step step = y < 0 ? Step.FORWARD : Step.BACKWARD;
            x = 0;
            y = 0;
            return step;
        }
        if (Math.abs(x) >= threshold) {
            Step step = x < 0 ? Step.RIGHT : Step.LEFT;
            x = 0;
            y = 0;
            return step;
        }
        return Step.NONE;
    }
}
