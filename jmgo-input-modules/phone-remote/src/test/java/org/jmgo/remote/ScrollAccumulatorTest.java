package org.jmgo.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.jmgo.remote.ScrollAccumulator.Step;
import org.junit.Test;

public class ScrollAccumulatorTest {
    @Test public void smallMovesAddUpToOneStep() {
        ScrollAccumulator scroll = new ScrollAccumulator(200);
        assertEquals(Step.NONE, scroll.add(0, -90));
        assertEquals(Step.NONE, scroll.add(0, -90));
        assertEquals(Step.FORWARD, scroll.add(0, -90));
        assertEquals(Step.NONE, scroll.add(0, -90));
    }

    @Test public void directionFollowsTheFinger() {
        assertEquals(Step.BACKWARD, new ScrollAccumulator(200).add(0, 250));
        assertEquals(Step.RIGHT, new ScrollAccumulator(200).add(-250, 10));
        assertEquals(Step.LEFT, new ScrollAccumulator(200).add(250, 10));
    }

    @Test public void shortcutsComeFromAFixedList() {
        assertEquals("ru.rutube.app", AppShortcut.parse("rutube").packageName());
        assertEquals(AppShortcut.BROWSER, AppShortcut.parse("BROWSER"));
        assertNull(AppShortcut.parse("com.android.settings"));
        assertNull(AppShortcut.parse(null));
    }
}
