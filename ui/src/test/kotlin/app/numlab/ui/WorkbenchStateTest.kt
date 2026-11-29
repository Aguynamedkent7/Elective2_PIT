package app.numlab.ui

import app.numlab.domain.interp.MAX_INTERP_POINTS
import app.numlab.domain.interp.PointRow
import app.numlab.ui.workbench.BLANK_ROWS
import app.numlab.ui.workbench.pasteText
import app.numlab.ui.workbench.pastedRows
import app.numlab.ui.workbench.pointCount
import app.numlab.ui.workbench.tolDisplay
import app.numlab.ui.workbench.tolValid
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

    @Test
    fun pasteKeepsAtMostTheCapRows() {
        val text = (1..300).joinToString("\n") { "$it ${it * 2}" }
        assertEquals(MAX_INTERP_POINTS, pastedRows(text)!!.size)
    }

    @Test
    fun toleranceShowsPowersOfTenPrettyAndOtherValuesAsTyped() {
        assertEquals("10⁻⁵", tolDisplay("1e-5"))
        assertEquals("10⁻¹²", tolDisplay("1e-12"))
        assertEquals("5e-4", tolDisplay("5e-4"))
        assertEquals("0.003", tolDisplay(" 0.003 "))
        assertEquals(true, tolValid("5e-4"))
        assertEquals(false, tolValid("0"))
        assertEquals(false, tolValid("abc"))
    }
}
