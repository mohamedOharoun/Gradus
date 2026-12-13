package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.Session

// Gateway falso, sin red: para previews, tests de los ViewModel y probar la app sin backend.
// Por defecto es un curso sin valoraciones ni opiniones (y el usuario no ha valorado ni opinado) y todas las
// escrituras tienen éxito; cada respuesta se puede cambiar con una lambda que decide el desenlace. Una página negativa da
// ServerFailure (el servidor real respondería 400) en vez de lanzar: el puerto no lanza excepciones.
//
// Las lambdas de las lecturas propias y de las escrituras no reciben la sesión, solo el id del curso (y la
// nota o el texto): el registro tampoco la guarda (llevaría el token).
class FakeCourseOpinionGateway(
    private val opinionsAnswer: (courseId: String, sort: OpinionSort, page: Int) -> OpinionsOutcome =
        { _, _, page -> emptyOpinions(page) },
    private val myRatingAnswer: (courseId: String) -> MyRatingOutcome = { MyRatingOutcome.Found(null) },
    private val myOpinionAnswer: (courseId: String) -> MyOpinionOutcome = { MyOpinionOutcome.Found(null) },
    private val rateAnswer: (courseId: String, stars: StarRating) -> RateOutcome = { _, _ -> RateOutcome.Rated },
    private val saveOpinionAnswer: (courseId: String, text: OpinionText) -> SaveOpinionOutcome =
        { _, _ -> SaveOpinionOutcome.Saved },
    private val deleteOpinionAnswer: (courseId: String) -> DeleteOpinionOutcome = { DeleteOpinionOutcome.Deleted },
    private val deleteRatingAnswer: (courseId: String) -> DeleteRatingOutcome = { DeleteRatingOutcome.Deleted },
) : CourseOpinionGateway {

    // Lo que le han pedido, en orden (para comprobarlo en los tests).
    val opinionRequests: List<OpinionsRequest> get() = opinionsLog.toList()
    val myRatingRequests: List<String> get() = myRatingLog.toList()
    val myOpinionRequests: List<String> get() = myOpinionLog.toList()
    val rateRequests: List<RatedRequest> get() = rateLog.toList()
    val saveOpinionRequests: List<SavedOpinionRequest> get() = saveOpinionLog.toList()
    val deleteOpinionRequests: List<String> get() = deleteOpinionLog.toList()
    val deleteRatingRequests: List<String> get() = deleteRatingLog.toList()
    private val opinionsLog = mutableListOf<OpinionsRequest>()
    private val myRatingLog = mutableListOf<String>()
    private val myOpinionLog = mutableListOf<String>()
    private val rateLog = mutableListOf<RatedRequest>()
    private val saveOpinionLog = mutableListOf<SavedOpinionRequest>()
    private val deleteOpinionLog = mutableListOf<String>()
    private val deleteRatingLog = mutableListOf<String>()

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

    override suspend fun rate(session: Session, courseId: String, stars: StarRating): RateOutcome {
        rateLog += RatedRequest(courseId, stars)
        return rateAnswer(courseId, stars)
    }

    override suspend fun saveOpinion(session: Session, courseId: String, text: OpinionText): SaveOpinionOutcome {
        saveOpinionLog += SavedOpinionRequest(courseId, text)
        return saveOpinionAnswer(courseId, text)
    }

    override suspend fun deleteOpinion(session: Session, courseId: String): DeleteOpinionOutcome {
        deleteOpinionLog += courseId
        return deleteOpinionAnswer(courseId)
    }

    override suspend fun deleteRating(session: Session, courseId: String): DeleteRatingOutcome {
        deleteRatingLog += courseId
        return deleteRatingAnswer(courseId)
    }
}

// Una petición de listado, tal como la recibió el gateway falso.
data class OpinionsRequest(val courseId: String, val sort: OpinionSort, val page: Int)

// Una petición de valorar y una de opinar, tal como las recibió el gateway falso (sin la sesión).
data class RatedRequest(val courseId: String, val stars: StarRating)

data class SavedOpinionRequest(val courseId: String, val text: OpinionText)

private fun emptyOpinions(page: Int): OpinionsOutcome =
    if (page < 0) {
        OpinionsOutcome.ServerFailure
    } else {
        val emptyPage = OpinionPage(items = emptyList(), page = page, size = OpinionPage.DEFAULT_SIZE, total = 0)
        OpinionsOutcome.Found(CourseOpinions(RatingSummary.EMPTY, emptyPage))
    }
