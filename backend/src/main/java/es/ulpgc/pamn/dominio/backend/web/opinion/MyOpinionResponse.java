package es.ulpgc.pamn.dominio.backend.web.opinion;

import es.ulpgc.pamn.dominio.backend.application.opinion.SavedOpinion;

import java.util.Optional;

/**
 * 200 de {@code GET} y {@code PUT …/opinions/me}: la opinión del usuario. Si aún no ha escrito ninguna, los
 * tres campos van a {@code null} (y se escriben).
 */
public record MyOpinionResponse(String comment, String createdAt, String updatedAt) {

    private static final MyOpinionResponse NONE = new MyOpinionResponse(null, null, null);

    public static MyOpinionResponse from(SavedOpinion opinion) {
        return new MyOpinionResponse(opinion.comment().value(), opinion.createdAt().toString(),
                opinion.updatedAt().toString());
    }

    public static MyOpinionResponse from(Optional<SavedOpinion> opinion) {
        return opinion.map(MyOpinionResponse::from).orElse(NONE);
    }
}
