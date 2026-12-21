package es.ulpgc.pamn.dominio.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Comprueba que PrimaryButton mantiene sus 56 dp con texto corto y crece sin cortar textos largos con letra grande.
@RunWith(AndroidJUnit4::class)
class PrimaryButtonTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun short_text_with_normal_font_keeps_56dp_height() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
                GradusTheme {
                    PrimaryButton(text = "Entrar", onClick = {})
                }
            }
        }

        composeRule.onNodeWithText("Entrar").assertHeightIsEqualTo(56.dp)
    }

    @Test
    fun long_text_on_narrow_width_with_large_font_grows_without_clipping() {
        val label = "Inicia sesión para inscribirte"
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                GradusTheme {
                    Box(Modifier.width(320.dp)) {
                        PrimaryButton(text = label, onClick = {})
                    }
                }
            }
        }

        val buttonBounds = composeRule.onNodeWithText(label).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "El botón debe crecer por encima de 56 dp, midió ${buttonBounds.height}",
            buttonBounds.height > 56.dp,
        )

        val layouts = mutableListOf<TextLayoutResult>()
        val handled = composeRule.onNodeWithText(label, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(layouts) == true
        assertTrue("Debe obtener el TextLayoutResult del texto", handled && layouts.isNotEmpty())
        assertFalse("El texto no debe cortarse", layouts.first().hasVisualOverflow)
    }
}
