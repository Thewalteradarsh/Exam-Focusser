package com.regainclone.focus.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ScreenWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

data class ResponsiveSpec(
    val widthClass: ScreenWidthClass,
    val maxWidth: Dp,
    val maxHeight: Dp,
    val isSmallPhone: Boolean,
    val isLandscape: Boolean,
    val useNavigationRail: Boolean,
    val useTwoColumn: Boolean,
    val horizontalPadding: Dp,
    val timerDiameter: Dp,
    val contentMaxWidth: Dp
)

@Composable
fun rememberResponsiveSpec(maxWidth: Dp, maxHeight: Dp): ResponsiveSpec {
    return remember(maxWidth, maxHeight) {
        val widthClass = when {
            maxWidth >= 840.dp -> ScreenWidthClass.EXPANDED
            maxWidth >= 600.dp -> ScreenWidthClass.MEDIUM
            else -> ScreenWidthClass.COMPACT
        }
        val isSmallPhone = maxWidth < 360.dp
        val isLandscape = maxWidth > maxHeight
        val useNavRail = widthClass != ScreenWidthClass.COMPACT
        val useTwoColumn = maxWidth >= 680.dp
        val horizontalPadding = when {
            isSmallPhone -> 12.dp
            widthClass == ScreenWidthClass.COMPACT -> 16.dp
            widthClass == ScreenWidthClass.MEDIUM -> 22.dp
            else -> 28.dp
        }
        val timerDiameter = when {
            isSmallPhone -> 188.dp
            isLandscape && maxHeight < 460.dp -> 184.dp
            widthClass == ScreenWidthClass.COMPACT -> 224.dp
            else -> 244.dp
        }
        val contentMaxWidth = when (widthClass) {
            ScreenWidthClass.COMPACT -> Dp.Unspecified
            ScreenWidthClass.MEDIUM -> 760.dp
            ScreenWidthClass.EXPANDED -> 1080.dp
        }

        ResponsiveSpec(
            widthClass = widthClass,
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            isSmallPhone = isSmallPhone,
            isLandscape = isLandscape,
            useNavigationRail = useNavRail,
            useTwoColumn = useTwoColumn,
            horizontalPadding = horizontalPadding,
            timerDiameter = timerDiameter,
            contentMaxWidth = contentMaxWidth
        )
    }
}

@Composable
fun ResponsiveLayout(
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.(ResponsiveSpec) -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        val spec = rememberResponsiveSpec(maxWidth = maxWidth, maxHeight = maxHeight)
        content(spec)
    }
}

