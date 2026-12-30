package org.telegram.ui.Components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SelectionMenuTest {

    @Test
    public void savedOrderComesFirstAndNothingIsLost() {
        final int all = SelectionMenu.parse("").size();
        final List<SelectionMenu.Action> list = SelectionMenu.parse("bold,-paste,copy");
        assertEquals(all, list.size());
        assertEquals("bold", list.get(0).key);
        assertEquals("paste", list.get(1).key);
        assertFalse(list.get(1).shown);
        assertEquals("copy", list.get(2).key);
        assertTrue(list.get(2).shown);
    }

    @Test
    public void unknownAndRepeatedEntriesAreIgnored() {
        final List<SelectionMenu.Action> list = SelectionMenu.parse("copy,gone,copy,-");
        final Set<String> keys = new HashSet<>();
        for (SelectionMenu.Action action : list) {
            assertTrue(keys.add(action.key));
        }
        assertEquals("copy", list.get(0).key);
    }
}
