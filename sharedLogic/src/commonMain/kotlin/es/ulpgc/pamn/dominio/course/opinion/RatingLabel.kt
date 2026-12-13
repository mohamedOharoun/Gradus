package es.ulpgc.pamn.dominio.course.opinion

// Etiqueta de la nota en la hoja «Valora el curso» (D2). Sin texto: la app elige la cadena.
// El orden de las constantes es el de las estrellas, de 1 a 5.
enum class RatingLabel {
    VERY_BAD,
    BAD,
    OKAY,
    GOOD,
    EXCELLENT;

    companion object {
        // Las medias estrellas se redondean hacia arriba: 0,5 → VERY_BAD, 1,5 → BAD, 4,5 → EXCELLENT.
        fun from(rating: StarRating): RatingLabel = entries[(rating.halves + 1) / 2 - 1]
    }
}
