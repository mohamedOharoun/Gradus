package es.ulpgc.pamn.dominio.backend.domain.validation;

/**
 * Códigos de error que devuelve la API. Son parte del contrato con la app, que los traduce a sus
 * propios textos: se pueden añadir códigos nuevos, pero los existentes no se renombran ni se borran.
 */
public enum ErrorCode {
    /** El campo no viene en la petición. */
    REQUIRED,
    /** Nombre o contraseña con menos caracteres del mínimo. */
    TOO_SHORT,
    /** Nombre o correo con más caracteres del máximo. */
    TOO_LONG,
    INVALID_EMAIL,
    MISSING_LETTER,
    MISSING_DIGIT,
    MISSING_SPECIAL_CHARACTER,
    TERMS_NOT_ACCEPTED,
    /** Ya existe una cuenta con ese correo (respuesta 409). */
    EMAIL_TAKEN,
    /** El cuerpo no es un JSON válido o no encaja con lo esperado (campo «body»). */
    MALFORMED_BODY,
    /** Correo o contraseña incorrectos al iniciar sesión; nunca se dice cuál de los dos (respuesta 401). */
    INVALID_CREDENTIALS,
    /** Falta el token, no existe o ha caducado: hay que volver a iniciar sesión (respuesta 401). */
    UNAUTHENTICATED,
    /** Un parámetro de la consulta no es válido, por ejemplo {@code page} o {@code size} (respuesta 400). */
    INVALID_PARAMETER,
    /** No existe el curso o la versión pedida (respuesta 404). */
    COURSE_NOT_FOUND,
    /** Quien publica una versión no es el autor del curso (respuesta 403). */
    NOT_COURSE_AUTHOR,
    /** El contenido es idéntico al de la última versión: no se crea ninguna (respuesta 409). */
    IDENTICAL_TO_LATEST,
    /** La contraseña actual no es la de la cuenta, al cambiarla o al eliminar la cuenta (respuesta 403). */
    WRONG_PASSWORD,
    /** La cuenta es autora de cursos publicados y no se puede eliminar (respuesta 409). */
    AUTHOR_OF_COURSES,
    /** La foto entregada no es un JPEG (respuesta 400). */
    INVALID_PHOTO,
    /** La foto, o la petición que la trae, pasa del tamaño máximo (respuesta 413). */
    PHOTO_TOO_LARGE,
    /** En esa versión del curso no hay un ejercicio {@code photo} con ese id en los {@code steps} (respuesta 404). */
    EXERCISE_NOT_FOUND,
    /** No existe la entrega pedida (respuesta 404). */
    SUBMISSION_NOT_FOUND,
    /** La entrega es de otra cuenta: solo la puede ver quien la subió (respuesta 403). */
    NOT_SUBMISSION_OWNER,
    /** La nota no está en la escala: de 0,5 a 5 estrellas en pasos de 0,5 (campo «stars», respuesta 400). */
    INVALID_RATING,
    /** El autor de un curso intenta valorarlo (campo «id», respuesta 403). */
    CANNOT_RATE_OWN_COURSE,
    /** La opinión falta, está en blanco o pasa de 500 caracteres (campo «comment», respuesta 400). */
    INVALID_OPINION,
    /** El autor de un curso intenta opinar sobre él (campo «id», respuesta 403). */
    CANNOT_OPINE_OWN_COURSE,
    /** Quien valora un curso u opina sobre él no está inscrito en él (campo «id», respuesta 403). */
    NOT_ENROLLED
}
