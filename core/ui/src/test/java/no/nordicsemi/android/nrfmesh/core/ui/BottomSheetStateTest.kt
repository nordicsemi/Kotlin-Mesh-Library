package no.nordicsemi.android.nrfmesh.core.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomSheetStateTest {

    private val screen = 800.dp
    private val header = 96.dp

    @Test
    fun testPartiallyExpandedSheetIsAsTallAsTheVisiblePartBelowTheHeader() {
        // The sheet covers the lower half of the screen.
        assertEquals(
            304.dp,
            visibleSheetHeight(screenHeight = screen, offset = 400.dp, headerHeight = header)
        )
    }

    @Test
    fun testExpandedSheetTakesTheWholeScreenBelowTheHeader() {
        assertEquals(
            704.dp,
            visibleSheetHeight(screenHeight = screen, offset = 0.dp, headerHeight = header)
        )
    }

    @Test
    fun testHeightIsNeverNegative() {
        // The sheet is almost hidden, so the header does not fit.
        assertEquals(
            0.dp,
            visibleSheetHeight(screenHeight = screen, offset = 780.dp, headerHeight = header)
        )
        // The sheet is below the screen.
        assertEquals(
            0.dp,
            visibleSheetHeight(screenHeight = screen, offset = 900.dp, headerHeight = header)
        )
    }

    @Test
    fun testHeightFollowsTheSheetWithoutJumps() {
        // Dragging the sheet one dp changes the height by one dp, in any state.
        var previous = visibleSheetHeight(screenHeight = screen, offset = 0.dp, headerHeight = header)
        for (offset in 1..700) {
            val height = visibleSheetHeight(
                screenHeight = screen,
                offset = offset.dp,
                headerHeight = header
            )
            assertEquals(1f, (previous - height).value, 0.001f)
            previous = height
        }
        assertTrue(previous >= 0.dp)
    }
}
