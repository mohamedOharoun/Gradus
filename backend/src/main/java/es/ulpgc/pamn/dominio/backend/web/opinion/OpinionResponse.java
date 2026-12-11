package es.ulpgc.pamn.dominio.backend.web.opinion;

import es.ulpgc.pamn.dominio.backend.application.opinion.CourseOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionAuthor;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.web.course.AuthorResponse;

/**
 * Una opinión del listado. {@code stars} es la nota que su autor dio al curso, o {@code null} (y se escribe)
 * si opinó sin valorar.
 */
public record OpinionResponse(AuthorResponse author, Double stars, String comment, String createdAt,
                              String updatedAt) {

    public static OpinionResponse from(CourseOpinion opinion) {
        OpinionAuthor author = opinion.author();
        return new OpinionResponse(
                new AuthorResponse(author.id().toString(), author.name()),
                opinion.stars().map(RatingScore::value).orElse(null),
                opinion.comment().value(),
                opinion.createdAt().toString(),
                opinion.updatedAt().toString());
    }
}
