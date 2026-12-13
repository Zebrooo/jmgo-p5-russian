package org.jmgo.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KeyLabelTest {
    @Test public void letterKeysMatchIgnoringCase() {
        assertTrue(KeyLabel.types("Й", null, 'й'));
        assertTrue(KeyLabel.types("й", null, 'Й'));
        assertTrue(KeyLabel.types("7", null, '7'));
        assertFalse(KeyLabel.types("Ц", null, 'й'));
    }

    @Test public void wordsAreNotLetterKeys() {
        assertFalse(KeyLabel.types("ENG", null, 'e'));
        assertFalse(KeyLabel.types("", null, 'a'));
        assertFalse(KeyLabel.types(null, "Поиск", 'п'));
    }

    @Test public void spaceIsFoundByDescription() {
        assertTrue(KeyLabel.types("", "Пробел", ' '));
        assertFalse(KeyLabel.types("", "Поиск", ' '));
    }

    @Test public void serviceKeys() {
        assertTrue(KeyLabel.isClear("", "Очистить"));
        assertFalse(KeyLabel.isClear("", "Удалить символ"));
        assertTrue(KeyLabel.isSubmit("", "Поиск"));
        assertFalse(KeyLabel.isSubmit("Поиск видео, фильмов, сериалов", null));
        assertTrue(KeyLabel.isLayoutSwitch("ENG"));
        assertTrue(KeyLabel.isLayoutSwitch("РУС"));
        assertTrue(KeyLabel.isLayoutSwitch("#&,"));
        assertTrue(KeyLabel.isLayoutSwitch("!#1"));
        assertFalse(KeyLabel.isLayoutSwitch("Найти"));
    }

    @Test public void spaceIsTheMiddleOfThreeIconKeysOnly() {
        assertEquals(1, IconKeyColumn.spaceIndex(3));
        assertEquals(-1, IconKeyColumn.spaceIndex(2));
        assertEquals(-1, IconKeyColumn.spaceIndex(0));
        assertEquals(-1, IconKeyColumn.spaceIndex(5));
    }
}
