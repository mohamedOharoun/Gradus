package es.ulpgc.pamn.dominio.backend.application.opinion;

/**
 * Los parámetros del listado de opiniones tal como llegan, sin interpretar: cualquiera puede ser nulo. Como
 * en {@code SearchCoursesQuery}, es el caso de uso quien decide si son válidos.
 *
 * @param sort {@code sort}: {@code recent}, {@code highest} o {@code lowest}
 * @param page número de página desde 0, como texto
 * @param size resultados por página, como texto
 */
public record ListOpinionsQuery(String sort, String page, String size) {
}
