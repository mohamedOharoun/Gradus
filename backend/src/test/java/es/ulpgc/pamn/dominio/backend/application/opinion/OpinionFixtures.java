package es.ulpgc.pamn.dominio.backend.application.opinion;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Datos comunes de los tests de opiniones. El autor y el curso salen de {@code PublishedCourses}. */
final class OpinionFixtures {

    static final UUID READER_1 = UUID.fromString("00000000-0000-0000-0000-000000000011");
    static final UUID READER_2 = UUID.fromString("00000000-0000-0000-0000-000000000012");
    static final UUID READER_3 = UUID.fromString("00000000-0000-0000-0000-000000000013");
    /** Empieza por «f»: como texto va detrás de los demás, aunque {@code UUID.compareTo} lo ponga delante. */
    static final UUID READER_HIGH_ID = UUID.fromString("f0000000-0000-0000-0000-000000000001");
    static final UUID OTHER_COURSE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000c2");
    static final UUID UNKNOWN_COURSE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
    static final Instant START = Instant.parse("2026-11-28T10:00:00Z");

    static final Map<UUID, String> NAMES = Map.of(
            READER_1, "Laura M.", READER_2, "Pablo R.", READER_3, "Nora S.", READER_HIGH_ID, "Iker T.");

    private OpinionFixtures() {
    }
}
