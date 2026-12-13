package es.ulpgc.pamn.dominio.backend.web.opinion;

import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;

import java.util.List;

/**
 * 200 de {@code GET …/opinions}: la valoración del curso y una página de opiniones. {@code total} cuenta las
 * opiniones con texto, así que puede no coincidir con {@code rating.count}.
 */
public record OpinionPageResponse(RatingDetailResponse rating, List<OpinionResponse> items, int page, int size,
                                  long total) {

    public static OpinionPageResponse from(OpinionOutcome.Listed listed) {
        Page<OpinionResponse> opinions = listed.opinions().map(OpinionResponse::from);
        return new OpinionPageResponse(
                RatingDetailResponse.from(listed.rating(), listed.distribution()),
                opinions.items(), opinions.request().page(), opinions.request().size(), opinions.total());
    }
}
