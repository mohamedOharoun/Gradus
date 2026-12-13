package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.http.gradusHttpClient
import es.ulpgc.pamn.dominio.course.opinion.http.HttpCourseOpinionGateway

// Factory methods: la única forma de obtener un CourseOpinionGateway real desde fuera de sharedLogic.
// Quien lo usa recibe la interfaz, nunca la clase concreta (como CourseGateways).
object CourseOpinionGateways {

    fun http(baseUrl: String): CourseOpinionGateway = HttpCourseOpinionGateway(gradusHttpClient(), baseUrl)
}
