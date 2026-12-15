package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// El permiso de notificaciones en CourseReminderViewModel (recordatorios.md, paso 6c y D8). El ViewModel solo
// recibe «concedido» y «se puede volver a pedir»; lo de Android está en CourseReminderPermission.kt.
// Aquí se comprueba qué aviso sale (notice) tras cada paso.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseReminderPermissionTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // Abre la ficha con el recordatorio ya activado y sin permiso (Android 13 o más).
    private suspend fun TestScope.enabledWithoutPermission(): ReminderScene {
        val scene = openReminderScene(seed = enabledReminder())
        scene.viewModel.onResume(granted = false, canRequest = true)
        runCurrent()
        return scene
    }

    private val ReminderScene.notice get() = state.notice(paused = false)

    // --- Al entrar en la ficha ---

    // Al entrar no se pide nada: solo se enseña el aviso con su botón.
    @Test
    fun `with the reminder already on and no permission, entering shows allow notifications without opening a dialog`() = runTest {
        val scene = enabledWithoutPermission()

        assertEquals(ReminderNotice.ASK, scene.notice)
        assertFalse(scene.state.awaitingPermission)
    }

    @Test
    fun `before Android 13 only the settings are offered`() = runTest {
        val scene = openReminderScene(seed = enabledReminder())
        scene.viewModel.onResume(granted = false, canRequest = false)
        runCurrent()

        assertEquals(ReminderNotice.SETTINGS, scene.notice)
    }

    // El permiso puede llegar antes que el almacén: se guarda para la primera emisión.
    @Test
    fun `a permission check before the first emission is kept`() = runTest {
        val scene = openReminderScene(seed = enabledReminder())
        scene.viewModel.onResume(granted = false, canRequest = true)

        assertNull(scene.viewModel.state)

        runCurrent()

        assertEquals(NotificationAccess.REQUESTABLE, scene.state.notifications)
    }

    @Test
    fun `with permission there is no notice`() = runTest {
        val scene = openReminderScene(seed = enabledReminder())
        scene.viewModel.onResume(granted = true, canRequest = true)
        runCurrent()

        assertNull(scene.notice)
    }

    // --- Pedirlo y la respuesta ---

    @Test
    fun `denying does not turn the reminder off`() = runTest {
        val scene = openReminderScene()
        scene.viewModel.onResume(granted = false, canRequest = true)
        runCurrent()

        scene.viewModel.onToggle(true)
        scene.viewModel.onPermissionRequested()
        runCurrent()
        scene.viewModel.onPermissionResult(granted = false, canAskAgain = false)
        runCurrent()

        assertTrue(scene.state.enabled)
        assertEquals(true, scene.stored()?.enabled)
    }

    @Test
    fun `there is no notice while waiting for the answer`() = runTest {
        val scene = enabledWithoutPermission()

        scene.viewModel.onPermissionRequested()

        assertTrue(scene.state.awaitingPermission)
        assertNull(scene.notice)
    }

    // Al girar el móvil con el diálogo abierto puede llegar onResume antes que la respuesta.
    @Test
    fun `if onResume arrives before the answer the notice stays hidden until the answer`() = runTest {
        val scene = enabledWithoutPermission()
        scene.viewModel.onPermissionRequested()

        scene.viewModel.onResume(granted = false, canRequest = true)

        assertNull(scene.notice)

        scene.viewModel.onPermissionResult(granted = false, canAskAgain = true)

        assertEquals(ReminderNotice.ASK, scene.notice)
    }

    @Test
    fun `granting it removes the notice`() = runTest {
        val scene = enabledWithoutPermission()
        scene.viewModel.onPermissionRequested()

        scene.viewModel.onPermissionResult(granted = true, canAskAgain = false)

        assertEquals(NotificationAccess.ALLOWED, scene.state.notifications)
        assertNull(scene.notice)
    }

    @Test
    fun `denying once offers to ask again`() = runTest {
        val scene = enabledWithoutPermission()
        scene.viewModel.onPermissionRequested()

        scene.viewModel.onPermissionResult(granted = false, canAskAgain = true)

        assertEquals(ReminderNotice.ASK, scene.notice)
    }

    @Test
    fun `denying for good offers the settings`() = runTest {
        val scene = enabledWithoutPermission()
        scene.viewModel.onPermissionRequested()

        scene.viewModel.onPermissionResult(granted = false, canAskAgain = false)

        assertEquals(ReminderNotice.SETTINGS, scene.notice)
    }

    // --- Al volver a la pantalla ---

    // Al volver, Android no distingue «nunca pedido» de «denegado para siempre»: manda lo que dijo la respuesta.
    @Test
    fun `coming back without permission keeps the settings once an answer said so`() = runTest {
        val scene = enabledWithoutPermission()
        scene.viewModel.onPermissionRequested()
        scene.viewModel.onPermissionResult(granted = false, canAskAgain = false)

        scene.viewModel.onResume(granted = false, canRequest = true)

        assertEquals(ReminderNotice.SETTINGS, scene.notice)
    }

    @Test
    fun `turning them on in the settings and coming back removes the notice`() = runTest {
        val scene = enabledWithoutPermission()
        scene.viewModel.onPermissionRequested()
        scene.viewModel.onPermissionResult(granted = false, canAskAgain = false)

        scene.viewModel.onResume(granted = true, canRequest = true)

        assertNull(scene.notice)
    }

    // Si se quitan desde los ajustes con la ficha abierta, al volver se pueden pedir otra vez.
    @Test
    fun `turning them off in the settings and coming back offers to ask`() = runTest {
        val scene = openReminderScene(seed = enabledReminder())
        scene.viewModel.onResume(granted = true, canRequest = true)
        runCurrent()

        scene.viewModel.onResume(granted = false, canRequest = true)

        assertEquals(ReminderNotice.ASK, scene.notice)
    }

    // --- Cuándo no hay aviso aunque falte el permiso ---

    @Test
    fun `there is no notice with the reminder off`() = runTest {
        val scene = openReminderScene()
        scene.viewModel.onResume(granted = false, canRequest = true)
        runCurrent()

        assertNull(scene.notice)
    }

    @Test
    fun `there is no notice with the course paused`() = runTest {
        val scene = enabledWithoutPermission()

        assertNull(scene.state.notice(paused = true))
    }
}
