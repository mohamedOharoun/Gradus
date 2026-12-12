package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.Session

// Gateway falso, sin red: para previews, tests de los ViewModel y probar la app sin backend.
// Por defecto es un curso sin valoraciones ni opiniones (y el usuario no ha valorado ni opinado);
// cada lectura se puede cambiar con una lambda que decide la respuesta. Una página negativa da
// ServerFailure (el servidor real respondería 400) en vez de lanzar: el puerto no lanza excepciones.
//
// Las lambdas de myRating y myOpinion reciben solo el id del curso, no la sesión: el registro tampoco
// guarda la sesión (llevaría el token).
class FakeCourseOpinionGateway(
    private val opinionsAnswer: (courseId: String, sort: OpinionSort, page: Int) -> OpinionsOutcome =
        { _, _, page -> emptyOpinions(page) },
    private val myRatingAnswer: (courseId: String) -> MyRatingOutcome = { MyRatingOutcome.Found(null) },
    private val myOpinionAnswer: (courseId: String) -> MyOpinionOutcome = { MyOpinionOutcome.Found(null) },
) : CourseOpinionGateway {

    // Lo que le han pedido, en orden (para comprobarlo en los tests).
    val opinionRequests: List<OpinionsRequest> get() = opinionsLog.toList()
    val myRatingRequests: List<String> get() = myRatingLog.toList()
    val myOpinionRequests: List<String> get() = myOpinionLog.toList()
    private val opinionsLog = mutableListOf<OpinionsRequest>()
    private val myRatingLog = mutableListOf<String>()
    private val myOpinionLog = mutableListOf<String>()

    override suspend fun opinions(courseId: String, sort: OpinionSort, page: Int): OpinionsOutcome {
        opinionsLog += OpinionsRequest(courseId, sort, page)
        return opinionsAnswer(courseId, sort, page)
    }

    override suspend fun myRating(session: Session, courseId: String): MyRatingOutcome {
        myRatingLog += courseId
        return myRatingAnswer(courseId)
    }

    override suspend fun myOpinion(session: Session, courseId: String): MyOpinionOutcome {
        myOpinionLog += courseId
        return myOpinionAnswer(courseId)
    }
}

// Una petición de listado, tal como la recibió el gateway falso.
data class OpinionsRequest(val courseId: String, val sort: OpinionSort, val page: Int)

private fun emptyOpinions(page: Int): OpinionsOutcome =
    if (page < 0) {
        OpinionsOutcome.ServerFailure
    } else {
        val emptyPage = OpinionPage(items = emptyList(), page = page, size = OpinionPage.DEFAULT_SIZE, total = 0)
        OpinionsOutcome.Found(CourseOpinions(RatingSummary.EMPTY, emptyPage))
    }
