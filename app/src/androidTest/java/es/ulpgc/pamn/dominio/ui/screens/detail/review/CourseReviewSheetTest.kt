package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// La hoja «Valora el curso» con ventana modal: el cierre bloqueado mientras se publica y la accesibilidad de las
// estrellas. Se ejecuta en el emulador: ./gradlew :app:connectedDebugAndroidTest
//
// `open` es estado de Compose que el test cambia DESPUÉS de componer (de «no enviando» a «enviando»): es el caso
// que fallaba si `confirmValueChange` guardaba el primer valor de `sending`. Cada bloqueo tiene su control (sin
// envío, el mismo gesto sí cierra) para que no pase en vacío.
@RunWith(AndroidJUnit4::class)
class CourseReviewSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private companion object {
        const val COURSE_TITLE = "Teoría de grafos para principiantes"
        const val SHEET_TITLE = "Valora el curso"
    }

    private var open by mutableStateOf(
        CourseReviewSheetState.Open(ReviewDraft.start(null, null, preselected = 4).withText("Muy claro")),
    )
    private val cancels = AtomicInteger()

    private fun show() = composeRule.setContentInSpanish {
        GradusTheme {
            CourseReviewSheet(
                courseTitle = COURSE_TITLE,
                open = open,
                actions = CourseReviewSheetActions.Empty.copy(onCancel = { cancels.incrementAndGet() }),
            )
        }
    }

    // Toque en el fondo oscuro: un punto bien por encima del título, que está arriba de la hoja. Las coordenadas
    // son relativas al título; el fondo ocupa toda la ventana, así que cae dentro.
    private fun tapOutside() = composeRule.onNodeWithText(SHEET_TITLE).performTouchInput {
        click(Offset(centerX, centerY - 700f))
    }

    private fun startSending() {
        composeRule.runOnIdle { open = open.copy(sending = true) }
        composeRule.waitForIdle()
    }

    private fun swipeSheetDown() = composeRule.onNodeWithText(SHEET_TITLE).performTouchInput {
        swipeDown(startY = centerY, endY = centerY + 1500f, durationMillis = 400)
    }

    // Cancelar, gesto o atrás avisan una vez, cuando acaba la animación de bajada.
    private fun waitForCancel() = composeRule.waitUntil(timeoutMillis = 5_000) { cancels.get() == 1 }

    // --- Cierre ---

    @Test
    fun swiping_down_closes_the_sheet_when_not_sending() {
        show()

        swipeSheetDown()

        waitForCancel()
    }

    @Test
    fun swiping_down_does_not_close_the_sheet_while_sending() {
        show()
        startSending()

        swipeSheetDown()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
        assertEquals(0, cancels.get())
    }

    @Test
    fun tapping_outside_closes_the_sheet_when_not_sending() {
        show()

        tapOutside()

        waitForCancel()
    }

    @Test
    fun tapping_outside_does_not_close_the_sheet_while_sending() {
        show()
        startSending()

        tapOutside()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
        assertEquals(0, cancels.get())
    }

    @Test
    fun back_closes_the_sheet_when_not_sending() {
        show()

        Espresso.pressBack()

        waitForCancel()
    }

    @Test
    fun back_does_not_close_the_sheet_while_sending() {
        show()
        startSending()

        Espresso.pressBack()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
        assertEquals(0, cancels.get())
    }

    @Test
    fun cancel_closes_the_sheet_when_not_sending() {
        show()

        composeRule.onNodeWithText("Cancelar").performClick()

        waitForCancel()
    }

    @Test
    fun cancel_is_disabled_while_sending() {
        show()
        startSending()

        composeRule.onNodeWithText("Cancelar").assertIsNotEnabled()
    }

    @Test
    fun the_sheet_can_be_closed_again_if_the_publication_fails() {
        show()
        startSending()
        composeRule.runOnIdle { open = open.copy(sending = false) }
        composeRule.waitForIdle()

        swipeSheetDown()

        waitForCancel()
    }

    // --- Publicar ---

    @Test
    fun publish_is_replaced_by_a_progress_indicator_while_sending() {
        show()
        startSending()

        composeRule.onNodeWithContentDescription("Publicando…").assertIsDisplayed()
    }

    // --- Eliminar valoración ---

    // Con nota guardada (como al pulsar «Editar»): `removing` va junto a `sending` mientras se elimina.
    private fun withSavedRating(sending: Boolean = false, removing: Boolean = false) {
        composeRule.runOnIdle {
            open = open.copy(
                draft = ReviewDraft.start(StarRating.fromWhole(4), initialOpinion = null, preselected = null),
                sending = sending,
                removing = removing,
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun remove_is_hidden_on_a_first_rating() {
        show()

        composeRule.onNodeWithText("Eliminar valoración").assertDoesNotExist()
    }

    @Test
    fun remove_is_shown_and_enabled_with_a_saved_rating() {
        show()
        withSavedRating()

        composeRule.onNodeWithText("Eliminar valoración").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun remove_is_disabled_while_publishing() {
        show()
        withSavedRating(sending = true)

        composeRule.onNodeWithText("Eliminar valoración").assertIsNotEnabled()
    }

    // Un solo indicador: el de Eliminar. Publicar sigue deshabilitado pero con su texto y sin «Publicando…».
    @Test
    fun while_removing_only_the_remove_button_shows_an_indicator() {
        show()
        withSavedRating(sending = true, removing = true)

        composeRule.onNodeWithContentDescription("Eliminando…").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Publicando…").assertDoesNotExist()
        composeRule.onNodeWithText("Publicar").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithText("Cancelar").assertIsNotEnabled()
    }

    @Test
    fun while_publishing_the_remove_button_shows_no_indicator() {
        show()
        withSavedRating(sending = true)

        composeRule.onNodeWithContentDescription("Publicando…").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Eliminando…").assertDoesNotExist()
    }

    @Test
    fun publish_is_enabled_with_a_rating_and_disabled_without_one() {
        show()
        composeRule.onNodeWithText("Publicar").assertIsEnabled()

        composeRule.runOnIdle { open = CourseReviewSheetState.Open(ReviewDraft.start(null, null, null)) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Publicar").assertIsNotEnabled()
    }

    // --- Campo de opinión ---

    // Con `contentDescription` en un campo editable, TalkBack puede leer la descripción en lugar de lo escrito.
    @Test
    fun the_opinion_field_exposes_its_text_and_has_no_content_description() {
        show()

        composeRule.onNode(hasSetTextAction()).assertTextContains("Muy claro")
        composeRule.onNode(hasSetTextAction())
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    // Vacío, el campo tiene nombre (el placeholder «Tu opinión» se fusiona con él); con texto, el placeholder
    // desaparece y el campo solo expone lo escrito.
    @Test
    fun the_empty_opinion_field_is_named_and_the_written_text_is_not_covered() {
        open = CourseReviewSheetState.Open(ReviewDraft.start(null, null, preselected = 4))
        show()

        composeRule.onNode(hasSetTextAction().and(hasText("Tu opinión"))).assertExists()

        composeRule.runOnIdle { open = open.copy(draft = open.draft.withText("Muy claro")) }
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction().and(hasText("Tu opinión"))).assertDoesNotExist()
        composeRule.onNode(hasSetTextAction()).assertTextContains("Muy claro")
    }

    // El contador no se fusiona con el campo: se lee aparte, con su propia descripción.
    @Test
    fun the_counter_is_announced_on_its_own_node() {
        show()

        composeRule.onNodeWithContentDescription("Has escrito 9 caracteres de 500").assertIsDisplayed()
    }

    // --- Estrellas, etiqueta y contador ---

    @Test
    fun the_chosen_star_is_announced_as_selected_and_the_others_are_not() {
        show()

        composeRule.onNodeWithContentDescription("4 estrellas").assertIsSelected()
        composeRule.onNodeWithContentDescription("3 estrellas").assertIsNotSelected()
        composeRule.onNodeWithContentDescription("1 estrella").assertIsNotSelected()
    }

    @Test
    fun every_star_has_a_touch_target_of_at_least_48dp() {
        show()

        (1..5).forEach { stars ->
            val description = if (stars == 1) "1 estrella" else "$stars estrellas"
            composeRule.onNodeWithContentDescription(description)
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun the_label_and_the_counter_follow_the_draft() {
        show()

        composeRule.onNodeWithText("Bueno").assertIsDisplayed()
        composeRule.onNodeWithText("9 / 500").assertIsDisplayed()
    }

    @Test
    fun without_a_rating_the_label_is_replaced_by_the_hint() {
        show()
        composeRule.runOnIdle { open = CourseReviewSheetState.Open(ReviewDraft.start(null, null, null)) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Elige una nota").assertIsDisplayed()
    }
}
