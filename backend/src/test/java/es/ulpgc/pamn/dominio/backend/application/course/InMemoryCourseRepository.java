package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseAuthor;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseOrder;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSearch;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSummary;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersion;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersionDraft;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.course.SortDirection;
import es.ulpgc.pamn.dominio.backend.domain.course.TagCount;
import es.ulpgc.pamn.dominio.backend.domain.course.TagQuery;
import es.ulpgc.pamn.dominio.backend.domain.rating.BayesianRating;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Repositorio falso para tests. Los métodos {@code synchronized} hacen el papel del {@code FOR UPDATE}:
 * comprobar e insertar ocurren de una vez, sin que otra publicación se cuele en medio.
 */
public final class InMemoryCourseRepository implements CourseRepository, CourseTagRepository {
    /**
     * Orden total compartido por {@code search} y {@code findByAuthor}: fecha de publicación descendente y
     * desempate por id como texto ascendente, coincidiendo con el orden byte a byte de UUID en PostgreSQL
     * (distinto de {@code UUID.compareTo}, que compara enteros con signo).
     */
    private static final Comparator<CourseSummary> LATEST_FIRST =
            Comparator.comparing(CourseSummary::publishedAt).reversed()
                    .thenComparing(summary -> summary.id().toString());

    /** Lo mismo, de más antiguo a más reciente (para {@code DATE ASC}); el desempate por id no cambia. */
    private static final Comparator<CourseSummary> OLDEST_FIRST =
            Comparator.comparing(CourseSummary::publishedAt)
                    .thenComparing(summary -> summary.id().toString());

    /** Las versiones de cada curso, en orden: la de la posición i es la versión i + 1. */
    private final Map<UUID, List<CourseVersion>> versionsByCourse = new HashMap<>();

    /** De dónde salen las valoraciones de cada curso; sin repositorio de valoraciones, ninguna. */
    private final Function<UUID, RatingSummary> ratingOf;

    /** Todos los cursos sin valoraciones ({@link RatingSummary#NONE}). */
    public InMemoryCourseRepository() {
        this(courseId -> RatingSummary.NONE);
    }

    /** Las valoraciones de cada curso se leen de {@code ratings} ({@code summaryOf}) al buscar. */
    public InMemoryCourseRepository(RatingRepository ratings) {
        this(Objects.requireNonNull(ratings, "ratings")::summaryOf);
    }

    private InMemoryCourseRepository(Function<UUID, RatingSummary> ratingOf) {
        this.ratingOf = ratingOf;
    }

    @Override
    public synchronized CourseSummary create(UUID courseId, CourseAuthor author, CourseVersionDraft draft) {
        if (versionsByCourse.containsKey(courseId)) {
            throw new IllegalStateException("Ya existe un curso con el id " + courseId);
        }
        CourseVersion first = CourseVersion.of(courseId, CourseSummary.FIRST_VERSION, author, draft);
        versionsByCourse.put(courseId, new ArrayList<>(List.of(first)));
        return first.summary();
    }

    @Override
    public synchronized AppendVersionResult appendVersion(UUID courseId, UUID requesterId, CourseVersionDraft draft) {
        List<CourseVersion> versions = versionsByCourse.get(courseId);
        if (versions == null) {
            return new AppendVersionResult.CourseNotFound();
        }
        CourseVersion latest = versions.getLast();
        if (!latest.summary().author().id().equals(requesterId)) {
            return new AppendVersionResult.NotAuthor();
        }
        if (latest.content().sha256().equals(draft.content().sha256())) {
            return new AppendVersionResult.IdenticalToLatest();
        }
        CourseVersion next = CourseVersion.of(courseId, versions.size() + 1, latest.summary().author(), draft);
        versions.add(next);
        return new AppendVersionResult.Appended(next.summary());
    }

    @Override
    public synchronized Optional<CourseVersion> findLatest(UUID courseId) {
        return Optional.ofNullable(versionsByCourse.get(courseId)).map(List::getLast);
    }

    @Override
    public synchronized Optional<CourseVersion> findVersion(UUID courseId, int version) {
        return Optional.ofNullable(versionsByCourse.get(courseId))
                .filter(versions -> version >= 1 && version <= versions.size())
                .map(versions -> versions.get(version - 1));
    }

    /**
     * Solo últimas versiones, filtradas con la Specification del dominio, con su resumen de valoraciones y en el
     * orden pedido ({@link #comparator}). El id se compara como texto: así coincide con el orden de los UUID
     * en PostgreSQL (byte a byte), que no es el de {@code UUID.compareTo} (que compara números con signo).
     */
    @Override
    public synchronized Page<RatedCourse> search(CourseSearch search, CourseOrder order, PageRequest page) {
        List<RatedCourse> matching = versionsByCourse.values().stream()
                .map(versions -> versions.getLast().summary())
                .filter(search::matches)
                .map(summary -> new RatedCourse(summary, ratingOf.apply(summary.id())))
                .sorted(comparator(order))
                .toList();
        List<RatedCourse> items = matching.stream().skip(page.offset()).limit(page.size()).toList();
        return new Page<>(items, page, matching.size());
    }

    /**
     * Strategy: un comparador por cada {@link CourseOrder}. Por fecha, el desempate es el id. Por valoración,
     * los no valorados van siempre al final (el primer criterio no depende del sentido), después la
     * puntuación bayesiana en el sentido pedido y, a igual puntuación, la fecha descendente y el id.
     */
    private static Comparator<RatedCourse> comparator(CourseOrder order) {
        boolean descending = order.direction() == SortDirection.DESC;
        return switch (order.sort()) {
            case DATE -> Comparator.comparing(RatedCourse::course, descending ? LATEST_FIRST : OLDEST_FIRST);
            case RATING -> {
                Comparator<RatedCourse> byScore = Comparator.comparingDouble(
                        rated -> BayesianRating.score(rated.rating()).orElse(0));
                yield Comparator.<RatedCourse, Boolean>comparing(rated -> BayesianRating.score(rated.rating()).isEmpty())
                        .thenComparing(descending ? byScore.reversed() : byScore)
                        .thenComparing(RatedCourse::course, LATEST_FIRST);
            }
        };
    }

    @Override
    public synchronized List<CourseSummary> findByAuthor(UUID authorId) {
        return versionsByCourse.values().stream()
                .map(versions -> versions.getLast().summary())
                .filter(summary -> summary.author().id().equals(authorId))
                .sorted(LATEST_FIRST)
                .toList();
    }

    @Override
    public synchronized List<TagCount> countTags(TagQuery query, int limit) {
        return versionsByCourse.values().stream()
                // distinct dentro del curso: una etiqueta repetida cuenta una sola vez.
                .flatMap(versions -> versions.getLast().summary().metadata().searchTags().stream().distinct())
                .filter(query::matches)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream()
                .map(entry -> new TagCount(entry.getKey(), entry.getValue().intValue()))
                .sorted(TagCount.RANKING)
                .limit(limit)
                .toList();
    }

    @Override
    public synchronized Optional<UUID> findAuthorId(UUID courseId) {
        return Optional.ofNullable(versionsByCourse.get(courseId))
                .map(versions -> versions.getLast().summary().author().id());
    }

    /** Cuántas versiones hay guardadas en total, para comprobar que un rechazo no guarda nada. */
    synchronized int versionCount() {
        return versionsByCourse.values().stream().mapToInt(List::size).sum();
    }
}
