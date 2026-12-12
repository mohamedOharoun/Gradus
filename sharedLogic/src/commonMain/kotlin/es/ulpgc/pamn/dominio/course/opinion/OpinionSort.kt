package es.ulpgc.pamn.dominio.course.opinion

// Orden de la lista de opiniones (D6). `apiName` es el valor del parámetro `sort` del servidor.
// La app solo envía el nombre, nunca lo lee de vuelta, así que no hay conversión inversa.
enum class OpinionSort(val apiName: String) {
    RECENT("recent"),
    HIGHEST("highest"),
    LOWEST("lowest"),
    ;

    companion object {
        val DEFAULT = RECENT
    }
}
