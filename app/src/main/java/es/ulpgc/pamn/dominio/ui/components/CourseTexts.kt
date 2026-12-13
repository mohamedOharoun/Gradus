package es.ulpgc.pamn.dominio.ui.components

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.CourseRating
import es.ulpgc.pamn.dominio.course.CourseSummary
import es.ulpgc.pamn.dominio.course.PublishedMonth
import es.ulpgc.pamn.dominio.course.publishedMonth
import es.ulpgc.pamn.dominio.ui.text.UiText
import es.ulpgc.pamn.dominio.ui.text.longMonth
import es.ulpgc.pamn.dominio.ui.text.shortMonth

// Los textos de la tarjeta de un curso (CourseCard), como funciones puras: sin Compose, para
// probarlas en el ordenador (CourseTextsTest) igual que SubmissionTexts.
// Desde docs/tareas/ajustes.md, paso 9a, devuelven UiText: cada idioma pone sus palabras en strings.xml.
// Título, autor y etiquetas los escribe la persona: van tal cual, sin traducir.

// Las etiquetas que caben en la tarjeta y cuántas se quedan fuera («+2»).
data class TagsPreview(val visible: List<String>, val hidden: Int)

// «1 módulo», «20 módulos» (un plural: cada idioma decide la forma).
fun moduleCountText(count: Int): UiText = UiText.plural(R.plurals.course_modules, count)

// «oct 2026».
fun PublishedMonth.shortLabel(): UiText = UiText.of(R.string.month_year_short, shortMonth(month), year)

// «octubre de 2026»: el mes entero, porque «oct 2026» se lee mal en voz alta (TalkBack).
fun PublishedMonth.spokenLabel(): UiText = UiText.of(R.string.month_year_long, longMonth(month), year)

// «publicado en octubre de 2026», para TalkBack.
fun PublishedMonth.publishedText(): UiText = UiText.of(R.string.course_published, spokenLabel())

// «20 módulos · oct 2026», o solo «20 módulos» si la fecha no se entiende. Lo comparte la ficha.
fun courseMetaText(moduleCount: Int, month: PublishedMonth?): UiText =
    month?.let { UiText.of(R.string.course_meta, moduleCountText(moduleCount), it.shortLabel()) }
        ?: moduleCountText(moduleCount)

fun CourseSummary.metaText(): UiText = courseMetaText(moduleCount, publishedMonth)

// «(3)»: reutiliza el recurso de la cabecera de la ficha para no duplicar «(%1$d)».
fun courseRatingCountText(count: Int): UiText = UiText.of(R.string.detail_header_rating_count, count)

// «Sin valoraciones · 20 módulos · oct 2026» (o sin mes si la fecha no se entiende).
fun CourseSummary.unratedMetaText(): UiText =
    UiText.of(R.string.course_meta, UiText.of(R.string.course_no_ratings), metaText())

// «· 20 módulos · oct 2026» (lo que va detrás de «★ 4,8 (3)» en la tarjeta).
fun CourseSummary.metaAfterRatingText(): UiText = UiText.of(R.string.course_meta_after_rating, metaText())

private fun CourseRating.spokenParts(): List<UiText> = when (val average = visibleAverage) {
    null -> listOf(UiText.of(R.string.course_no_ratings))
    else -> listOf(average.starsDescription(), ratingsCountText(count))
}

// Lo que lee TalkBack al enfocar la tarjeta: «Estructuras de datos, Inscrito, por Ana Ruiz, grafos,
// árboles, 4,8 de 5 estrellas, 3 valoraciones, 20 módulos, publicado en octubre de 2026» (sin
// «Inscrito» si no lo está, y «Sin valoraciones» en lugar de la nota si no tiene). Lee todas las
// etiquetas, también las que la tarjeta esconde tras el «+N», y nunca lee el símbolo ★.
fun CourseSummary.spokenText(enrolled: Boolean = false): UiText = joinedWithCommas(
    listOfNotNull(
        title,
        if (enrolled) UiText.of(R.string.course_enrolled) else null,
        UiText.of(R.string.detail_by_author, author.name),
    ) +
        tags +
        rating.spokenParts() +
        listOfNotNull(moduleCountText(moduleCount), publishedMonth?.publishedText()),
)

// Las primeras `max` etiquetas y cuántas sobran. El backend admite hasta 10 y las tarjetas
// tendrían alturas muy distintas.
fun CourseSummary.tagsPreview(max: Int = 3): TagsPreview =
    TagsPreview(visible = tags.take(max), hidden = (tags.size - max).coerceAtLeast(0))
