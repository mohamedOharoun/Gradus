-- Comprobación de la migración 010 (pausa y recordatorios por curso).
-- Ver docs/tareas/sincronizacion-recordatorios.md, paso 2.
--
-- Qué es: documentación ejecutable. Prueba las columnas, las claves ajenas y los CHECK de la 010.
-- Cada comprobación es un bloque DO con ASSERT: si algo no se cumple, el guion se para con un error
-- (psql con ON_ERROR_STOP=1). El \echo 'OK: …' de detrás solo sale si el bloque ha pasado.
--
-- Cómo se ejecuta (nunca en la base de desarrollo: el primer bloque lo impide):
--   1. Conectado a la base postgres: CREATE DATABASE gradus_reminders_check;
--   2. Aplicar a esa base, en orden, 001–004, 006 y 010 de backend/db/init/. La 010, DOS veces:
--      así se comprueba que se puede repetir.
--   3. docker exec -i gradus-postgres sh -c \
--        'psql -X -q -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d gradus_reminders_check -f -' \
--        < backend/db/checks/010_reminders_sync_check.sql
--   4. Conectado a la base postgres: DROP DATABASE gradus_reminders_check;
-- Todo va dentro de BEGIN … ROLLBACK: no deja datos y se puede repetir.
--
-- Datos de prueba: autor a0a0a0a0-…, alumno A aaaaaaaa-…, alumno B bbbbbbbb-…,
-- cursos C1 c1c1c1c1-… y C2 c2c2c2c2-…. A está inscrito en C1; B, en C1 y C2.

DO $$
BEGIN
    ASSERT current_database() = 'gradus_reminders_check',
        'Este guion solo se ejecuta en gradus_reminders_check, no en ' || current_database();
END $$;
\echo 'OK: base gradus_reminders_check'

BEGIN;

INSERT INTO users (id, name, email, password_hash, created_at, terms_accepted_at) VALUES
    ('a0a0a0a0-0000-0000-0000-000000000000', 'Autor',    'autor@check.test', 'x', now(), now()),
    ('aaaaaaaa-0000-0000-0000-000000000000', 'Alumno A', 'a@check.test',     'x', now(), now()),
    ('bbbbbbbb-0000-0000-0000-000000000000', 'Alumno B', 'b@check.test',     'x', now(), now());
INSERT INTO courses (id, author_id, created_at, latest_version) VALUES
    ('c1c1c1c1-0000-0000-0000-000000000000', 'a0a0a0a0-0000-0000-0000-000000000000', now(), 1),
    ('c2c2c2c2-0000-0000-0000-000000000000', 'a0a0a0a0-0000-0000-0000-000000000000', now(), 1);
INSERT INTO enrollments (user_id, course_id, enrolled_at) VALUES
    ('aaaaaaaa-0000-0000-0000-000000000000', 'c1c1c1c1-0000-0000-0000-000000000000', now()),
    ('bbbbbbbb-0000-0000-0000-000000000000', 'c1c1c1c1-0000-0000-0000-000000000000', now()),
    ('bbbbbbbb-0000-0000-0000-000000000000', 'c2c2c2c2-0000-0000-0000-000000000000', now());

-- 1. Espera: las columnas nuevas existen con su tipo y su nulabilidad.
DO $$
DECLARE
    wrong TEXT;
BEGIN
    SELECT string_agg(e.tbl || '.' || e.col, ', ') INTO wrong
    FROM (VALUES
        ('enrollments',      'paused',            'boolean',                  'YES'),
        ('enrollments',      'paused_updated_at', 'timestamp with time zone', 'YES'),
        ('course_reminders', 'user_id',           'uuid',                     'NO'),
        ('course_reminders', 'course_id',         'uuid',                     'NO'),
        ('course_reminders', 'enabled',           'boolean',                  'NO'),
        ('course_reminders', 'next_due_at',       'timestamp with time zone', 'NO'),
        ('course_reminders', 'last_reviewed_at',  'timestamp with time zone', 'YES'),
        ('course_reminders', 'repetitions',       'integer',                  'NO'),
        ('course_reminders', 'lapses',            'integer',                  'NO'),
        ('course_reminders', 'interval_days',     'integer',                  'NO'),
        ('course_reminders', 'ease_factor',       'double precision',         'NO'),
        ('course_reminders', 'leitner_box',       'integer',                  'NO'),
        ('course_reminders', 'fsrs_stability',    'double precision',         'YES'),
        ('course_reminders', 'fsrs_difficulty',   'double precision',         'YES'),
        ('course_reminders', 'updated_at',        'timestamp with time zone', 'NO')
    ) AS e (tbl, col, type, nullable)
    WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns c
                      WHERE c.table_name = e.tbl AND c.column_name = e.col
                        AND c.data_type = e.type AND c.is_nullable = e.nullable);
    ASSERT wrong IS NULL, 'Columnas ausentes o distintas: ' || wrong;
END $$;
\echo 'OK 1: columnas'

-- 2. Espera: la única clave ajena del recordatorio es la de su inscripción, con borrado en cascada.
DO $$
BEGIN
    ASSERT (SELECT confdeltype FROM pg_constraint
            WHERE conrelid = 'course_reminders'::regclass AND conname = 'course_reminders_enrollment_fk') = 'c',
        'course_reminders → enrollments debe borrar en cascada';
    ASSERT (SELECT count(*) FROM pg_constraint
            WHERE conrelid = 'course_reminders'::regclass AND contype = 'f') = 1,
        'course_reminders no debe tener más claves ajenas';
END $$;
\echo 'OK 2: clave ajena con cascada'

-- 3. Espera: las inscripciones sin pausa tienen las dos columnas a NULL; con las dos se admite.
DO $$
BEGIN
    ASSERT (SELECT count(*) FROM enrollments WHERE paused IS NULL AND paused_updated_at IS NULL) = 3,
        'Sin pausa, las dos columnas deben ser NULL';
END $$;
UPDATE enrollments SET paused = true, paused_updated_at = now()
    WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000';
\echo 'OK 3: pausa ausente y presente'

-- Un recordatorio válido para A (con FSRS y fecha futura) y otro para B (sin FSRS), ambos en C1.
INSERT INTO course_reminders (user_id, course_id, enabled, next_due_at, last_reviewed_at, repetitions,
                              lapses, interval_days, ease_factor, leitner_box, fsrs_stability,
                              fsrs_difficulty, updated_at)
VALUES
    ('aaaaaaaa-0000-0000-0000-000000000000', 'c1c1c1c1-0000-0000-0000-000000000000', true,
     now() + interval '30 days', now(), 3, 1, 6, 2.5, 2, 4.2, 5.0, now()),
    ('bbbbbbbb-0000-0000-0000-000000000000', 'c1c1c1c1-0000-0000-0000-000000000000', false,
     now(), NULL, 0, 0, 1, 2.5, 0, NULL, NULL, now());

-- 4. Espera: cada valor inválido se rechaza por su restricción. Cada caso incumple solo una.
--    Si la sentencia no falla, el nombre queda NULL y el ASSERT falla.
DO $$
DECLARE
    bad      RECORD;
    violated TEXT;
BEGIN
    FOR bad IN
        SELECT * FROM (VALUES
            ('enrollments', 'paused = NULL',              'enrollments_pause_pair'),
            ('enrollments', 'paused_updated_at = NULL',   'enrollments_pause_pair'),
            ('course_reminders', 'repetitions = -1',      'course_reminders_repetitions_range'),
            ('course_reminders', 'lapses = -1',           'course_reminders_lapses_range'),
            ('course_reminders', 'interval_days = 0',     'course_reminders_interval_days_range'),
            ('course_reminders', 'interval_days = 36501', 'course_reminders_interval_days_range'),
            ('course_reminders', 'ease_factor = 1.29',    'course_reminders_ease_factor_range'),
            ('course_reminders', 'ease_factor = ''NaN''', 'course_reminders_ease_factor_range'),
            ('course_reminders', 'ease_factor = ''Infinity''', 'course_reminders_ease_factor_range'),
            ('course_reminders', 'leitner_box = -1',      'course_reminders_leitner_box_range'),
            ('course_reminders', 'leitner_box = 5',       'course_reminders_leitner_box_range'),
            ('course_reminders', 'fsrs_stability = NULL', 'course_reminders_fsrs_pair'),
            ('course_reminders', 'fsrs_difficulty = NULL', 'course_reminders_fsrs_pair'),
            ('course_reminders', 'fsrs_stability = 0.009', 'course_reminders_fsrs_stability_range'),
            ('course_reminders', 'fsrs_stability = 36500.01', 'course_reminders_fsrs_stability_range'),
            ('course_reminders', 'fsrs_stability = ''NaN''', 'course_reminders_fsrs_stability_range'),
            ('course_reminders', 'fsrs_stability = ''Infinity''', 'course_reminders_fsrs_stability_range'),
            ('course_reminders', 'fsrs_difficulty = 0.9', 'course_reminders_fsrs_difficulty_range'),
            ('course_reminders', 'fsrs_difficulty = 10.1', 'course_reminders_fsrs_difficulty_range'),
            ('course_reminders', 'fsrs_difficulty = ''NaN''', 'course_reminders_fsrs_difficulty_range')
        ) AS b (tbl, assignment, expected)
    LOOP
        violated := NULL;
        BEGIN
            EXECUTE format('UPDATE %I SET %s WHERE user_id = %L',
                           bad.tbl, bad.assignment, 'aaaaaaaa-0000-0000-0000-000000000000');
        EXCEPTION WHEN check_violation THEN
            GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
        END;
        ASSERT violated = bad.expected,
            bad.assignment || ': se esperaba ' || bad.expected || '; se obtuvo '
            || coalesce(violated, 'ningún error');
    END LOOP;
END $$;
\echo 'OK 4: valores inválidos rechazados'

-- 5. Espera: los valores límite se admiten.
UPDATE course_reminders
    SET repetitions = 0, lapses = 0, interval_days = 1, ease_factor = 1.3, leitner_box = 0,
        fsrs_stability = 0.01, fsrs_difficulty = 1.0
    WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000';
UPDATE course_reminders
    SET interval_days = 36500, leitner_box = 4, fsrs_stability = 36500, fsrs_difficulty = 10.0
    WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000';
\echo 'OK 5: valores límite admitidos'

-- 6. Espera: un recordatorio sin inscripción se rechaza (A no está inscrito en C2; B sí).
DO $$
DECLARE
    violated TEXT;
BEGIN
    BEGIN
        INSERT INTO course_reminders (user_id, course_id, enabled, next_due_at, repetitions, lapses,
                                      interval_days, ease_factor, leitner_box, updated_at)
        VALUES ('aaaaaaaa-0000-0000-0000-000000000000', 'c2c2c2c2-0000-0000-0000-000000000000',
                true, now(), 0, 0, 1, 2.5, 0, now());
    EXCEPTION WHEN foreign_key_violation THEN
        GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    END;
    ASSERT violated = 'course_reminders_enrollment_fk',
        'Se esperaba course_reminders_enrollment_fk; se obtuvo ' || coalesce(violated, 'ningún error');
END $$;
\echo 'OK 6: recordatorio sin inscripción rechazado'

-- 7. Espera: darse de baja borra el recordatorio de A; el de B sigue.
DELETE FROM enrollments
    WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000'
      AND course_id = 'c1c1c1c1-0000-0000-0000-000000000000';
DO $$
BEGIN
    ASSERT (SELECT count(*) FROM course_reminders
            WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000') = 0,
        'El recordatorio de A debe borrarse';
    ASSERT (SELECT count(*) FROM course_reminders
            WHERE user_id = 'bbbbbbbb-0000-0000-0000-000000000000') = 1,
        'El recordatorio de B debe seguir';
END $$;
\echo 'OK 7: la baja borra el recordatorio'

-- 8. Espera: borrar un usuario borra sus recordatorios (a través de sus inscripciones).
DELETE FROM users WHERE id = 'bbbbbbbb-0000-0000-0000-000000000000';
DO $$
BEGIN
    ASSERT (SELECT count(*) FROM course_reminders) = 0, 'No debe quedar ningún recordatorio';
END $$;
\echo 'OK 8: borrar un usuario borra sus recordatorios'

ROLLBACK;
\echo 'Todas las comprobaciones han pasado.'
