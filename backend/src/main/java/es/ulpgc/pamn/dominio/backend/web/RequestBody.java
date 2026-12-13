package es.ulpgc.pamn.dominio.backend.web;

import io.javalin.http.Context;

import java.util.Optional;

/**
 * Lee el cuerpo de una petición como un DTO. Cualquier cuerpo roto lanza una {@code JacksonException}, que
 * {@link ExceptionHandlers#invalidJson} convierte en 400; la excepción es el cuerpo que es literalmente
 * {@code null}: Javalin lanza una {@code NullPointerException} (su {@code readValue} devuelve {@code null} y su
 * código Kotlin no lo admite) y el manejador de JSON no la recoge, así que daría 500. Aquí se recoge solo
 * alrededor de la lectura, para no tragarse una NPE del controlador ni del caso de uso, que sería un fallo del
 * servidor y no del cliente. Quien reciba un vacío responde con {@link ExceptionHandlers#malformedBody}.
 */
public final class RequestBody {

    private RequestBody() {
    }

    /** El cuerpo como {@code type}; vacío si es literalmente {@code null}. */
    public static <T> Optional<T> read(Context ctx, Class<T> type) {
        try {
            return Optional.of(ctx.bodyAsClass(type));
        } catch (NullPointerException e) {
            return Optional.empty();
        }
    }
}
