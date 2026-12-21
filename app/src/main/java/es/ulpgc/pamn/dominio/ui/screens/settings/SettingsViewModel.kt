package es.ulpgc.pamn.dominio.ui.screens.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.dominio.account.AccountGateway
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.reminder.ChangeReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ChangeReminderTime
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettingsStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.data.session.SessionSignOut
import es.ulpgc.pamn.dominio.data.settings.LanguageSetting
import es.ulpgc.pamn.dominio.settings.AppLanguage
import es.ulpgc.pamn.dominio.settings.AppSettings
import es.ulpgc.pamn.dominio.settings.SettingsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Preferencias combinadas que muestra Ajustes: las del dispositivo (SettingsStore) y las de
// recordatorios de la cuenta activa (ReminderSettingsStore).
data class SettingsPreferences(
    val app: AppSettings = AppSettings(),
    val reminders: ReminderSettings = ReminderSettings.DEFAULT,
)

// Ajustes (ajustes.md, tarea 6; D3/D4): el perfil sale de la sesión guardada, el modo oscuro y
// etiquetas del dispositivo de SettingsStore, y el algoritmo/hora de recordatorios de la cuenta
// activa vía ReminderSettingsStore.
class SettingsViewModel(
    private val accounts: AccountGateway,
    private val sessions: SessionStore,
    private val settings: SettingsStore,
    private val reminderSettings: ReminderSettingsStore,
    private val languages: LanguageSetting,
    private val changeReminderAlgorithm: ChangeReminderAlgorithm,
    private val changeReminderTime: ChangeReminderTime,
    private val signOut: SessionSignOut = SessionSignOut { sessions.clear() },
) : ViewModel() {

    companion object {
        fun factory(
            accounts: AccountGateway,
            sessions: SessionStore,
            settings: SettingsStore,
            reminderSettings: ReminderSettingsStore,
            languages: LanguageSetting,
            changeReminderAlgorithm: ChangeReminderAlgorithm,
            changeReminderTime: ChangeReminderTime,
            signOut: SessionSignOut,
        ) = viewModelFactory {
            initializer {
                SettingsViewModel(
                    accounts = accounts,
                    sessions = sessions,
                    settings = settings,
                    reminderSettings = reminderSettings,
                    languages = languages,
                    changeReminderAlgorithm = changeReminderAlgorithm,
                    changeReminderTime = changeReminderTime,
                    signOut = signOut,
                )
            }
        }
    }

    var state by mutableStateOf<SettingsState>(SettingsState.Loading)
        private set

    // watchForUser lee sessions.current() una sola vez al empezar a colectar y no reacciona a
    // cambios de sesión posteriores; este flujo reinicia la suscripción solo cuando cambia el
    // userId (login, logout o cambio de cuenta), evitando arrastrar los datos de la cuenta previa.
    private val activeUserId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val accountReminders: Flow<ReminderSettings> = activeUserId.flatMapLatest { userId ->
        if (userId == null) flowOf(ReminderSettings.DEFAULT)
        else reminderSettings.settings().onStart { emit(ReminderSettings.DEFAULT) }
    }

    // Combina las preferencias del dispositivo con las de recordatorios de la cuenta activa.
    // Usa SharingStarted.Eagerly igual que StartViewModel.
    val preferences: StateFlow<SettingsPreferences> = combine(
        settings.settings,
        accountReminders,
        ::SettingsPreferences,
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SettingsPreferences(app = settings.settings.value),
    )

    init {
        viewModelScope.launch {
            val session = sessions.current()
            activeUserId.value = session?.account?.id
            state = session?.let { SettingsState.Ready(it.account) } ?: SettingsState.LoggedOut
        }
    }

    // Al volver a Ajustes (p. ej. desde «Editar perfil»): se vuelve a leer la sesión para enseñar el
    // nombre nuevo o cambiar de cuenta si varió. Si se está cerrando la sesión, no se toca nada.
    fun onResume() {
        if (!isIdle) return
        viewModelScope.launch {
            val session = sessions.current()
            if (!isIdle) return@launch
            if (session != null) {
                state = SettingsState.Ready(session.account)
                activeUserId.value = session.account.id
            } else {
                activeUserId.value = null
            }
        }
    }

    // Con el perfil cargado y sin cerrar sesión.
    private val isIdle: Boolean get() = (state as? SettingsState.Ready)?.loggingOut == false

    // ── Idioma (fase 3, decisiones O, S y V) ──

    // El idioma de la app ahora y si se puede elegir (Android 13+).
    var language by mutableStateOf(languages.current())
        private set
    val canChooseLanguage: Boolean get() = languages.canChooseLanguage

    // La elección de idioma abierta. Vive aquí para que girar el móvil no la cierre.
    var languagePickerOpen by mutableStateOf(false)
        private set

    fun onOpenLanguage() {
        if (canChooseLanguage) languagePickerOpen = true
    }

    fun onDismissLanguage() {
        languagePickerOpen = false
    }

    // Elegir el que ya estaba no hace nada: cambiarlo vuelve a crear toda la pantalla.
    fun onLanguageChosen(chosen: AppLanguage) {
        if (!canChooseLanguage) return
        languagePickerOpen = false
        if (chosen == language) return
        language = chosen
        languages.choose(chosen)
    }

    // ── Recordatorios (recordatorios.md, paso 5; sincronizacion-preferencias-recordatorios.md, D4) ──

    // El diálogo de recordatorios abierto (o null). Un solo estado: solo cabe uno a la vez, y vive aquí
    // para que girar el móvil no lo cierre. Lo elegido se lee de `preferences`: no se guarda copia.
    var reminderPicker by mutableStateOf<ReminderPicker?>(null)
        private set

    fun onOpenReminderPicker(picker: ReminderPicker) {
        reminderPicker = picker
    }

    fun onDismissReminderPicker() {
        reminderPicker = null
    }

    // Cambiar el algoritmo no mueve fechas: se guarda por cuenta y pide sync solo si cambió.
    fun onReminderAlgorithmChosen(chosen: ReminderAlgorithm) {
        reminderPicker = null
        viewModelScope.launch { changeReminderAlgorithm.change(chosen) }
    }

    // La hora siempre por el caso de uso: guarda, mueve los recordatorios, reprograma y pide sync.
    fun onReminderTimeChosen(chosen: ReminderTime) {
        reminderPicker = null
        viewModelScope.launch { changeReminderTime.change(chosen) }
    }

    // Decisión B: al tocar el interruptor, el modo queda fijado y se recuerda.
    fun onDarkModeChange(dark: Boolean) {
        viewModelScope.launch { settings.setDarkMode(dark) }
    }

    // Decisión C: sin confirmación, y la sesión se borra del móvil aunque el servidor no responda
    // (el usuario quiere salir; la del servidor caduca sola). Solo una vez: los toques de más se ignoran.
    fun onLogOut() {
        val current = state as? SettingsState.Ready ?: return
        if (current.loggingOut) return
        state = current.copy(loggingOut = true)
        viewModelScope.launch {
            sessions.current()?.let { accounts.logOut(it) }
            signOut.signOut()
            activeUserId.value = null
            state = SettingsState.LoggedOut
        }
    }
}
