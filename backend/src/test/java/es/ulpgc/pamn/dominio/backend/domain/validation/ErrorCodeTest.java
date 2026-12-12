package es.ulpgc.pamn.dominio.backend.domain.validation;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ErrorCodeTest {

    @Test
    void namesAreTheContractWithTheApp() {
        // La app traduce estos nombres a sus textos. Si este test falla por un renombrado,
        // hay que cambiar también la app (y docs/tareas/registro-cuentas-reales.md).
        Set<String> names = Arrays.stream(ErrorCode.values()).map(Enum::name).collect(Collectors.toSet());

        assertEquals(Set.of(
                "REQUIRED", "TOO_SHORT", "TOO_LONG", "INVALID_EMAIL",
                "MISSING_LETTER", "MISSING_DIGIT", "MISSING_SPECIAL_CHARACTER",
                "TERMS_NOT_ACCEPTED", "EMAIL_TAKEN", "MALFORMED_BODY", "INVALID_CREDENTIALS",
                "UNAUTHENTICATED", "INVALID_PARAMETER", "COURSE_NOT_FOUND", "NOT_COURSE_AUTHOR",
                "IDENTICAL_TO_LATEST", "WRONG_PASSWORD", "AUTHOR_OF_COURSES",
                // Entregas con foto (docs/tareas/ejercicio-foto.md, decisión P).
                "INVALID_PHOTO", "PHOTO_TOO_LARGE", "EXERCISE_NOT_FOUND", "SUBMISSION_NOT_FOUND",
                "NOT_SUBMISSION_OWNER",
                "INVALID_RATING", "CANNOT_RATE_OWN_COURSE",
                // Opiniones (docs/tareas/opiniones-cursos.md, decisión O1).
                "INVALID_OPINION", "CANNOT_OPINE_OWN_COURSE",
                // Inscripción para valorar y opinar (docs/tareas/valoraciones-app.md, paso 12, decisión D1).
                "NOT_ENROLLED"), names);
    }
}
