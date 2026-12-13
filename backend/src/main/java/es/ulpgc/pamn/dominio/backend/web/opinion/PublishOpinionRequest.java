package es.ulpgc.pamn.dominio.backend.web.opinion;

/**
 * Cuerpo JSON de {@code PUT /api/courses/{id}/opinions/me}: {@code {"comment": "…"}}. Es el contrato con la app.
 * Un campo ausente llega como {@code null} y lo rechaza el dominio con {@code INVALID_OPINION}.
 */
public record PublishOpinionRequest(String comment) {
}
