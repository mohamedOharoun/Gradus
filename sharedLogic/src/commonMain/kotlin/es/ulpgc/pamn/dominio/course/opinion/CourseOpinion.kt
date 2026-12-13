package es.ulpgc.pamn.dominio.course.opinion

import kotlin.time.Instant

// Una opinión de la lista: quién la escribió, su nota (puede faltar) y su texto. Las opiniones de la
// lista siempre tienen texto (D4). Los ids son los del servidor (UUID) y no se validan aquí.
// La fecha que se enseña es `updatedAt` (D8); `createdAt` queda para cuando haga falta.
data class CourseOpinion(
    val authorId: String,
    val authorName: String,
    val stars: StarRating?,
    val text: OpinionText,
    val createdAt: Instant,
    val updatedAt: Instant,
)
