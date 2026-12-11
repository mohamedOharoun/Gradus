package es.ulpgc.pamn.dominio.backend.web.course;

import io.javalin.json.JavalinJackson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Los dos cuerpos del 404 {@code COURSE_NOT_FOUND} que comparten los controladores. */
class CourseErrorsTest {

    private static final JavalinJackson JSON = new JavalinJackson();

    private static String json(Object body) {
        return JSON.toJsonString(body, body.getClass());
    }

    @Test
    void aMissingCourseIsReportedInTheRouteParameterThatNamedIt() {
        assertEquals("{\"errors\":[{\"field\":\"id\",\"code\":\"COURSE_NOT_FOUND\","
                + "\"message\":\"No existe ese curso.\"}]}", json(CourseErrors.missingCourse("id")));
        assertEquals("{\"errors\":[{\"field\":\"courseId\",\"code\":\"COURSE_NOT_FOUND\","
                + "\"message\":\"No existe ese curso.\"}]}", json(CourseErrors.missingCourse("courseId")));
    }

    @Test
    void aMissingVersionSaysThatEitherTheCourseOrTheVersionDoesNotExist() {
        assertEquals("{\"errors\":[{\"field\":\"version\",\"code\":\"COURSE_NOT_FOUND\","
                + "\"message\":\"No existe ese curso o esa versión.\"}]}", json(CourseErrors.missingVersion()));
    }
}
