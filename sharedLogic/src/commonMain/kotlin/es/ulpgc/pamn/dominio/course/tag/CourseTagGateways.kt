package es.ulpgc.pamn.dominio.course.tag

import es.ulpgc.pamn.dominio.account.http.gradusHttpClient
import es.ulpgc.pamn.dominio.course.tag.http.HttpCourseTagGateway

// Factory methods: la única forma de obtener un CourseTagGateway real desde fuera de sharedLogic.
// Quien lo usa recibe la interfaz, nunca la clase concreta (como CourseGateways).
object CourseTagGateways {

    fun http(baseUrl: String): CourseTagGateway = HttpCourseTagGateway(gradusHttpClient(), baseUrl)
}
