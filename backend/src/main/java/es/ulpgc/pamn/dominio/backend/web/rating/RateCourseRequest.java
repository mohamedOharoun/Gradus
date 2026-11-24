package es.ulpgc.pamn.dominio.backend.web.rating;

/**
 * Cuerpo JSON de {@code PUT /api/courses/{id}/ratings/me}: {@code {"stars": 4.5}}. Es el contrato con la app.
 * {@code stars} es un {@code Double} y no un {@code double} para que un campo ausente llegue como {@code null}
 * y lo rechace el dominio con {@code INVALID_RATING} (decisión J), en vez de leerse como 0.
 */
public record RateCourseRequest(Double stars) {
}
