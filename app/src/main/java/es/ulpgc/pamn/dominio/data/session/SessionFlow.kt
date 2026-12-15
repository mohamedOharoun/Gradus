package es.ulpgc.pamn.dominio.data.session

import es.ulpgc.pamn.dominio.account.SessionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

// Lee la sesión al empezar a escuchar (el bloque de flow se ejecuta entonces): quien ya escucha
// sigue con su usuario aunque luego entre otro. Sin sesión emite whenNoSession y termina.
// Room vuelve a consultar con cualquier cambio en la tabla; distinctUntilChanged evita avisar
// cuando cambia otro curso u otro usuario (las conversiones a dominio o Set van dentro de query).
internal fun <T> SessionStore.watchForUser(
    whenNoSession: T,
    query: (userId: String) -> Flow<T>,
): Flow<T> = flow {
    val userId = current()?.account?.id
    if (userId == null) emit(whenNoSession) else emitAll(query(userId).distinctUntilChanged())
}
