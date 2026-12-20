package es.ulpgc.pamn.dominio.backend.application.progress;

import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;
import es.ulpgc.pamn.dominio.backend.domain.progress.ProgressMerge;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Repositorio falso: un progreso por usuario, fusionado con {@link ProgressMerge}, y registro de llamadas. */
public final class InMemoryEnrollmentRepository implements EnrollmentRepository {

    record MergeCall(UUID userId, List<Enrollment> enrollments) {
    }

    record DeleteCall(UUID userId, UUID courseId) {
    }

    private final Map<UUID, List<Enrollment>> byUser = new HashMap<>();
    private final List<MergeCall> mergeCalls = new ArrayList<>();
    private final List<DeleteCall> deleteCalls = new ArrayList<>();
    private int findAllCalls;

    List<MergeCall> mergeCalls() {
        return List.copyOf(mergeCalls);
    }

    public List<DeleteCall> deleteCalls() {
        return List.copyOf(deleteCalls);
    }

    int findAllCalls() {
        return findAllCalls;
    }

    @Override
    public void mergeAll(UUID userId, List<Enrollment> enrollments) {
        mergeCalls.add(new MergeCall(userId, List.copyOf(enrollments)));
        byUser.merge(userId, List.copyOf(enrollments), ProgressMerge::merge);
    }

    @Override
    public List<Enrollment> findAll(UUID userId) {
        findAllCalls++;
        return byUser.getOrDefault(userId, List.of());
    }

    @Override
    public void delete(UUID userId, UUID courseId) {
        deleteCalls.add(new DeleteCall(userId, courseId));
        byUser.computeIfPresent(userId, (id, current) -> {
            List<Enrollment> remaining = current.stream()
                    .filter(enrollment -> !enrollment.courseId().equals(courseId))
                    .toList();
            return remaining.isEmpty() ? null : remaining;
        });
    }

    @Override
    public boolean isEnrolled(UUID userId, UUID courseId) {
        return byUser.getOrDefault(userId, List.of()).stream()
                .anyMatch(enrollment -> enrollment.courseId().equals(courseId));
    }

    /** Ayuda de los tests: inscribe al usuario en el curso, sin módulos dominados y sin registrar la llamada. */
    public void enroll(UUID userId, UUID courseId) {
        byUser.merge(userId, List.of(new Enrollment(courseId, Instant.EPOCH, List.of(),
                Optional.empty(), Optional.empty())), ProgressMerge::merge);
    }
}
