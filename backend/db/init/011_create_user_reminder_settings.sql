-- Preferencias globales de recordatorios por usuario (algoritmo de repaso y hora del aviso diario).
-- Ver docs/tareas/sincronizacion-preferencias-recordatorios.md (D1-D2) y backend/docs/api-progreso.md.
-- Al fusionar gana el cambio más reciente (updated_at) y, en empate exacto, la clave natural mayor.
-- Comprobación: backend/db/checks/011_reminder_settings_check.sql.
-- Se puede ejecutar varias veces sin efecto.

CREATE TABLE IF NOT EXISTS user_reminder_settings (
    user_id    UUID        PRIMARY KEY,
    algorithm  VARCHAR(16) NOT NULL,
    hour       SMALLINT    NOT NULL,
    minute     SMALLINT    NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    -- Al borrar el usuario desaparecen también sus preferencias de recordatorios.
    CONSTRAINT user_reminder_settings_user_fk FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE
);

-- Cada CHECK se quita y se vuelve a poner en la misma sentencia: así el guion se puede repetir
-- y la tabla no queda ni un momento sin la restricción.
ALTER TABLE user_reminder_settings
    DROP CONSTRAINT IF EXISTS user_reminder_settings_algorithm_valid,
    ADD CONSTRAINT user_reminder_settings_algorithm_valid
        CHECK (algorithm IN ('SM2', 'LEITNER', 'FSRS')),
    DROP CONSTRAINT IF EXISTS user_reminder_settings_hour_range,
    ADD CONSTRAINT user_reminder_settings_hour_range
        CHECK (hour BETWEEN 0 AND 23),
    DROP CONSTRAINT IF EXISTS user_reminder_settings_minute_range,
    ADD CONSTRAINT user_reminder_settings_minute_range
        CHECK (minute BETWEEN 0 AND 59);
