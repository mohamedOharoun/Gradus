package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.application.opinion.CourseOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionAuthor;
import es.ulpgc.pamn.dominio.backend.application.opinion.SavedOpinion;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.fromColumn;

/**
 * Filas de {@code course_opinions} → modelos de lectura. Los constructores del dominio vuelven a comprobar los
 * datos al leerlos.
 */
final class OpinionRows {

    private OpinionRows() {
    }

    static SavedOpinion saved(ResultSet row) throws SQLException {
        return new SavedOpinion(comment(row), fromColumn(row, "created_at"), fromColumn(row, "updated_at"));
    }

    /** Necesita también {@code user_id}, {@code author_name} y {@code half_stars} (que puede ser {@code NULL}). */
    static CourseOpinion courseOpinion(ResultSet row) throws SQLException {
        OpinionAuthor author = new OpinionAuthor(row.getObject("user_id", UUID.class), row.getString("author_name"));
        return new CourseOpinion(author, stars(row), comment(row), fromColumn(row, "created_at"),
                fromColumn(row, "updated_at"));
    }

    private static OpinionComment comment(ResultSet row) throws SQLException {
        return new OpinionComment(row.getString("comment"));
    }

    /** {@code getInt} devuelve 0 para un {@code NULL}: hay que preguntar a {@code wasNull} justo después. */
    private static Optional<RatingScore> stars(ResultSet row) throws SQLException {
        int halfStars = row.getInt("half_stars");
        return row.wasNull() ? Optional.empty() : Optional.of(new RatingScore(halfStars));
    }
}
