package es.ulpgc.pamn.dominio.backend.application.opinion;

/** Desenlaces de publicar o editar la opinión: 200, 400, 403 (curso propio o sin inscripción) y 404. */
public sealed interface PublishOpinionResult permits OpinionOutcome.Published, OpinionOutcome.Rejected,
        OpinionOutcome.OwnCourse, OpinionOutcome.NotEnrolled, OpinionOutcome.CourseNotFound {
}
