package es.ulpgc.pamn.dominio.backend.application.opinion;

/** Desenlaces de consultar la opinión propia: 200 (con o sin opinión) y 404. */
public sealed interface FindMyOpinionResult permits OpinionOutcome.Found, OpinionOutcome.CourseNotFound {
}
