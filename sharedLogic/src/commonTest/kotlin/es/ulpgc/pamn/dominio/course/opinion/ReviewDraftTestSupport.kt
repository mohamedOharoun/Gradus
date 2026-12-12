package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.assertIs
import kotlin.time.Instant

// Ayudas compartidas por los tests del borrador de la hoja y del caso de uso de publicar.

internal fun rating(value: Double): StarRating = checkNotNull(StarRating.of(value))

internal fun opinionText(raw: String): OpinionText = assertIs<OpinionTextParse.Valid>(OpinionText.parse(raw)).text

internal fun ownOpinion(raw: String): OwnOpinion = OwnOpinion(
    text = opinionText(raw),
    createdAt = Instant.parse("2026-12-01T10:00:00Z"),
    updatedAt = Instant.parse("2026-12-02T10:00:00Z"),
)

// 😀 ocupa dos Char (un par sustituto) y un code point.
internal const val EMOJI = "😀"
