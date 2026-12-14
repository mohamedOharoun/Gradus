package es.ulpgc.pamn.dominio.backend.application.course;

import java.util.List;

/**
 * Los parámetros de la búsqueda tal como llegan (§4.5), sin interpretar: cualquiera puede ser nulo. Como
 * en {@code RegisterUserCommand}, es el caso de uso quien decide si son válidos.
 *
 * @param text      {@code q}
 * @param tags      {@code tag}, que puede repetirse
 * @param language  {@code language}: código de idioma exacto
 * @param author    {@code author}: parte del nombre del autor
 * @param published {@code published}: {@code month}, {@code year}, o nada para «cualquiera»
 * @param sort      {@code sort}: {@code date} o {@code rating}; si falta o está en blanco, {@code date}
 * @param dir       {@code dir}: {@code desc} o {@code asc}; si falta o está en blanco, {@code desc}
 * @param page      número de página desde 0, como texto
 * @param size      resultados por página, como texto
 */
public record SearchCoursesQuery(String text, List<String> tags, String language, String author, String published,
                                 String sort, String dir, String page, String size) {
}
