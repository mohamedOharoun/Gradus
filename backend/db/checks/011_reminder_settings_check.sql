-- Comprobación de la migración 011 (preferencias globales de recordatorios por usuario).
-- Ver docs/tareas/sincronizacion-preferencias-recordatorios.md, paso 1.
--
-- Qué es: documentación ejecutable. Prueba las columnas, la clave ajena y los CHECK de la 011.
-- Cada comprobación es un bloque DO con ASSERT: si algo no se cumple, el guion se para con un error
-- (psql con ON_ERROR_STOP=1). El \echo 'OK: …' de detrás solo sale si el bloque ha pasado.
--
-- Cómo se ejecuta (nunca en la base de desarrollo: el primer bloque lo impide):
--   1. Levantar un contenedor desechable postgres:18 y crear la base gradus_reminder_settings_check.
--   2. Aplicar a esa base, en orden, 001–011 de backend/db/init/. La 011, DOS veces:
--      así se comprueba que se puede repetir.
--   3. Ejecutar este guion con psql -X -q -v ON_ERROR_STOP=1 -d gradus_reminder_settings_check.
-- Todo va dentro de BEGIN … ROLLBACK: no deja datos y se puede repetir.

DO $$
BEGIN
    ASSERT current_database() = 'gradus_reminder_settings_check',
        'Este guion solo se ejecuta en gradus_reminder_settings_check, no en ' || current_database();
END $$;
\echo 'OK: base gradus_reminder_settings_check'

BEGIN;

INSERT INTO users (id, name, email, password_hash, created_at, terms_accepted_at) VALUES
    ('aaaaaaaa-0000-0000-0000-000000000000', 'Alumno A', 'a@check.test', 'x', now(), now()),
    ('bbbbbbbb-0000-0000-0000-000000000000', 'Alumno B', 'b@check.test', 'x', now(), now());

-- 1. Espera: las columnas existen con su tipo, longitud y nulabilidad.
DO $$
DECLARE
    wrong TEXT;
BEGIN
    SELECT string_agg(e.col, ', ') INTO wrong
    FROM (VALUES
        ('user_id',    'uuid',                     'NO', NULL::integer),
        ('algorithm',  'character varying',        'NO', 16),
        ('hour',       'smallint',                 'NO', NULL::integer),
        ('minute',     'smallint',                 'NO', NULL::integer),
        ('updated_at', 'timestamp with time zone', 'NO', NULL::integer)
    ) AS e (col, type, nullable, max_len)
    WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns c
                      WHERE c.table_name = 'user_reminder_settings' AND c.column_name = e.col
                        AND c.data_type = e.type AND c.is_nullable = e.nullable
                        AND c.character_maximum_length IS NOT DISTINCT FROM e.max_len);
    ASSERT wrong IS NULL, 'Columnas ausentes o distintas: ' || wrong;
END $$;
\echo 'OK 1: columnas'

-- 2. Espera: la única clave ajena apunta a users con borrado en cascada.
DO $$
BEGIN
    ASSERT (SELECT confdeltype FROM pg_constraint
            WHERE conrelid = 'user_reminder_settings'::regclass
              AND conname = 'user_reminder_settings_user_fk') = 'c',
        'user_reminder_settings → users debe borrar en cascada';
    ASSERT (SELECT count(*) FROM pg_constraint
            WHERE conrelid = 'user_reminder_settings'::regclass AND contype = 'f') = 1,
        'user_reminder_settings no debe tener más claves ajenas';
END $$;
\echo 'OK 2: clave ajena con cascada'

-- 3. Espera: filas válidas para A y B se insertan y se pueden actualizar.
INSERT INTO user_reminder_settings (user_id, algorithm, hour, minute, updated_at) VALUES
    ('aaaaaaaa-0000-0000-0000-000000000000', 'SM2',  9,  0, now()),
    ('bbbbbbbb-0000-0000-0000-000000000000', 'FSRS', 20, 30, now());
UPDATE user_reminder_settings SET algorithm = 'LEITNER', hour = 12, minute = 15
    WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000';
\echo 'OK 3: inserción y actualización válidas'

-- 4. Espera: cada valor inválido se rechaza por su restricción CHECK.
DO $$
DECLARE
    bad      RECORD;
    violated TEXT;
BEGIN
    FOR bad IN
        SELECT * FROM (VALUES
            ('algorithm = ''UNKNOWN''', 'user_reminder_settings_algorithm_valid'),
            ('algorithm = ''sm2''',     'user_reminder_settings_algorithm_valid'),
            ('hour = -1',               'user_reminder_settings_hour_range'),
            ('hour = 24',               'user_reminder_settings_hour_range'),
            ('minute = -1',             'user_reminder_settings_minute_range'),
            ('minute = 60',             'user_reminder_settings_minute_range')
        ) AS b (assignment, expected)
    LOOP
        violated := NULL;
        BEGIN
            EXECUTE format('UPDATE user_reminder_settings SET %s WHERE user_id = %L',
                           bad.assignment, 'aaaaaaaa-0000-0000-0000-000000000000');
        EXCEPTION WHEN check_violation THEN
            GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
        END;
        ASSERT violated = bad.expected,
            bad.assignment || ': se esperaba ' || bad.expected || '; se obtuvo '
            || coalesce(violated, 'ningún error');
    END LOOP;
END $$;
\echo 'OK 4: valores inválidos rechazados'

-- 5. Espera: los valores límite y los tres algoritmos se admiten.
UPDATE user_reminder_settings SET algorithm = 'SM2', hour = 0, minute = 0
    WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000';
UPDATE user_reminder_settings SET algorithm = 'FSRS', hour = 23, minute = 59
    WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000';
UPDATE user_reminder_settings SET algorithm = 'LEITNER', hour = 9, minute = 0
    WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000';
\echo 'OK 5: valores límite admitidos'

-- 6. Espera: un usuario inexistente se rechaza por clave ajena.
DO $$
DECLARE
    violated TEXT;
BEGIN
    BEGIN
        INSERT INTO user_reminder_settings (user_id, algorithm, hour, minute, updated_at)
        VALUES ('cccccccc-0000-0000-0000-000000000000', 'SM2', 9, 0, now());
    EXCEPTION WHEN foreign_key_violation THEN
        GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    END;
    ASSERT violated = 'user_reminder_settings_user_fk',
        'Se esperaba user_reminder_settings_user_fk; se obtuvo ' || coalesce(violated, 'ningún error');
END $$;
\echo 'OK 6: usuario inexistente rechazado'

-- 7. Espera: borrar un usuario borra sus preferencias; las del otro siguen.
DELETE FROM users WHERE id = 'aaaaaaaa-0000-0000-0000-000000000000';
DO $$
BEGIN
    ASSERT (SELECT count(*) FROM user_reminder_settings
            WHERE user_id = 'aaaaaaaa-0000-0000-0000-000000000000') = 0,
        'Las preferencias de A deben borrarse al borrar A';
    ASSERT (SELECT count(*) FROM user_reminder_settings
            WHERE user_id = 'bbbbbbbb-0000-0000-0000-000000000000') = 1,
        'Las preferencias de B deben seguir';
END $$;
DELETE FROM users WHERE id = 'bbbbbbbb-0000-0000-0000-000000000000';
DO $$
BEGIN
    ASSERT (SELECT count(*) FROM user_reminder_settings) = 0,
        'No debe quedar ninguna fila tras borrar B';
END $$;
\echo 'OK 7: ON DELETE CASCADE al borrar usuario'

ROLLBACK;
\echo 'Todas las comprobaciones han pasado.'
