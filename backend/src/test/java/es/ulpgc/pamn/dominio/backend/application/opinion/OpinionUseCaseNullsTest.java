package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.AdjustableClock;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.InMemoryEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.NAMES;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.START;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Un {@code null} donde no puede haberlo es un error de programación: falla enseguida. */
class OpinionUseCaseNullsTest {

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryOpinionRepository opinions =
            new InMemoryOpinionRepository(NAMES, new InMemoryRatingRepository());
    private final InMemoryEnrollmentRepository enrollments = new InMemoryEnrollmentRepository();
    private final AdjustableClock clock = new AdjustableClock(START);

    private static void assertAllRejected(List<Executable> calls) {
        calls.forEach(call -> assertThrows(NullPointerException.class, call));
    }

    @Test
    void theUseCasesNeedAllTheirDependencies() {
        assertAllRejected(List.of(
                () -> new PublishOpinion(null, opinions, enrollments, clock),
                () -> new PublishOpinion(courses, null, enrollments, clock),
                () -> new PublishOpinion(courses, opinions, null, clock),
                () -> new PublishOpinion(courses, opinions, enrollments, null),
                () -> new FindMyOpinion(null, opinions),
                () -> new FindMyOpinion(courses, null),
                () -> new DeleteMyOpinion(null, opinions),
                () -> new DeleteMyOpinion(courses, null)));
    }

    @Test
    void theRequesterAndTheCourseAreRequired() {
        PublishOpinion publish = new PublishOpinion(courses, opinions, enrollments, clock);
        FindMyOpinion find = new FindMyOpinion(courses, opinions);
        DeleteMyOpinion delete = new DeleteMyOpinion(courses, opinions);

        assertAllRejected(List.of(
                () -> publish.publish(null, COURSE_ID, "Bien"),
                () -> publish.publish(READER_1, null, "Bien"),
                () -> find.find(null, COURSE_ID),
                () -> find.find(READER_1, null),
                () -> delete.delete(null, COURSE_ID),
                () -> delete.delete(READER_1, null)));
    }
}
