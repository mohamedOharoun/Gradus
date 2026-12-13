package es.ulpgc.pamn.dominio.course.opinion

// Al juntar páginas de opiniones: las de `incoming` cuyo autor todavía no está en `shown`, en su orden.
//
// Hay una opinión por autor y curso, así que `authorId` identifica la opinión. La paginación es por
// posición: si alguien publica entre dos peticiones, una opinión puede volver a llegar en la página
// siguiente. Se queda la que ya se enseñaba y se descarta la repetida (también si el autor se repite
// dentro de `incoming`: se queda la primera). `total` no se corrige: es el del servidor.
fun newOpinions(shown: List<CourseOpinion>, incoming: List<CourseOpinion>): List<CourseOpinion> {
    val known = shown.mapTo(mutableSetOf()) { it.authorId }
    // `add` devuelve false si el autor ya estaba.
    return incoming.filter { known.add(it.authorId) }
}
