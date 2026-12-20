package es.ulpgc.pamn.dominio.backend.application.progress;

import es.ulpgc.pamn.dominio.backend.domain.progress.CourseReminderSnapshot;
import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentPause;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.ANA;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.EARLY;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.GRAPHS;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.LATE;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.NOW;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.SORTING;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.enrollment;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * El repositorio en memoria guarda la pausa y el recordatorio con las mismas reglas que el de PostgreSQL.
 * Los desempates son de {@code ProgressMerge} y ya tienen sus tests en el dominio.
 */
class InMemoryEnrollmentRepositoryTest {

    private final InMemoryEnrollmentRepository repository = new InMemoryEnrollmentRepository();

    private static Enrollment with(UUID courseId, Optional<EnrollmentPause> pause,
            Optional<CourseReminderSnapshot> reminder) {
        return new Enrollment(courseId, EARLY, List.of(), pause, reminder);
    }

    private static Enrollment complete(UUID courseId, boolean flag, Instant updatedAt) {
        return with(courseId, Optional.of(new EnrollmentPause(flag, updatedAt)),
                Optional.of(new CourseReminderSnapshot(
                        flag, NOW.plusSeconds(3600), Optional.empty(), 0, 0, 1, 2.5, 0, Optional.empty(), updatedAt)));
    }

    @Test
    void thePauseAndTheReminderAreStoredAndReturned() {
        repository.mergeAll(ANA, List.of(complete(GRAPHS, true, EARLY)));

        assertEquals(List.of(complete(GRAPHS, true, EARLY)), repository.findAll(ANA));
    }

    @Test
    void aNewerPauseAndReminderReplaceTheStoredOnes() {
        repository.mergeAll(ANA, List.of(complete(GRAPHS, true, EARLY)));

        repository.mergeAll(ANA, List.of(complete(GRAPHS, false, LATE)));

        assertEquals(List.of(complete(GRAPHS, false, LATE)), repository.findAll(ANA));
    }

    @Test
    void anOlderPauseAndReminderDoNotReplaceTheStoredOnes() {
        repository.mergeAll(ANA, List.of(complete(GRAPHS, false, LATE)));

        repository.mergeAll(ANA, List.of(complete(GRAPHS, true, EARLY)));

        assertEquals(List.of(complete(GRAPHS, false, LATE)), repository.findAll(ANA));
    }

    @Test
    void anEnrollmentWithoutPauseNorReminderErasesNothing() {
        repository.mergeAll(ANA, List.of(complete(GRAPHS, true, EARLY)));

        repository.mergeAll(ANA, List.of(enrollment(GRAPHS, EARLY)));

        assertEquals(List.of(complete(GRAPHS, true, EARLY)), repository.findAll(ANA));
    }

    @Test
    void deletingACourseRemovesItsPauseAndReminderAndKeepsTheOthers() {
        repository.mergeAll(ANA, List.of(complete(GRAPHS, true, EARLY), complete(SORTING, true, EARLY)));

        repository.delete(ANA, GRAPHS);

        assertEquals(List.of(complete(SORTING, true, EARLY)), repository.findAll(ANA));
    }

    @Test
    void enrollingAgainAfterDeletingStartsWithoutPauseNorReminder() {
        repository.mergeAll(ANA, List.of(complete(GRAPHS, true, LATE)));
        repository.delete(ANA, GRAPHS);

        repository.mergeAll(ANA, List.of(enrollment(GRAPHS, EARLY)));

        assertEquals(List.of(enrollment(GRAPHS, EARLY)), repository.findAll(ANA));
    }
}
