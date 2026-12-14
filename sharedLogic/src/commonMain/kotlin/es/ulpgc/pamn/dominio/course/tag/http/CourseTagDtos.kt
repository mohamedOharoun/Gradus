package es.ulpgc.pamn.dominio.course.tag.http

import es.ulpgc.pamn.dominio.course.http.courseJson
import es.ulpgc.pamn.dominio.course.tag.TagOption
import kotlinx.serialization.Serializable

// Como lo devuelve CourseTagListResponse.java (backend/docs/api-cursos.md, «Etiquetas»).
@Serializable
internal data class CourseTagListDto(val tags: List<CourseTagDto>)

@Serializable
internal data class CourseTagDto(val name: String, val courseCount: Int)

// Mapper: DTO (forma del JSON) → modelo de la app.
internal fun CourseTagDto.toTagOption() = TagOption(name = name, courseCount = courseCount)

// Lee la respuesta de GET /api/courses/tags; null si no tiene la forma esperada (JSON mal formado o
// sin `name` o `courseCount`: SerializationException hereda de IllegalArgumentException).
internal fun decodeTagList(body: String): List<TagOption>? = try {
    courseJson.decodeFromString<CourseTagListDto>(body).tags.map { it.toTagOption() }
} catch (_: IllegalArgumentException) {
    null
}
