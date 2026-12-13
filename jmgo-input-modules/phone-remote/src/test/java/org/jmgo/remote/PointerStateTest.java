package org.jmgo.remote;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PointerStateTest {
    @Test public void startsInTheMiddle() {
        PointerState pointer = new PointerState(1920, 1080);
        assertEquals(960, pointer.x());
        assertEquals(540, pointer.y());
    }

    @Test public void movesAndStopsAtEdges() {
        PointerState pointer = new PointerState(1920, 1080);
        pointer.move(100, -40);
        assertEquals(1060, pointer.x());
        assertEquals(500, pointer.y());
        pointer.move(5000, 5000);
        assertEquals(1919, pointer.x());
        assertEquals(1079, pointer.y());
        pointer.move(-9000, -9000);
        assertEquals(0, pointer.x());
        assertEquals(0, pointer.y());
    }

    @Test public void swipeEndStaysOnScreenAndDoesNotMoveCursor() {
        PointerState pointer = new PointerState(1920, 1080);
        assertArrayEquals(new int[] {960, 0}, pointer.swipeEnd(0, -900));
        assertEquals(540, pointer.y());
    }
}
