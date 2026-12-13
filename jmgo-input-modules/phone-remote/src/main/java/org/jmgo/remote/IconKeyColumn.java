package org.jmgo.remote;

/** Which of a keyboard's unlabeled icon keys is the space bar. */
final class IconKeyColumn {
    private IconKeyColumn() {}

    /**
     * Index, counted from the top, of the space key among {@code count} icon keys, or -1 when
     * the layout is not the known backspace / space / shift column and guessing would mistype.
     */
    static int spaceIndex(int count) {
        return count == 3 ? 1 : -1;
    }
}
