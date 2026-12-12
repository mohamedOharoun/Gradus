package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.Session

// Puerto (arquitectura hexagonal): lo que la app necesita de las valoraciones y opiniones de un curso
// en el servidor, sin decir cómo se habla con él. Lo implementan HttpCourseOpinionGateway (Ktor) y
// FakeCourseOpinionGateway. Nunca lanza excepciones: cualquier fallo llega como un desenlace.
// Aquí solo están las lecturas; las escrituras llegan en el paso 4 de docs/tareas/valoraciones-app.md.
interface CourseOpinionGateway {

    // Pública (sin sesión): el resumen de valoraciones y una página de opiniones con texto.
    // `page` empieza en 0; el tamaño de página lo decide el adaptador (OpinionPage.DEFAULT_SIZE).
    suspend fun opinions(
        courseId: String,
        sort: OpinionSort = OpinionSort.DEFAULT,
        page: Int = 0,
    ): OpinionsOutcome

    // La nota del usuario en este curso; `Found(null)` si todavía no ha valorado.
    suspend fun myRating(session: Session, courseId: String): MyRatingOutcome

    // La opinión del usuario en este curso; `Found(null)` si todavía no ha opinado.
    suspend fun myOpinion(session: Session, courseId: String): MyOpinionOutcome
}

sealed interface OpinionsOutcome {
    // 200: el resumen y la página, ya traducidos al modelo de la app.
    data class Found(val opinions: CourseOpinions) : OpinionsOutcome

    // 404: el curso no existe (o se ha borrado).
    data object NotFound : OpinionsOutcome

    // No se ha podido hablar con el servidor (sin red, apagado o tiempo agotado). Se puede reintentar.
    data object Unreachable : OpinionsOutcome

    // Cualquier otra respuesta (incluido un 400: la app solo manda parámetros válidos) o un cuerpo ilegible.
    data object ServerFailure : OpinionsOutcome
}

sealed interface MyRatingOutcome {
    // 200: la nota del usuario, o null si no ha valorado el curso.
    data class Found(val stars: StarRating?) : MyRatingOutcome

    data object NotFound : MyRatingOutcome

    // 401: la sesión ya no vale.
    data object SessionExpired : MyRatingOutcome

    data object Unreachable : MyRatingOutcome

    data object ServerFailure : MyRatingOutcome
}

sealed interface MyOpinionOutcome {
    // 200: la opinión del usuario, o null si no ha opinado en el curso.
    data class Found(val opinion: OwnOpinion?) : MyOpinionOutcome

    data object NotFound : MyOpinionOutcome

    data object SessionExpired : MyOpinionOutcome

    data object Unreachable : MyOpinionOutcome

    data object ServerFailure : MyOpinionOutcome
}
