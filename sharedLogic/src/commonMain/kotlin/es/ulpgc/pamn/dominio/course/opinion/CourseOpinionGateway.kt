package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.ServerFieldError
import es.ulpgc.pamn.dominio.account.Session

// Puerto (arquitectura hexagonal): lo que la app necesita de las valoraciones y opiniones de un curso
// en el servidor, sin decir cómo se habla con él. Lo implementan HttpCourseOpinionGateway (Ktor) y
// FakeCourseOpinionGateway. Nunca lanza excepciones: cualquier fallo llega como un desenlace.
// Tres lecturas (las dos propias llevan la sesión) y tres escrituras (todas con la sesión).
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

    // Valora el curso (sustituye la nota anterior). Un 2xx es éxito aunque no se lea el cuerpo: lo enviado ya
    // está guardado, y el que llama vuelve a pedir el resumen si lo necesita.
    suspend fun rate(session: Session, courseId: String, stars: StarRating): RateOutcome

    // Publica o edita la opinión de texto (sustituye la anterior).
    suspend fun saveOpinion(session: Session, courseId: String, text: OpinionText): SaveOpinionOutcome

    // Borra la opinión de texto (las estrellas se quedan). Sin opinión previa también es éxito.
    suspend fun deleteOpinion(session: Session, courseId: String): DeleteOpinionOutcome

    // Borra la nota (la opinión de texto se queda). Sin nota previa también es éxito.
    suspend fun deleteRating(session: Session, courseId: String): DeleteRatingOutcome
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

sealed interface RateOutcome {
    // Cualquier 2xx: la nota está guardada. No lleva datos: no se lee la respuesta.
    data object Rated : RateOutcome

    // 400: el servidor rechaza algún campo (por ejemplo `stars` con INVALID_RATING).
    data class Rejected(val errors: List<ServerFieldError>) : RateOutcome

    // Cualquier 403 que no sea NOT_ENROLLED: el autor no puede valorar su propio curso.
    data object OwnCourse : RateOutcome

    // 403 con el código NOT_ENROLLED: el servidor aún no conoce la inscripción (puede ser cuestión de retraso).
    data object NotEnrolled : RateOutcome

    data object NotFound : RateOutcome

    data object SessionExpired : RateOutcome

    data object Unreachable : RateOutcome

    data object ServerFailure : RateOutcome
}

sealed interface SaveOpinionOutcome {
    // Cualquier 2xx: la opinión está guardada. No lleva datos: no se lee la respuesta.
    data object Saved : SaveOpinionOutcome

    // 400: el servidor rechaza algún campo (por ejemplo `comment` con INVALID_OPINION).
    data class Rejected(val errors: List<ServerFieldError>) : SaveOpinionOutcome

    // Cualquier 403 que no sea NOT_ENROLLED: el autor no puede opinar sobre su propio curso.
    data object OwnCourse : SaveOpinionOutcome

    // 403 con el código NOT_ENROLLED: el servidor aún no conoce la inscripción.
    data object NotEnrolled : SaveOpinionOutcome

    data object NotFound : SaveOpinionOutcome

    data object SessionExpired : SaveOpinionOutcome

    data object Unreachable : SaveOpinionOutcome

    data object ServerFailure : SaveOpinionOutcome
}

sealed interface DeleteOpinionOutcome {
    // Cualquier 2xx (el servidor responde 204 sin cuerpo, hubiera opinión o no).
    data object Deleted : DeleteOpinionOutcome

    // 404: solo para un curso que no existe.
    data object NotFound : DeleteOpinionOutcome

    data object SessionExpired : DeleteOpinionOutcome

    data object Unreachable : DeleteOpinionOutcome

    // Cualquier otra respuesta, incluidos un 400 o un 403: el backend no los devuelve en este DELETE.
    data object ServerFailure : DeleteOpinionOutcome
}

sealed interface DeleteRatingOutcome {
    // Cualquier 2xx (el servidor responde 204 sin cuerpo, hubiera nota o no).
    data object Deleted : DeleteRatingOutcome

    // 404: solo para un curso que no existe.
    data object NotFound : DeleteRatingOutcome

    data object SessionExpired : DeleteRatingOutcome

    data object Unreachable : DeleteRatingOutcome

    // Cualquier otra respuesta, incluidos un 400 o un 403: el backend no los devuelve en este DELETE.
    data object ServerFailure : DeleteRatingOutcome
}
