package es.ulpgc.pamn.dominio.backend.application.rating;

import java.time.Instant;
import java.util.UUID;

/** Datos comunes de los tests de valoraciones. El autor y el curso salen de {@code PublishedCourses}. */
final class RatingFixtures {

    static final UUID READER_1 = UUID.fromString("00000000-0000-0000-0000-000000000011");
    static final UUID READER_2 = UUID.fromString("00000000-0000-0000-0000-000000000012");
    static final UUID READER_3 = UUID.fromString("00000000-0000-0000-0000-000000000013");
    static final UUID OTHER_COURSE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000c2");
    static final UUID UNKNOWN_COURSE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
    static final Instant START = Instant.parse("2026-11-24T10:00:00Z");

    private RatingFixtures() {
    }
}
