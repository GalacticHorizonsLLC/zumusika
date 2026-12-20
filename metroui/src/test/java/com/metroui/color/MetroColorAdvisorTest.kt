package com.metroui.color

import androidx.compose.ui.graphics.Color
import com.metroui.theme.MetroAccent
import com.metroui.theme.MetroPolarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroColorAdvisorTest {

    @Test
    fun catalogHasAll159ColorsAnd348Recipes() {
        assertEquals(159, SanzoWadaCatalog.colors.size)
        assertEquals(348, SanzoWadaCatalog.combinations.size)
        assertEquals(120, SanzoWadaCatalog.combinations.count { it.type == SanzoCombinationType.Duo })
        assertEquals(120, SanzoWadaCatalog.combinations.count { it.type == SanzoCombinationType.Trio })
        assertEquals(108, SanzoWadaCatalog.combinations.count { it.type == SanzoCombinationType.Quartet })
    }

    @Test
    fun blueShadePairingReturnsAnchorRecipesAndPartners() {
        val report = MetroColorAdvisor.suggestPairings(MetroAccent.Cyan.color)
        assertTrue(report.recipes.isNotEmpty())
        assertTrue(report.rankedPartners.isNotEmpty())
        assertTrue(report.anchor.deltaE >= 0f)
    }

    @Test
    fun recipeThemeCanColorizeWholeUiOrKeepStandardCanvas() {
        val trio = SanzoWadaCatalog.combinations.first { it.type == SanzoCombinationType.Trio }

        val standardTheme = MetroColorAdvisor.buildRecipeTheme(
            recipe = trio,
            useRecipeBackground = false,
            polarity = MetroPolarity.Dark
        )
        assertFalse(standardTheme.colorScheme.isRecipeCanvas)
        assertEquals(Color.Black, standardTheme.colorScheme.background)

        val canvasTheme = MetroColorAdvisor.buildRecipeTheme(
            recipe = trio,
            useRecipeBackground = true,
            polarity = MetroPolarity.Dark
        )
        assertTrue(canvasTheme.colorScheme.isRecipeCanvas)
        assertNotEquals(Color.Black, canvasTheme.colorScheme.background)
        assertTrue(
            MetroColorAdvisor.contrastRatio(
                canvasTheme.colorScheme.foreground,
                canvasTheme.colorScheme.background
            ) >= 4.5f
        )
    }
}
