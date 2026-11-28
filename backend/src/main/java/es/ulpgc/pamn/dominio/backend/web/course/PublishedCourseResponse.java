package es.ulpgc.pamn.dominio.backend.web.course;

import es.ulpgc.pamn.dominio.backend.application.course.Publication;
import es.ulpgc.pamn.dominio.backend.application.course.RatedCourse;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseReport;

import java.util.List;

/** Respuesta 201 al publicar (§4.4): {@code {"course": {…metadatos…}, "warnings": [ … ]}}. */
public record PublishedCourseResponse(CourseResponse course, List<IssueResponse> warnings) {

    public static PublishedCourseResponse from(Publication.Published published) {
        return from(published.course(), published.report());
    }

    public static PublishedCourseResponse from(RatedCourse course, CourseReport report) {
        return new PublishedCourseResponse(CourseResponse.from(course),
                report.warnings().stream().map(IssueResponse::from).toList());
    }
}
