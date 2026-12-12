package es.ulpgc.pamn.dominio.course.opinion

import kotlin.time.Instant

// La opinión del propio usuario (GET /opinions/me). Distinta de CourseOpinion: no necesita autor
// (es él) ni nota (esta viene de ratings/me, que es independiente).
data class OwnOpinion(
    val text: OpinionText,
    val createdAt: Instant,
    val updatedAt: Instant,
)
