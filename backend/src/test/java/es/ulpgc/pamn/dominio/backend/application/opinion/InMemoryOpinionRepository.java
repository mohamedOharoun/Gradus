package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionSort;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio falso para tests. Hace los dos {@code JOIN} de la consulta real: el nombre del autor sale de
 * {@code authorNames} y la nota, del mismo repositorio de valoraciones que usa el test (que puede no tenerla:
 * {@code LEFT JOIN}). Los métodos {@code synchronized} hacen el papel del {@code INSERT … ON CONFLICT}.
 */
public final class InMemoryOpinionRepository implements OpinionRepository {

    private record Key(UUID courseId, UUID userId) {
    }

    /** El id como texto, igual que ordena PostgreSQL los UUID. */
    private static final Comparator<CourseOpinion> RECENT =
            Comparator.comparing(CourseOpinion::updatedAt).reversed()
                    .thenComparing(opinion -> opinion.author().id().toString());

    private final Map<Key, SavedOpinion> entries = new HashMap<>();
    private final Map<UUID, String> authorNames;
    private final RatingRepository ratings;

    public InMemoryOpinionRepository(Map<UUID, String> authorNames, RatingRepository ratings) {
        this.authorNames = Map.copyOf(authorNames);
        this.ratings = Objects.requireNonNull(ratings, "ratings");
    }

    @Override
    public synchronized SavedOpinion save(UUID courseId, UUID userId, OpinionComment comment, Instant now) {
        return entries.merge(new Key(courseId, userId), new SavedOpinion(comment, now, now),
                (old, edit) -> new SavedOpinion(edit.comment(), old.createdAt(), edit.updatedAt()));
    }

    @Override
    public synchronized Optional<SavedOpinion> find(UUID courseId, UUID userId) {
        return Optional.ofNullable(entries.get(new Key(courseId, userId)));
    }

    @Override
    public synchronized void delete(UUID courseId, UUID userId) {
        entries.remove(new Key(courseId, userId));
    }

    @Override
    public synchronized Page<CourseOpinion> list(UUID courseId, OpinionSort sort, int page, int size) {
        PageRequest request = new PageRequest(page, size);
        List<CourseOpinion> all = entries.entrySet().stream()
                .filter(entry -> entry.getKey().courseId().equals(courseId))
                .map(entry -> join(entry.getKey(), entry.getValue()))
                .sorted(orderOf(sort))
                .toList();
        List<CourseOpinion> items = all.stream().skip(request.offset()).limit(request.size()).toList();
        return new Page<>(items, request, all.size());
    }

    private CourseOpinion join(Key key, SavedOpinion opinion) {
        OpinionAuthor author = new OpinionAuthor(key.userId(), authorNames.get(key.userId()));
        return new CourseOpinion(author, ratings.find(key.courseId(), key.userId()), opinion.comment(),
                opinion.createdAt(), opinion.updatedAt());
    }

    private static Comparator<CourseOpinion> orderOf(OpinionSort sort) {
        return switch (sort) {
            case RECENT -> RECENT;
            case HIGHEST -> byStars(Comparator.reverseOrder());
            case LOWEST -> byStars(Comparator.naturalOrder());
        };
    }

    /** {@code NULLS LAST} en los dos sentidos: las opiniones sin nota van al final. */
    private static Comparator<CourseOpinion> byStars(Comparator<Integer> direction) {
        return Comparator.comparing(
                        (CourseOpinion opinion) -> opinion.stars().map(RatingScore::halfStars).orElse(null),
                        Comparator.nullsLast(direction))
                .thenComparing(RECENT);
    }

    /** Cuántas opiniones hay guardadas en total, para comprobar que un rechazo no guarda nada. */
    synchronized int opinionCount() {
        return entries.size();
    }
}
