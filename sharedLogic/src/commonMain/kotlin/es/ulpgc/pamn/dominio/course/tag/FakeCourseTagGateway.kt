package es.ulpgc.pamn.dominio.course.tag

import es.ulpgc.pamn.dominio.course.search.searchKey

// Gateway falso, sin red: para tests, previews y probar la app sin backend (doble de test).
// Por defecto imita al servidor sobre `tags`; también se le puede decir qué responder.
class FakeCourseTagGateway(
    private val tags: List<TagOption> = emptyList(),
    private val answer: (query: String) -> TagSuggestionsOutcome = { query -> suggestionsIn(tags, query) },
) : CourseTagGateway {

    // Lo que le han pedido, tal cual y en orden (para comprobarlo en los tests).
    val requests: List<String> get() = received.toList()
    private val received = mutableListOf<String>()

    override suspend fun suggestTags(query: String): TagSuggestionsOutcome {
        received += query
        return answer(query)
    }
}

// El límite fijo del servidor (no hay parámetro para cambiarlo).
private const val SERVER_LIMIT = 10

// Como el servidor: subcadena literal sobre el texto recortado y en minúsculas (un texto en blanco lo
// acepta todo), más cursos primero y, a igualdad, por `compareTo`. Compara unidades UTF-16, igual que
// el punto de código (COLLATE "C") salvo en caracteres fuera del plano básico, como los emojis.
// Se supone que los `name` de `tags` ya vienen normalizados (minúsculas), como los devuelve el servidor:
// solo se normaliza el texto buscado, no los nombres.
private fun suggestionsIn(tags: List<TagOption>, query: String): TagSuggestionsOutcome {
    val key = query.searchKey()
    return TagSuggestionsOutcome.Found(
        tags.filter { it.name.contains(key) }
            .sortedWith(compareByDescending<TagOption> { it.courseCount }.thenBy { it.name })
            .take(SERVER_LIMIT),
    )
}
