package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.CourseOrder;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSearch;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSort;
import es.ulpgc.pamn.dominio.backend.domain.course.PublishedWithin;
import es.ulpgc.pamn.dominio.backend.domain.course.SortDirection;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Caso de uso: buscar entre las últimas versiones de los cursos (§4.5). Los filtros se normalizan en
 * {@link CourseSearch}; solo {@code page}, {@code size}, {@code published}, {@code sort} y {@code dir} pueden
 * ser inválidos, y si lo son varios se informan todos, en ese orden. Las valoraciones vienen ya dentro de
 * cada resultado: el repositorio las compone en la misma consulta que ordena y pagina (decisión D2).
 */
public final class SearchCourses {

    private static final String INVALID_PUBLISHED = "Debe ser «month» o «year».";
    private static final String INVALID_SORT = "Debe ser «date» o «rating».";
    private static final String INVALID_DIR = "Debe ser «desc» o «asc».";

    private final CourseRepository repository;
    private final Clock clock;

    public SearchCourses(CourseRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public SearchResult search(SearchCoursesQuery query) {
        return Result.combine(PageParameters.parse(query.page(), query.size()), publishedWithin(query.published()),
                        optional("sort", query.sort(), CourseSort::fromParameter, CourseOrder.DEFAULT.sort(),
                                INVALID_SORT),
                        optional("dir", query.dir(), SortDirection::fromParameter, CourseOrder.DEFAULT.direction(),
                                INVALID_DIR),
                        (page, window, sort, direction) -> repository.search(criteria(query, window),
                                new CourseOrder(sort, direction), page))
                .fold(SearchResult.Rejected::new, SearchResult.Found::new);
    }

    /**
     * Los filtros ya normalizados. El reloj se lee aquí, en cada búsqueda: «último mes» se mide desde
     * ahora, no desde que se creó el caso de uso.
     */
    private CourseSearch criteria(SearchCoursesQuery query, Optional<PublishedWithin> window) {
        CourseSearch search = CourseSearch.of(query.text(), query.tags(), query.language())
                .withAuthor(query.author());
        return window.map(within -> search.publishedSince(within.since(clock.instant()))).orElse(search);
    }

    /**
     * {@code published}: si falta o está en blanco, cualquier fecha (vacío). Hay que mirarlo antes de
     * {@link PublishedWithin#fromParameter}, que da vacío también para un valor inválido.
     */
    private static Result<Optional<PublishedWithin>> publishedWithin(String raw) {
        if (raw == null || raw.isBlank()) {
            return Result.success(Optional.empty());
        }
        Optional<PublishedWithin> within = PublishedWithin.fromParameter(raw);
        return within.isPresent() ? Result.success(within) : invalid("published", INVALID_PUBLISHED);
    }

    /** Un parámetro opcional: si falta o está en blanco, vale {@code fallback}; si no se reconoce, es inválido. */
    private static <T> Result<T> optional(String field, String raw, Function<String, Optional<T>> parser,
                                          T fallback, String message) {
        if (raw == null || raw.isBlank()) {
            return Result.success(fallback);
        }
        return parser.apply(raw).map(Result::success).orElseGet(() -> invalid(field, message));
    }

    private static <T> Result<T> invalid(String field, String message) {
        return Result.failure(List.of(new ValidationError(field, ErrorCode.INVALID_PARAMETER, message)));
    }
}
