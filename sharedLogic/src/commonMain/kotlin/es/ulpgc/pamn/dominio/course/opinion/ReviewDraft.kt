package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.model.Validation

// Borrador de la hoja «Valora el curso»: lo que había en el servidor (nota y opinión iniciales) y lo que el
// usuario lleva elegido (estrellas enteras de 1 a 5) y escrito (el texto en bruto, tal como está en el campo).
//
// Valor inmutable: se crea con `start` y cada `withX` devuelve otro borrador. El constructor es privado y no
// es una `data class` (su `copy` se saltaría el recorte de `withText`); equals, hashCode y toString se
// escriben a mano sobre los cuatro campos, como en StarRating.
//
// Decide qué publicar (`plan`, patrón Command) sin llamar a nadie; lo ejecuta SubmitCourseReview.
class ReviewDraft private constructor(
    val initialRating: StarRating?,
    val initialOpinion: OwnOpinion?,
    val selected: Int?,
    val text: String,
) {

    // Contador «69 / 500» (D8): code points del texto en bruto, con los espacios de los extremos. Como
    // `withText` recorta a 500 en bruto y `parse` valida el texto recortado (igual o más corto), nunca hay
    // TOO_LONG desde la hoja: contador, recorte y canPublish no se contradicen.
    val textLength: Int get() = Validation.lengthOf(text)

    // El error del texto recortado, salvo EMPTY: un texto vacío (o solo de espacios) es «sin opinión».
    val textError: OpinionTextError?
        get() = (OpinionText.parse(text) as? OpinionTextParse.Invalid)?.error?.takeUnless { it == OpinionTextError.EMPTY }

    val canPublish: Boolean get() = plan() != null

    // Lo que hay que enviar, o null si no se puede publicar: sin estrellas, con un texto no válido o sin cambios.
    fun plan(): ReviewPlan? {
        if (selected == null || textError != null) return null
        val rate = StarRating.fromWhole(selected)?.takeIf { selected != initialRating?.let { wholeStarsAbove(it) } }
        val opinion = opinionAction()
        return if (rate == null && opinion == OpinionAction.Keep) null else ReviewPlan(rate, opinion)
    }

    // Fuera de 1..5 se ignora (devuelve el mismo borrador).
    fun withStars(stars: Int): ReviewDraft =
        if (stars in WHOLE_STARS) copy(selected = stars) else this

    fun withText(raw: String): ReviewDraft = copy(text = OpinionText.clip(raw))

    // Tras un fallo parcial (nota guardada, opinión no): la nota elegida pasa a ser la inicial, así el siguiente
    // plan solo trae la opinión y el texto no se pierde. Sin estrellas elegidas, devuelve el mismo borrador.
    fun withSavedRating(): ReviewDraft =
        selected?.let { StarRating.fromWhole(it) }?.let { copy(initialRating = it) } ?: this

    // Tras quitar la valoración con un fallo parcial (opinión borrada, nota no): ya no hay opinión inicial ni
    // texto, así el siguiente plan no vuelve a guardar la opinión borrada. La nota y las estrellas no cambian.
    fun withDeletedOpinion(): ReviewDraft = copy(initialOpinion = null, text = "")

    // El texto se compara ya recortado: añadir espacios en los extremos no es un cambio.
    private fun opinionAction(): OpinionAction = when (val parsed = OpinionText.parse(text)) {
        is OpinionTextParse.Valid ->
            if (parsed.text == initialOpinion?.text) OpinionAction.Keep else OpinionAction.Save(parsed.text)
        is OpinionTextParse.Invalid ->
            if (parsed.error == OpinionTextError.EMPTY && initialOpinion != null) OpinionAction.Delete
            else OpinionAction.Keep
    }

    private fun copy(
        initialRating: StarRating? = this.initialRating,
        initialOpinion: OwnOpinion? = this.initialOpinion,
        selected: Int? = this.selected,
        text: String = this.text,
    ) = ReviewDraft(initialRating, initialOpinion, selected, text)

    override fun equals(other: Any?): Boolean =
        other is ReviewDraft &&
            other.initialRating == initialRating &&
            other.initialOpinion == initialOpinion &&
            other.selected == selected &&
            other.text == text

    override fun hashCode(): Int {
        var result = initialRating.hashCode()
        result = 31 * result + initialOpinion.hashCode()
        result = 31 * result + (selected ?: 0)
        result = 31 * result + text.hashCode()
        return result
    }

    override fun toString(): String =
        "ReviewDraft(initialRating=$initialRating, initialOpinion=$initialOpinion, selected=$selected, text=$text)"

    companion object {
        private val WHOLE_STARS = 1..5

        // `selected` = `preselected` (si está en 1..5) o, si no, la entera superior de la nota inicial (D2: con
        // 3,5 en el servidor se preselecciona 4). `text` = el de la opinión inicial, o vacío.
        fun start(initialRating: StarRating?, initialOpinion: OwnOpinion?, preselected: Int? = null): ReviewDraft =
            ReviewDraft(
                initialRating = initialRating,
                initialOpinion = initialOpinion,
                selected = preselected?.takeIf { it in WHOLE_STARS } ?: initialRating?.let { wholeStarsAbove(it) },
                text = initialOpinion?.text?.value.orEmpty(),
            )

        // La entera superior: 3,5 → 4; 4 → 4; 0,5 → 1. Publicar sin tocar las estrellas no sustituye 3,5 por 4.
        private fun wholeStarsAbove(rating: StarRating): Int = (rating.halves + 1) / 2
    }
}
