package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.model.Validation

// Texto de una opinión ya validado: sin espacios en los extremos, de 1 a 500 code points y sin U+0000.
// Son las mismas reglas que valida el backend; la longitud se cuenta en code points (un emoji es uno),
// con `Validation.lengthOf`.
//
// Como `StarRating`, solo se obtiene por factoría (`parse`), así que un `OpinionText` siempre es válido.
// La igualdad es la del texto: dos opiniones recortadas iguales son iguales.
class OpinionText private constructor(val value: String) {

    val codePointLength: Int get() = Validation.lengthOf(value)

    override fun equals(other: Any?): Boolean = other is OpinionText && other.value == value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = "OpinionText($value)"

    companion object {
        const val MAX_LENGTH = 500

        private const val NULL_CHAR = '\u0000'

        // Recorta los extremos con `trim()` (espacios, tabuladores, saltos de línea y espacio duro) y
        // valida el resultado. El carácter nulo no es un espacio: no desaparece al recortar, se rechaza.
        // Orden de las comprobaciones, el mismo que el backend (OpinionComment.java): vacío, demasiado
        // largo, carácter nulo.
        fun parse(raw: String): OpinionTextParse {
            val trimmed = raw.trim()
            return when {
                trimmed.isEmpty() -> OpinionTextParse.Invalid(OpinionTextError.EMPTY)
                Validation.lengthOf(trimmed) > MAX_LENGTH ->
                    OpinionTextParse.Invalid(OpinionTextError.TOO_LONG)
                NULL_CHAR in trimmed -> OpinionTextParse.Invalid(OpinionTextError.FORBIDDEN_CHARACTER)
                else -> OpinionTextParse.Valid(OpinionText(trimmed))
            }
        }

        // Para el campo de la hoja mientras se escribe (D8): corta a 500 code points sin partir un par
        // sustituto (un emoji se queda entero o se va entero). Cuenta el texto en bruto, con los espacios
        // de los extremos, y no recorta nada más.
        fun clip(raw: String): String {
            var codePoints = 0
            for (index in raw.indices) {
                // Un Char que no es sustituto bajo abre un code point nuevo (lo mismo que `lengthOf`).
                if (!raw[index].isLowSurrogate()) {
                    codePoints++
                    if (codePoints > MAX_LENGTH) return raw.substring(0, index)
                }
            }
            return raw
        }
    }
}

// Resultado de `OpinionText.parse`: o un texto válido o el motivo, sin excepciones.
sealed interface OpinionTextParse {
    data class Valid(val text: OpinionText) : OpinionTextParse
    data class Invalid(val error: OpinionTextError) : OpinionTextParse
}

enum class OpinionTextError { EMPTY, TOO_LONG, FORBIDDEN_CHARACTER }
