package es.ulpgc.pamn.dominio.backend.web.course;

import es.ulpgc.pamn.dominio.backend.domain.course.TagCount;

import java.util.List;

/**
 * {@code {"tags": [{"name": "grafos", "courseCount": 3}]}}: las etiquetas sugeridas en el orden del caso de
 * uso. Se envuelve en un objeto para poder añadir campos sin romper la app; el dominio no se serializa directo.
 */
public record CourseTagListResponse(List<Tag> tags) {

    public CourseTagListResponse {
        tags = List.copyOf(tags);
    }

    public static CourseTagListResponse from(List<TagCount> counts) {
        return new CourseTagListResponse(counts.stream().map(Tag::from).toList());
    }

    /** Una etiqueta (forma normalizada) y en cuántos cursos está. */
    public record Tag(String name, int courseCount) {

        static Tag from(TagCount count) {
            return new Tag(count.name(), count.courseCount());
        }
    }
}
