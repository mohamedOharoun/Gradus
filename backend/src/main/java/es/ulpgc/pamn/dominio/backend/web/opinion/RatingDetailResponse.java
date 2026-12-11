package es.ulpgc.pamn.dominio.backend.web.opinion;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import es.ulpgc.pamn.dominio.backend.web.rating.RatingSummaryResponse;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * {@code rating { average, count, distribution }} del listado de opiniones: el resumen de siempre y el
 * histograma, con las claves {@code "1"} a {@code "5"} siempre presentes y en orden.
 */
public record RatingDetailResponse(Double average, long count, Map<String, Long> distribution) {

    public static RatingDetailResponse from(RatingSummary summary, RatingDistribution distribution) {
        RatingSummaryResponse base = RatingSummaryResponse.from(summary);
        return new RatingDetailResponse(base.average(), base.count(), barsOf(distribution));
    }

    /** Un {@code Map.of} no serviría: no conserva el orden de las claves. */
    private static Map<String, Long> barsOf(RatingDistribution distribution) {
        Map<String, Long> bars = new LinkedHashMap<>();
        IntStream.rangeClosed(RatingDistribution.MIN_STAR, RatingDistribution.MAX_STAR)
                .forEach(star -> bars.put(String.valueOf(star), distribution.countOf(star)));
        return Collections.unmodifiableMap(bars);
    }
}
