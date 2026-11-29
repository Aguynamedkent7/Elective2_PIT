package app.numlab.ui

import app.numlab.domain.interp.PointRow
import app.numlab.ui.workbench.BLANK_ROWS
import app.numlab.ui.workbench.pastedRows
import app.numlab.ui.workbench.pasteText
import app.numlab.ui.workbench.pointCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkbenchStateTest {
    @Test
    fun pointCountAcceptsConstantExpressionsAndUnicodeMinus() {
        assertEquals(
            2,
            pointCount(listOf(PointRow("pi/2", "−1"), PointRow("1", "sqrt(2)"), PointRow("x", "3"))),
        )
    }

    @Test
    fun pasteModeStartsFromTheCurrentRows() {
        assertEquals("0 1\n2 3", pasteText(listOf(PointRow("0", "1"), PointRow("", ""), PointRow(" 2", "3 "))))
    }

    @Test
    fun clearingPasteTextResetsRowsAndJunkKeepsThem() {
        assertEquals(BLANK_ROWS, pastedRows("  \n "))
        assertNull(pastedRows("abc"))
        assertEquals(listOf(PointRow("0", "1"), PointRow("2", "3")), pastedRows("0 1\n2 3"))
    }
}
