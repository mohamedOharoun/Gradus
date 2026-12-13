-- Valoraciones de cursos: una por usuario y curso. Ver backend/docs/tareas/valoraciones-cursos.md.
-- La nota se guarda en medias estrellas (1 a 10): 4,5 ★ = 9. La media no se guarda, se calcula al leer.
-- Se puede ejecutar varias veces sin efecto (IF NOT EXISTS).
CREATE TABLE IF NOT EXISTS course_ratings (
    -- Sin cascada: los cursos no se borran.
    course_id  UUID        NOT NULL REFERENCES courses (id),
    -- Al borrar un usuario se borran sus valoraciones (coherente con sessions, submissions y enrollments).
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    half_stars SMALLINT    NOT NULL,
    -- Momento de la última valoración (valorar otra vez lo sustituye).
    rated_at   TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (course_id, user_id),
    CONSTRAINT course_ratings_half_stars_range CHECK (half_stars BETWEEN 1 AND 10)
);

-- Cubre el borrado en cascada desde users (la clave primaria empieza por course_id, no por user_id).
CREATE INDEX IF NOT EXISTS course_ratings_user_id_idx ON course_ratings (user_id);
