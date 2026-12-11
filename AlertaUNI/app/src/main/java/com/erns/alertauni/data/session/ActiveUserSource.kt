package com.erns.alertauni.data.session

import com.erns.alertauni.security.SessionUser
import com.erns.alertauni.security.SharedSessionRepository
import com.erns.alertauni.security.SharedSessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Usuario autorizado actual, o `null` si no hay sesión verificada.
 *
 * Adaptador de solo lectura sobre [SharedSessionRepository.state] (integrante 5): los
 * módulos de muro y cursos reaccionan al cambio de cuenta sin modificar la interfaz
 * compartida y pueden probarse con un doble.
 */
interface ActiveUserSource {
    val user: Flow<SessionUser?>
}

@Singleton
class SharedSessionUserSource @Inject constructor(
    session: SharedSessionRepository
) : ActiveUserSource {
    override val user: Flow<SessionUser?> = session.state
        .map { (it as? SharedSessionState.Authorized)?.user }
        .distinctUntilChanged()
}
