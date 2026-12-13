package dev.nesyou.scopai.ui.core.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val contentIndication = LocalIndication.current
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = ENABLED_VALUES,
    )
    val baseShape = MaterialTheme.shapes.large.copy(
        bottomStart = CornerSize(0.dp),
        bottomEnd = CornerSize(0.dp),
    )
    val sheetShape = remember(sheetState, baseShape) { BottomSheetShape(sheetState, baseShape) }

    CompositionLocalProvider(
        LocalIndication provides ripple(
            enablePressIndication = false,
            enableDragIndication = false,
            enableFocusIndication = false,
            enableHoverIndication = false
        )
    ) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            shape = sheetShape,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            CompositionLocalProvider(LocalIndication provides contentIndication) {
                content()
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
private val ENABLED_VALUES = setOf(SheetValue.Hidden, SheetValue.Expanded)

@OptIn(ExperimentalMaterial3Api::class)
private class BottomSheetShape(
    private val sheetState: SheetState,
    private val baseShape: CornerBasedShape,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val offset = if (sheetState.hasExpandedState) {
            sheetState.requireOffset().coerceAtLeast(0f)
        } else {
            Float.POSITIVE_INFINITY
        }
        return baseShape.copy(
            topStart = CornerSize(baseShape.topStart.toPx(size, density).coerceAtMost(offset)),
            topEnd = CornerSize(baseShape.topEnd.toPx(size, density).coerceAtMost(offset)),
        ).createOutline(size, layoutDirection, density)
    }
}