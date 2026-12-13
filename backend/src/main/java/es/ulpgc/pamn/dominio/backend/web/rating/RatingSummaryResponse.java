package es.ulpgc.pamn.dominio.backend.web.rating;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import java.util.OptionalDouble;

/**
 * {@code rating { average, count }}: la valoración de un curso. {@code average} es {@code null} (y se escribe)
 * si nadie ha valorado el curso, y se envía sin redondear: la app decide cómo mostrarla.
 */
public record RatingSummaryResponse(Double average, long count) {

    public static RatingSummaryResponse from(RatingSummary summary) {
        OptionalDouble average = summary.average();
        return new RatingSummaryResponse(average.isPresent() ? average.getAsDouble() : null, summary.count());
    }
}
