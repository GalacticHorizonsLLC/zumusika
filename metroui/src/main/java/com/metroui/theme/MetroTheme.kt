package com.metroui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode

val LocalMetroColors = staticCompositionLocalOf { MetroColorScheme.dark() }
val LocalMetroTypography = staticCompositionLocalOf { MetroTypography() }
val LocalMetroMetrics = staticCompositionLocalOf { MetroMetrics() }

/**
 * Suppresses Material ripple circles inside MetroUI so tactile feedback comes
 * cleanly from 3D tilt, color inversion, and motion choreography.
 */
private object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        object : Modifier.Node(), DrawModifierNode {
            override fun ContentDrawScope.draw() {
                drawContent()
            }
        }

    override fun hashCode(): Int = 17
    override fun equals(other: Any?): Boolean = other === this
}

object MetroTheme {
    const val VERSION: String = "v2.0.3"

    val colors: MetroColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalMetroColors.current

    val typography: MetroTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalMetroTypography.current

    val metrics: MetroMetrics
        @Composable
        @ReadOnlyComposable
        get() = LocalMetroMetrics.current
}

@Composable
fun MetroTheme(
    colorScheme: MetroColorScheme,
    typography: MetroTypography = MetroTypography(),
    metrics: MetroMetrics = MetroMetrics(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalMetroColors provides colorScheme,
        LocalMetroTypography provides typography,
        LocalMetroMetrics provides metrics,
        LocalIndication provides NoIndication,
        content = content
    )
}

@Composable
fun MetroTheme(
    polarity: MetroPolarity = MetroPolarity.Dark,
    accent: MetroAccent = MetroAccent.Cyan,
    typography: MetroTypography = MetroTypography(),
    metrics: MetroMetrics = MetroMetrics(),
    content: @Composable () -> Unit
) {
    val scheme = when (polarity) {
        MetroPolarity.Dark -> MetroColorScheme.dark(accent)
        MetroPolarity.Light -> MetroColorScheme.light(accent)
    }
    MetroTheme(colorScheme = scheme, typography = typography, metrics = metrics, content = content)
}

@Composable
fun MetroTheme(
    polarity: MetroPolarity = MetroPolarity.Dark,
    accentColor: Color,
    secondaryAccent: Color = accentColor,
    typography: MetroTypography = MetroTypography(),
    metrics: MetroMetrics = MetroMetrics(),
    content: @Composable () -> Unit
) {
    val scheme = when (polarity) {
        MetroPolarity.Dark -> MetroColorScheme.dark(
            accentColor = accentColor,
            secondaryAccent = secondaryAccent
        )
        MetroPolarity.Light -> MetroColorScheme.light(
            accentColor = accentColor,
            secondaryAccent = secondaryAccent
        )
    }
    MetroTheme(colorScheme = scheme, typography = typography, metrics = metrics, content = content)
}
