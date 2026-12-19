package org.openclaw.occhat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualAnswerTest {
    @Test fun rejectsEmptyOrBlankInput() {
        assertNull(ManualAnswer.confirm(""))
        assertNull(ManualAnswer.confirm(" \n\t"))
    }

    @Test fun preservesExactlyWhatTheUserProvided() {
        val text = "  Antwort\n第二行 🐾\n"
        assertEquals(text, ManualAnswer.confirm(text))
    }
}
