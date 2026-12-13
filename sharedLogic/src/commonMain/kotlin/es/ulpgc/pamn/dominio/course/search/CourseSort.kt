package es.ulpgc.pamn.dominio.course.search

// Por qué se ordenan los resultados de Buscar: por fecha de publicación o por valoraciones. `DATE` es el
// valor por defecto, como en el servidor.
//
// Las palabras de la API (`date` y `rating`) no están aquí: son cosa del adaptador HTTP.
enum class CourseSort { DATE, RATING }
