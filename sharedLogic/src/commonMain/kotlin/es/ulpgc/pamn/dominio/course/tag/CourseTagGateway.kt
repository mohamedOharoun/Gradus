package es.ulpgc.pamn.dominio.course.tag

// Puerto (arquitectura hexagonal): lo que la app necesita para sugerir etiquetas del catálogo, sin
// decir cómo se habla con el servidor. Está separado de CourseGateway (segregación de interfaces):
// quien solo sugiere etiquetas no depende de buscar ni de descargar cursos.
// Lo implementan HttpCourseTagGateway (Ktor) y FakeCourseTagGateway.
// Nunca lanza excepciones: cualquier fallo llega como un desenlace.
interface CourseTagGateway {

    // Etiquetas cuyo nombre contiene `query` (subcadena literal), las más usadas primero y como mucho
    // las que fije el servidor. Un texto en blanco pide las más frecuentes.
    suspend fun suggestTags(query: String): TagSuggestionsOutcome
}

sealed interface TagSuggestionsOutcome {
    // 200: las etiquetas, en el orden del servidor (puede estar vacía).
    data class Found(val tags: List<TagOption>) : TagSuggestionsOutcome

    // No se ha podido hablar con el servidor (sin red, apagado o tiempo agotado). Se puede reintentar.
    data object Unreachable : TagSuggestionsOutcome

    // El servidor ha respondido algo inesperado (4xx, 5xx o un cuerpo que no se entiende).
    data object ServerFailure : TagSuggestionsOutcome
}
