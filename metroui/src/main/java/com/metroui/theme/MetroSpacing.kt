package com.metroui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Swiss-grid layout metrics and structural constraints derived from Metro specifications.
 */
@Immutable
data class MetroMetrics(
    val gridColumns: Int = 4,
    val screenHorizontalPadding: Dp = 24.dp,
    val gridGutter: Dp = 8.dp,
    val minimumElementSpacing: Dp = 6.dp,
    val touchTargetMin: Dp = 48.dp,
    val borderWidth: Dp = 2.dp,
    val appBarHeight: Dp = 72.dp,
    val miniAppBarHeight: Dp = 32.dp,
    val appBarIconButtonSize: Dp = 42.dp,
    val maxPanoramaSections: Int = 5,
    val maxPivotPanels: Int = 7,
    val maxAppBarButtons: Int = 4,
    val maxContextMenuItems: Int = 5
)
