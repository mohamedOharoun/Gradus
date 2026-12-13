package es.ulpgc.pamn.dominio.course.search

import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.course.tag.TagSuggestionsOutcome

// En qué punto está el desplegable del campo «#». Cada estado lleva el fragmento del que habla: así una
// respuesta de otro texto no se puede confundir con la de ahora (patrón State, como SearchStatus).
sealed interface TagSearchStatus {
    // Nada que enseñar: sin texto, o texto que todavía no se ha pedido.
    data object Idle : TagSearchStatus

    // Esperando las sugerencias del fragmento (fila con progreso).
    data class Loading(val fragment: String) : TagSearchStatus

    data class Loaded(val fragment: String, val tags: List<TagOption>) : TagSearchStatus

    // Falló: se enseña el error con «Reintentar».
    data class Failed(val fragment: String) : TagSearchStatus
}

// El campo «#» de la hoja de filtros (D4 de mejora-busqueda-filtros.md): el texto que se teclea y lo que
// se sabe de las sugerencias. Valor inmutable: cada función devuelve otro (o el mismo si no toca).
// No pide nada ni espera: el ViewModel decide cuándo pedir (tras 300 ms), lee `pending`, llama a
// `CourseTagGateway.suggestTags` y devuelve la respuesta con `receive` (o lo cancela con `cancel`).
data class TagSearch(val text: String = "", val status: TagSearchStatus = TagSearchStatus.Idle) {

    // Lo que se manda al servidor: el texto sin «#», sin espacios de sobra y en minúsculas.
    val fragment: String get() = text.tagKey()

    // La petición que espera respuesta, o null si no se espera ninguna.
    val pending: String? get() = (status as? TagSearchStatus.Loading)?.fragment

    // ¿Hay que pedir? Sí si hay fragmento y el estado no es de ese fragmento. Un fallo del mismo
    // fragmento no se reintenta solo: para eso está «Reintentar».
    val searchNeeded: Boolean get() = fragment.isNotEmpty() && statusFragment != fragment

    private val statusFragment: String?
        get() = when (status) {
            TagSearchStatus.Idle -> null
            is TagSearchStatus.Loading -> status.fragment
            is TagSearchStatus.Loaded -> status.fragment
            is TagSearchStatus.Failed -> status.fragment
        }

    // Al escribir se conserva el estado: se sigue viendo la última lista hasta que llegue la nueva.
    // Si el fragmento se queda vacío no hay nada que sugerir (y una respuesta en camino ya no vale).
    fun withText(text: String): TagSearch {
        val written = copy(text = text)
        return if (written.fragment.isEmpty()) written.copy(status = TagSearchStatus.Idle) else written
    }

    // Empieza a pedir el fragmento. La petición que hay que lanzar es `pending`.
    fun start(): TagSearch =
        if (fragment.isEmpty()) this else copy(status = TagSearchStatus.Loading(fragment))

    // Solo vale la respuesta del fragmento que se está pidiendo; otra (tardía, o sin nada pendiente) se
    // ignora. Si se vuelve al mismo fragmento antes de que llegue, su respuesta sirve: son datos de ese texto.
    // Si se ha escrito más mientras tanto («dat» → «datos»), también se acepta: se sigue viendo la última
    // lista con su fragmento y `searchNeeded` pide el nuevo; un fallo del texto viejo no impide pedirlo.
    fun receive(fragment: String, outcome: TagSuggestionsOutcome): TagSearch {
        if (status != TagSearchStatus.Loading(fragment)) return this
        return when (outcome) {
            is TagSuggestionsOutcome.Found -> copy(status = TagSearchStatus.Loaded(fragment, outcome.tags))
            TagSuggestionsOutcome.Unreachable, TagSuggestionsOutcome.ServerFailure ->
                copy(status = TagSearchStatus.Failed(fragment))
        }
    }

    // «Reintentar»: solo desde un fallo, y del fragmento que falló.
    fun retry(): TagSearch =
        (status as? TagSearchStatus.Failed)?.let { copy(status = TagSearchStatus.Loading(it.fragment)) } ?: this

    // El ViewModel ha cancelado la petición de ese fragmento. Una a medias ya no va a terminar: vuelve a
    // «nada pedido» (`Idle`), así `searchNeeded` la pide otra vez y el estado no se queda cargando para
    // siempre. Solo si es la que se está pidiendo: cancelar la vieja cuando la nueva ya ha empezado no
    // borra la carga de la nueva. Una lista terminada o un fallo se conservan (como `cancelPreview`).
    fun cancel(fragment: String): TagSearch =
        if (status == TagSearchStatus.Loading(fragment)) copy(status = TagSearchStatus.Idle) else this

    fun cleared(): TagSearch = TagSearch()
}
