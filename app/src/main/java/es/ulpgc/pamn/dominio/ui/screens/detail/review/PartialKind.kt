package es.ulpgc.pamn.dominio.ui.screens.detail.review

// Qué quedó a medias cuando un envío de la hoja falló a la mitad. Gana el último parcial.
enum class PartialKind {
    // Publicar: la nota se guardó y la opinión no.
    RATING_SAVED,

    // Eliminar: la opinión se borró y la nota no.
    OPINION_DELETED,
}
