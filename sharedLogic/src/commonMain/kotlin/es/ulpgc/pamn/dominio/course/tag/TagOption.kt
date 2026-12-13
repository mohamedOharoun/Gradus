package es.ulpgc.pamn.dominio.course.tag

// Una etiqueta existente en el catálogo que se puede sugerir en el filtro «#».
// `name` es la forma normalizada del servidor (minúsculas, con tildes); `courseCount`, cuántos cursos la tienen.
data class TagOption(val name: String, val courseCount: Int)
