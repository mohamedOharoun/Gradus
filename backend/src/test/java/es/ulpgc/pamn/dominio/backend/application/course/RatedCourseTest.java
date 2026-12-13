package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.CourseContent;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSummary;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersion;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersionDraft;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import org.junit.jupiter.api.Test;

import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.PUBLISHED_AT;
import static es.ulpgc.pamn.dominio.backend.domain.course.TestCourses.course;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RatedCourseTest {

    private static final CourseVersionDraft DRAFT =
            CourseVersionDraft.of(course().build(), new CourseContent("v1"), PUBLISHED_AT);
    private static final CourseVersion VERSION = CourseVersion.of(COURSE_ID, 1, AUTHOR, DRAFT);
    private static final CourseSummary SUMMARY = VERSION.summary();

    @Test
    void ratedCourseRejectsNullFields() {
        assertThrows(NullPointerException.class, () -> new RatedCourse(null, RatingSummary.NONE));
        assertThrows(NullPointerException.class, () -> new RatedCourse(SUMMARY, null));
    }

    @Test
    void unratedFactoryUsesNoneSummary() {
        assertEquals(new RatedCourse(SUMMARY, RatingSummary.NONE), RatedCourse.unrated(SUMMARY));
        assertThrows(NullPointerException.class, () -> RatedCourse.unrated(null));
    }

    @Test
    void ratedCourseVersionRejectsNullFields() {
        assertThrows(NullPointerException.class, () -> new RatedCourseVersion(null, RatingSummary.NONE));
        assertThrows(NullPointerException.class, () -> new RatedCourseVersion(VERSION, null));
    }
}
