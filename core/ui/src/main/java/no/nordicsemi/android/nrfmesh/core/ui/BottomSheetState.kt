package no.nordicsemi.android.nrfmesh.core.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The state of the bottom sheet that displays the content, or null if it is not in a bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
val LocalBottomSheetState = staticCompositionLocalOf<SheetState?> { null }

/**
 * Returns the height of the part of the bottom sheet that is visible, below its header, or null if
 * the content is not in a bottom sheet.
 *
 * The content of a bottom sheet is as tall as the expanded sheet, so centering it in all of the
 * available height puts it out of sight when the sheet is partially expanded. The height follows
 * the offset of the sheet in every state, so it does not jump when the sheet is dragged or settles.
 * While the offset is not known, before the sheet has been laid out, nothing is shown.
 *
 * @param headerHeight Height taken by the drag handle and the header of the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun bottomSheetVisibleHeight(headerHeight: Dp = 96.dp): Dp? {
    val sheetState = LocalBottomSheetState.current ?: return null
    val screenHeight = LocalWindowInfo.current.containerSize.height
    val offset = runCatching { sheetState.requireOffset() }.getOrNull() ?: return 0.dp
    return with(LocalDensity.current) {
        visibleSheetHeight(
            screenHeight = screenHeight.toDp(),
            offset = offset.toDp(),
            headerHeight = headerHeight
        )
    }
}

/**
 * Returns the height of the part of the sheet below its header that is on the screen.
 *
 * @param screenHeight Height of the screen.
 * @param offset       Distance from the top of the screen to the top of the sheet.
 * @param headerHeight Height taken by the drag handle and the header of the sheet.
 */
internal fun visibleSheetHeight(screenHeight: Dp, offset: Dp, headerHeight: Dp): Dp =
    (screenHeight - offset - headerHeight).coerceAtLeast(0.dp)
