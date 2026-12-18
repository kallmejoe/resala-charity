package com.resala.gui.components;

import com.resala.gui.components.FormDialog.Field;
import com.resala.gui.components.FormDialog.Type;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Whole-number fields are checked in the form, with the field's name in the message. */
class FormDialogTest {

    private final Field rating = new Field("rating", "Rating", Type.WHOLE, true, "4", 1, 5);
    private final Field hours = new Field("hours", "Hours", Type.WHOLE, true, null, 1);

    @Test
    void acceptsWholeNumbersInRange() {
        assertNull(FormDialog.wholeNumberProblem(rating, "5"));
        assertNull(FormDialog.wholeNumberProblem(hours, "40"));
        assertNull(FormDialog.wholeNumberProblem(hours, ""));
    }

    @Test
    void explainsWhatIsWrong() {
        assertEquals("Hours must be a whole number", FormDialog.wholeNumberProblem(hours, "2.5"));
        assertEquals("Rating must be between 1 and 5", FormDialog.wholeNumberProblem(rating, "7"));
        assertEquals("Hours must be at least 1", FormDialog.wholeNumberProblem(hours, "0"));
    }
}
