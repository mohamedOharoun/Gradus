package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.http.gradusHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData

// Ayuda común a los tests de HttpCourseOpinionGateway: un servidor falso (MockEngine) sin red.
// Para responder con JSON, `json(status, body)` está en account/http/MockServer.kt.
internal fun opinionGatewayAnswering(
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
) = HttpCourseOpinionGateway(gradusHttpClient(MockEngine(handler)), baseUrl = "http://test")
