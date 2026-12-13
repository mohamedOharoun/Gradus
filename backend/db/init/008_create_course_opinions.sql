-- Opiniones de texto sobre cursos: una por usuario y curso. Ver backend/docs/tareas/opiniones-cursos.md.
-- Van en tabla aparte de course_ratings: se puede opinar sin valorar y borrar la opinión no quita la nota.
-- Editar conserva created_at y cambia updated_at.
-- Se puede ejecutar varias veces sin efecto (IF NOT EXISTS).
CREATE TABLE IF NOT EXISTS course_opinions (
    course_id  UUID        NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    comment    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (course_id, user_id),
    -- Red de seguridad, de 1 a 500 caracteres y no solo espacios: el dominio ya lo valida.
    CONSTRAINT course_opinions_comment_length
        CHECK (char_length(comment) BETWEEN 1 AND 500 AND btrim(comment) <> '')
);

-- Cubre el listado de un curso en su orden por defecto (el más reciente primero).
CREATE INDEX IF NOT EXISTS course_opinions_course_recent_idx
    ON course_opinions (course_id, updated_at DESC, user_id ASC);
