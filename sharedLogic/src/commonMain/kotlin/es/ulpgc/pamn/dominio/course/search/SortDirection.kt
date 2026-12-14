package es.ulpgc.pamn.dominio.course.search

// En qué sentido se ordena: `DESC` (↓, lo más reciente o mejor valorado primero) es el valor por defecto.
//
// Las palabras de la API (`desc` y `asc`) no están aquí: son cosa del adaptador HTTP.
enum class SortDirection {
    DESC,
    ASC;

    fun reversed(): SortDirection = when (this) {
        DESC -> ASC
        ASC -> DESC
    }
}
