package es.ulpgc.pamn.dominio.backend.application.opinion;

/** Desenlaces de listar las opiniones de un curso: 200, 400 y 404. */
public sealed interface ListCourseOpinionsResult permits OpinionOutcome.Listed, OpinionOutcome.InvalidQuery,
        OpinionOutcome.CourseNotFound {
}
