package es.ulpgc.pamn.dominio.ui.screens.settings

import es.ulpgc.pamn.dominio.account.Account
import es.ulpgc.pamn.dominio.account.DeleteAccountOutcome
import es.ulpgc.pamn.dominio.account.FakeAccountGateway
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.data.publication.ClearUserDrafts
import es.ulpgc.pamn.dominio.data.reminder.ClearUserReminders
import es.ulpgc.pamn.dominio.data.session.SessionSignOut
import java.io.IOException
import kotlinx.coroutines.CancellationException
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

// Aislamiento de las limpiezas locales al eliminar la cuenta (docs/tareas/mejoras-recordatorios.md, D1).
@OptIn(ExperimentalCoroutinesApi::class)
class DeleteAccountViewModelCleanupTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val session = Session(
        token = "token-de-prueba",
        expiresAt = "2026-12-17T10:00:00Z",
        account = Account("u1", "Ana", "ana@ejemplo.com", "2026-11-17T10:00:00Z"),
    )
    private val sessions = InMemorySessionStore()

    private suspend fun TestScope.confirmDeletion(
        signOut: SessionSignOut,
        clearUserDrafts: ClearUserDrafts,
        clearUserReminders: ClearUserReminders,
    ): DeleteAccountViewModel {
        sessions.save(session)
        val viewModel = DeleteAccountViewModel(
            accounts = FakeAccountGateway(DeleteAccountOutcome.Deleted),
            sessions = sessions,
            signOut = {
                signOut.signOut()
                sessions.clear()
            },
            clearUserDrafts = clearUserDrafts,
            clearUserReminders = clearUserReminders,
        )
        viewModel.onOpen()
        viewModel.onPasswordChange("Gradus2026!")
        viewModel.onConfirm()
        runCurrent()
        return viewModel
    }

    @Test
    fun `a failing drafts cleanup still clears reminders and signs out`() = runTest {
        val remindersCalls = mutableListOf<String>()
        var signOutCalls = 0

        val viewModel = confirmDeletion(
            signOut = { signOutCalls++ },
            clearUserDrafts = { throw IllegalStateException("drafts failed") },
            clearUserReminders = { userId -> remindersCalls.add(userId) },
        )

        assertEquals(listOf("u1"), remindersCalls)
        assertEquals(1, signOutCalls)
        assertEquals(DeleteAccountState.LoggedOut, viewModel.state)
        assertNull(sessions.current())
    }

    @Test
    fun `a failing reminders cleanup still signs out`() = runTest {
        val draftsCalls = mutableListOf<String>()
        var signOutCalls = 0

        val viewModel = confirmDeletion(
            signOut = { signOutCalls++ },
            clearUserDrafts = { userId -> draftsCalls.add(userId) },
            clearUserReminders = { throw IOException("reminders failed") },
        )

        assertEquals(listOf("u1"), draftsCalls)
        assertEquals(1, signOutCalls)
        assertEquals(DeleteAccountState.LoggedOut, viewModel.state)
        assertNull(sessions.current())
    }

    @Test
    fun `when both cleanups fail it still signs out`() = runTest {
        val attempted = mutableListOf<String>()
        var signOutCalls = 0

        val viewModel = confirmDeletion(
            signOut = { signOutCalls++ },
            clearUserDrafts = { userId ->
                attempted.add("drafts:$userId")
                throw IllegalStateException("drafts failed")
            },
            clearUserReminders = { userId ->
                attempted.add("reminders:$userId")
                throw IOException("reminders failed")
            },
        )

        assertEquals(listOf("drafts:u1", "reminders:u1"), attempted)
        assertEquals(1, signOutCalls)
        assertEquals(DeleteAccountState.LoggedOut, viewModel.state)
        assertNull(sessions.current())
    }

    @Test
    fun `cancellation during drafts cleanup stops before reminders and sign out`() = runTest {
        val remindersCalls = mutableListOf<String>()
        var signOutCalls = 0

        val viewModel = confirmDeletion(
            signOut = { signOutCalls++ },
            clearUserDrafts = { throw CancellationException("cancelled") },
            clearUserReminders = { userId -> remindersCalls.add(userId) },
        )

        assertEquals(emptyList<String>(), remindersCalls)
        assertEquals(0, signOutCalls)
        assertNotEquals(DeleteAccountState.LoggedOut, viewModel.state)
        assertEquals(session, sessions.current())
    }

    @Test
    fun `cancellation during reminders cleanup stops before sign out`() = runTest {
        val draftsCalls = mutableListOf<String>()
        var signOutCalls = 0

        val viewModel = confirmDeletion(
            signOut = { signOutCalls++ },
            clearUserDrafts = { userId -> draftsCalls.add(userId) },
            clearUserReminders = { throw CancellationException("cancelled") },
        )

        assertEquals(listOf("u1"), draftsCalls)
        assertEquals(0, signOutCalls)
        assertNotEquals(DeleteAccountState.LoggedOut, viewModel.state)
        assertEquals(session, sessions.current())
    }
}
