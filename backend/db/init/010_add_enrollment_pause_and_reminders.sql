-- Pausa y recordatorio de cada curso. Ver docs/tareas/sincronizacion-recordatorios.md (D1-D3)
-- y backend/docs/api-progreso.md. Al fusionar gana el cambio más reciente (updated_at).
-- Comprobación: backend/db/checks/010_reminders_sync_check.sql.
-- Se puede ejecutar varias veces sin efecto.

-- Las dos columnas van juntas: NULL en ambas significa que no se ha sincronizado ninguna pausa.
ALTER TABLE enrollments
    ADD COLUMN IF NOT EXISTS paused            BOOLEAN,
    ADD COLUMN IF NOT EXISTS paused_updated_at TIMESTAMPTZ;

-- Cada CHECK se quita y se vuelve a poner en la misma sentencia: así el guion se puede repetir
-- y la tabla no queda ni un momento sin la restricción.
ALTER TABLE enrollments
    DROP CONSTRAINT IF EXISTS enrollments_pause_pair,
    ADD CONSTRAINT enrollments_pause_pair
        CHECK ((paused IS NULL) = (paused_updated_at IS NULL));

CREATE TABLE IF NOT EXISTS course_reminders (
    user_id          UUID             NOT NULL,
    course_id        UUID             NOT NULL,
    enabled          BOOLEAN          NOT NULL,
    -- Fecha futura por diseño: el servidor no la recorta.
    next_due_at      TIMESTAMPTZ      NOT NULL,
    last_reviewed_at TIMESTAMPTZ,
    repetitions      INTEGER          NOT NULL,
    lapses           INTEGER          NOT NULL,
    interval_days    INTEGER          NOT NULL,
    ease_factor      DOUBLE PRECISION NOT NULL,
    leitner_box      INTEGER          NOT NULL,
    fsrs_stability   DOUBLE PRECISION,
    fsrs_difficulty  DOUBLE PRECISION,
    updated_at       TIMESTAMPTZ      NOT NULL,
    PRIMARY KEY (user_id, course_id),
    -- Cuelga solo de su inscripción: darse de baja, o borrar al usuario, borra el recordatorio.
    CONSTRAINT course_reminders_enrollment_fk FOREIGN KEY (user_id, course_id)
        REFERENCES enrollments (user_id, course_id) ON DELETE CASCADE
);

-- Red de seguridad: el dominio ya valida estos rangos.
-- En PostgreSQL NaN es mayor que cualquier número, incluido Infinity: por eso no basta con ">=" y
-- hace falta "< 'Infinity'" para rechazar NaN e Infinity. BETWEEN ya los rechaza.
ALTER TABLE course_reminders
    DROP CONSTRAINT IF EXISTS course_reminders_repetitions_range,
    ADD CONSTRAINT course_reminders_repetitions_range
        CHECK (repetitions >= 0),
    DROP CONSTRAINT IF EXISTS course_reminders_lapses_range,
    ADD CONSTRAINT course_reminders_lapses_range
        CHECK (lapses >= 0),
    DROP CONSTRAINT IF EXISTS course_reminders_interval_days_range,
    ADD CONSTRAINT course_reminders_interval_days_range
        CHECK (interval_days BETWEEN 1 AND 36500),
    DROP CONSTRAINT IF EXISTS course_reminders_ease_factor_range,
    ADD CONSTRAINT course_reminders_ease_factor_range
        CHECK (ease_factor >= 1.3 AND ease_factor < 'Infinity'),
    DROP CONSTRAINT IF EXISTS course_reminders_leitner_box_range,
    ADD CONSTRAINT course_reminders_leitner_box_range
        CHECK (leitner_box BETWEEN 0 AND 4),
    DROP CONSTRAINT IF EXISTS course_reminders_fsrs_pair,
    ADD CONSTRAINT course_reminders_fsrs_pair
        CHECK ((fsrs_stability IS NULL) = (fsrs_difficulty IS NULL)),
    DROP CONSTRAINT IF EXISTS course_reminders_fsrs_stability_range,
    ADD CONSTRAINT course_reminders_fsrs_stability_range
        CHECK (fsrs_stability >= 0.01 AND fsrs_stability < 'Infinity'),
    DROP CONSTRAINT IF EXISTS course_reminders_fsrs_difficulty_range,
    ADD CONSTRAINT course_reminders_fsrs_difficulty_range
        CHECK (fsrs_difficulty BETWEEN 1.0 AND 10.0);

-- Sin índices extra: la clave primaria empieza por user_id y cubre la cascada desde enrollments.
