package es.ulpgc.pamn.dominio.backend.application.opinion;

/** Desenlaces de borrar la opinión propia: 204 y 404. */
public sealed interface DeleteMyOpinionResult permits OpinionOutcome.Deleted, OpinionOutcome.CourseNotFound {
}
