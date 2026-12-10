package com.example.returna.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.returna.data.AppNotification
import com.example.returna.data.Category
import com.example.returna.data.Conversation
import com.example.returna.data.Item
import com.example.returna.data.ItemStatus
import com.example.returna.data.Message
import com.example.returna.data.ReturnaRepository
import com.example.returna.data.remote.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ReportStatus { IDLE, SAVING, DONE }

enum class StartScreen { ONBOARDING, AUTH, HOME }

/** "loaded = false" until we know whether the item exists. */
data class ItemLoadState(val loaded: Boolean, val item: Item?)

sealed interface AuthUiState {
    data object Idle : AuthUiState
    data object Loading : AuthUiState
    data class Error(val message: String) : AuthUiState
    data class CheckEmail(val email: String) : AuthUiState
}

class ReturnaViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ReturnaRepository(application)

    /** False until SUPABASE_URL / SUPABASE_ANON_KEY are set in local.properties. */
    val isConfigured: Boolean = repository.isConfigured

    // ------------------------------------------------------------ Session

    private val _startScreen = MutableStateFlow<StartScreen?>(null)
    /** null while the saved session is being loaded. */
    val startScreen: StateFlow<StartScreen?> = _startScreen.asStateFlow()

    /** The signed-in user (null = signed out). Read directly so navigation never sees a stale value. */
    val session: StateFlow<Session?> = repository.session

    val currentUserId: StateFlow<String?> = repository.session
        .map { it?.userId }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val signedIn: StateFlow<Boolean> = repository.session
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val email: StateFlow<String> = repository.session
        .map { it?.email.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val darkMode: StateFlow<Boolean> = repository.darkMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    // ------------------------------------------------------------- Data

    private val _items = MutableStateFlow<List<Item>>(emptyList())
    val items: StateFlow<List<Item>> = _items.asStateFlow()
    private val missingItemIds = MutableStateFlow<Set<Long>>(emptySet())

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()
    val unreadCount: StateFlow<Int> = _notifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _userName = MutableStateFlow("")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _profileNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val profileNames: StateFlow<Map<String, String>> = _profileNames.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<Message>>(emptyList())
    val chatMessages: StateFlow<List<Message>> = _chatMessages.asStateFlow()
    private val _chatLoaded = MutableStateFlow(false)
    val chatLoaded: StateFlow<Boolean> = _chatLoaded.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()
    private val _conversationsLoading = MutableStateFlow(false)
    val conversationsLoading: StateFlow<Boolean> = _conversationsLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /** Lives in the ViewModel so it survives screen rotation while a post is saving. */
    private val _reportStatus = MutableStateFlow(ReportStatus.IDLE)
    val reportStatus: StateFlow<ReportStatus> = _reportStatus.asStateFlow()

    /** One-off error messages, shown as a snackbar by ReturnaApp. */
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val appVisible = MutableStateFlow(true)
    private var chatJob: Job? = null
    private var activeChatUserId: String? = null

    init {
        viewModelScope.launch {
            repository.restoreSession()
            _startScreen.value = when {
                repository.session.value != null -> StartScreen.HOME
                repository.onboarded.first() -> StartScreen.AUTH
                else -> StartScreen.ONBOARDING
            }
        }

        // While signed in and the app is on screen: load data, then check for new alerts every 15 s.
        viewModelScope.launch {
            combine(currentUserId, appVisible) { id, visible -> id to visible }
                .collectLatest { (userId, visible) ->
                    if (userId == null) {
                        clearUserData()
                        return@collectLatest
                    }
                    if (!visible) return@collectLatest
                    safely(showError = false) { _userName.value = repository.myName() }
                    safely { _items.value = repository.items() }
                    while (isActive) {
                        safely(showError = false) { _notifications.value = repository.notifications() }
                        delay(15_000)
                    }
                }
        }
    }

    /** Called by the UI when the app goes to the background / comes back. */
    fun setAppVisible(visible: Boolean) {
        appVisible.value = visible
    }

    // --------------------------------------------------------------- Auth

    fun signIn(email: String, password: String) {
        if (_authState.value == AuthUiState.Loading) return
        _authState.value = AuthUiState.Loading
        viewModelScope.launch {
            _authState.value = try {
                repository.signIn(email.trim(), password)
                AuthUiState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AuthUiState.Error(e.userMessage())
            }
        }
    }

    fun signUp(name: String, email: String, password: String) {
        if (_authState.value == AuthUiState.Loading) return
        _authState.value = AuthUiState.Loading
        viewModelScope.launch {
            _authState.value = try {
                val signedInNow = repository.signUp(name.trim(), email.trim(), password)
                if (signedInNow) AuthUiState.Idle else AuthUiState.CheckEmail(email.trim())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AuthUiState.Error(e.userMessage())
            }
        }
    }

    fun clearAuthMessage() {
        if (_authState.value != AuthUiState.Loading) _authState.value = AuthUiState.Idle
    }

    fun completeOnboarding() {
        viewModelScope.launch { repository.setOnboarded(true) }
    }

    fun signOut() {
        viewModelScope.launch { repository.signOut() }
    }

    private fun clearUserData() {
        chatJob?.cancel()
        activeChatUserId = null
        _items.value = emptyList()
        _notifications.value = emptyList()
        _conversations.value = emptyList()
        _chatMessages.value = emptyList()
        _userName.value = ""
        missingItemIds.value = emptySet()
    }

    // -------------------------------------------------------------- Items

    fun refresh() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            safely { _items.value = repository.items() }
            safely(showError = false) { _notifications.value = repository.notifications() }
            _isRefreshing.value = false
        }
    }

    fun itemState(id: Long): Flow<ItemLoadState> =
        combine(_items, missingItemIds) { list, missing ->
            val item = list.find { it.id == id }
            ItemLoadState(loaded = item != null || id in missing, item = item)
        }

    /** Makes sure an item (e.g. opened from an alert) is loaded, even if it isn't in the list yet. */
    fun ensureItem(id: Long) {
        if (_items.value.any { it.id == id }) return
        viewModelScope.launch {
            val item = safely { repository.item(id) }
            if (item != null) {
                _items.update { list -> if (list.any { it.id == id }) list else listOf(item) + list }
            } else {
                missingItemIds.update { it + id }
            }
        }
    }

    fun reportItem(
        title: String,
        description: String,
        category: Category,
        status: ItemStatus,
        location: String,
        dateMillis: Long,
        imageUri: Uri?
    ) {
        if (_reportStatus.value == ReportStatus.SAVING) return // ignore double taps
        _reportStatus.value = ReportStatus.SAVING
        viewModelScope.launch {
            val posted = safely {
                repository.reportItem(title, description, category, status, location, dateMillis, imageUri)
                true
            } ?: false
            if (posted) {
                safely { _items.value = repository.items() }
                safely(showError = false) { _notifications.value = repository.notifications() }
                _reportStatus.value = ReportStatus.DONE
            } else {
                _reportStatus.value = ReportStatus.IDLE // the error was shown; the form keeps its content
            }
        }
    }

    /** Called once the Report screen has reacted to a finished post. */
    fun reportHandled() {
        _reportStatus.value = ReportStatus.IDLE
    }

    /** A finished post from an earlier visit (user left while it saved) must not auto-close a new form. */
    fun resetFinishedReport() {
        if (_reportStatus.value == ReportStatus.DONE) _reportStatus.value = ReportStatus.IDLE
    }

    fun markRecovered(item: Item) {
        // Update the screen right away, then save to Supabase.
        _items.update { list -> list.map { if (it.id == item.id) it.copy(status = ItemStatus.CLAIMED) else it } }
        viewModelScope.launch {
            if (safely { repository.markRecovered(item) } == null) {
                safely(showError = false) { _items.value = repository.items() }
            } else {
                safely(showError = false) { _notifications.value = repository.notifications() }
            }
        }
    }

    fun deleteItem(item: Item) {
        _items.update { list -> list.filterNot { it.id == item.id } }
        missingItemIds.update { it + item.id }
        viewModelScope.launch {
            if (safely { repository.deleteItem(item) } == null) {
                missingItemIds.update { it - item.id }
                safely(showError = false) { _items.value = repository.items() }
            }
        }
    }

    // ------------------------------------------------------------ Profile

    fun setUserName(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            if (safely { repository.updateMyName(clean) } != null) {
                _userName.value = clean
                safely(showError = false) { _items.value = repository.items() }
            }
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkMode(enabled) }
    }

    /** Loads display names for these users (for chat titles). */
    fun loadNames(ids: Collection<String>) {
        val missing = ids.filterNot { it in _profileNames.value }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val names = safely(showError = false) { repository.profileNames(missing) } ?: return@launch
            _profileNames.update { it + names }
        }
    }

    // --------------------------------------------------------------- Chat

    /** Starts showing a chat and checks for new messages every 3 seconds while it's open. */
    fun openChat(userId: String) {
        activeChatUserId = userId
        _chatMessages.value = emptyList()
        _chatLoaded.value = false
        loadNames(listOf(userId))
        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            var incomingSeen = -1
            while (isActive) {
                val messages = safely(showError = false) { repository.conversation(userId) }
                if (messages != null && activeChatUserId == userId) {
                    _chatMessages.value = messages
                    _chatLoaded.value = true
                    val incoming = messages.count { !it.fromMe }
                    if (incoming != incomingSeen) {
                        // You're looking at these messages, so their alerts count as read.
                        incomingSeen = incoming
                        safely(showError = false) { repository.markChatRead(userId) }
                        _notifications.update { list ->
                            list.map { if (it.chatUserId == userId) it.copy(isRead = true) else it }
                        }
                    }
                } else if (messages == null) {
                    _chatLoaded.value = true
                }
                delay(3_000)
            }
        }
    }

    fun closeChat(userId: String) {
        if (activeChatUserId == userId) {
            activeChatUserId = null
            chatJob?.cancel()
        }
    }

    fun sendMessage(userId: String, text: String) {
        viewModelScope.launch {
            if (safely { repository.sendMessage(userId, text) } != null && activeChatUserId == userId) {
                safely(showError = false) { _chatMessages.value = repository.conversation(userId) }
            }
        }
    }

    fun refreshConversations() {
        viewModelScope.launch {
            _conversationsLoading.value = true
            safely { _conversations.value = repository.conversations() }
            _conversationsLoading.value = false
        }
    }

    // ------------------------------------------------------ Notifications

    fun markRead(id: Long) {
        _notifications.update { list -> list.map { if (it.id == id) it.copy(isRead = true) else it } }
        viewModelScope.launch { safely(showError = false) { repository.markRead(id) } }
    }

    fun markAllRead() {
        _notifications.update { list -> list.map { it.copy(isRead = true) } }
        viewModelScope.launch { safely { repository.markAllRead() } }
    }

    fun deleteNotification(id: Long) {
        _notifications.update { list -> list.filterNot { it.id == id } }
        viewModelScope.launch {
            if (safely { repository.deleteNotification(id) } == null) {
                safely(showError = false) { _notifications.value = repository.notifications() }
            }
        }
    }

    // ------------------------------------------------------------ Helpers

    /** Runs a cloud call; on failure shows a friendly message (optional) and returns null. */
    private suspend fun <T> safely(showError: Boolean = true, block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (showError) _errors.tryEmit(e.userMessage())
            null
        }

    private fun Exception.userMessage(): String = message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."
}
