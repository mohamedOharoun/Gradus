-- Arregla la clave ajena course_ratings.user_id -> users en bases creadas con una versión antigua de la tabla
-- (la 005_create_course_ratings.sql que ya no existe), donde no tenía ON DELETE CASCADE y borrar un usuario
-- con valoraciones daba 500. 007 no la corrige: CREATE TABLE IF NOT EXISTS no toca una tabla que ya existe.
-- Se busca la restricción en pg_constraint en vez de suponer su nombre. En una base nueva (007 ya creó la
-- cascada) no hace nada. Se puede ejecutar varias veces sin efecto.
DO $$
DECLARE
    fk      RECORD;
    dropped BOOLEAN := false;
BEGIN
    FOR fk IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'course_ratings'::regclass
          AND contype = 'f'
          AND confrelid = 'users'::regclass
          AND confdeltype <> 'c'
    LOOP
        EXECUTE format('ALTER TABLE course_ratings DROP CONSTRAINT %I', fk.conname);
        dropped := true;
    END LOOP;

    -- Se añade una sola vez, y solo si se quitó alguna: así no se repite el nombre aunque hubiera varias.
    IF dropped THEN
        ALTER TABLE course_ratings
            ADD CONSTRAINT course_ratings_user_id_fkey
            FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
    END IF;
END
$$;
