package es.ulpgc.pamn.dominio.backend.domain.rating;

import java.util.Map;
import java.util.stream.LongStream;

/**
 * Histograma de las valoraciones de un curso: cuántas hay en cada una de las cinco barras, de 1 a 5
 * estrellas. Las medias estrellas suben a la barra entera siguiente (4,5 ★ cuenta como 5).
 */
public record RatingDistribution(long stars1, long stars2, long stars3, long stars4, long stars5) {

    public static final int MIN_STAR = 1;
    public static final int MAX_STAR = 5;

    /** Un curso sin valoraciones. */
    public static final RatingDistribution EMPTY = new RatingDistribution(0, 0, 0, 0, 0);

    public RatingDistribution {
        if (LongStream.of(stars1, stars2, stars3, stars4, stars5).anyMatch(count -> count < 0)) {
            throw new IllegalArgumentException("Un conteo no puede ser negativo");
        }
    }

    /**
     * Factory method desde los conteos por barra, como los devuelve un {@code GROUP BY}: las barras que
     * faltan valen 0 y una clave fuera de 1..5 es un error.
     */
    public static RatingDistribution of(Map<Integer, Long> countsByStar) {
        countsByStar.keySet().forEach(RatingDistribution::requireStar);
        return new RatingDistribution(
                countsByStar.getOrDefault(1, 0L),
                countsByStar.getOrDefault(2, 0L),
                countsByStar.getOrDefault(3, 0L),
                countsByStar.getOrDefault(4, 0L),
                countsByStar.getOrDefault(5, 0L));
    }

    /** La barra en la que cuenta una nota. Función pura: {@code (halfStars + 1) / 2}. */
    public static int bucketFor(RatingScore score) {
        return (score.halfStars() + 1) / 2;
    }

    public long total() {
        return stars1 + stars2 + stars3 + stars4 + stars5;
    }

    /** @param star la barra, de 1 a 5. */
    public long countOf(int star) {
        return switch (requireStar(star)) {
            case 1 -> stars1;
            case 2 -> stars2;
            case 3 -> stars3;
            case 4 -> stars4;
            default -> stars5;
        };
    }

    private static int requireStar(int star) {
        if (star < MIN_STAR || star > MAX_STAR) {
            throw new IllegalArgumentException("No hay barra para " + star + " estrellas");
        }
        return star;
    }
}
