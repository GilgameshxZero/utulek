package com.gilgamesh.cardem

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val STOCK_ID = "default"

private fun shortError(error: String?): String =
    error.orEmpty().lineSequence().firstOrNull()?.trim().orEmpty().take(120)

private fun normalizeHex(value: String): String =
    value.trim().replace(":", "").replace(" ", "").replace("-", "").uppercase()

@Composable
private fun ProfileListScreen(
    state: ProfileState?,
    loading: Boolean,
    loadError: String?,
    switching: Boolean,
    status: String?,
    actionError: Pair<String, String>?,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onActivate: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    Scaffold(
        topBar = {
            AppTopBar(
                title = "cardem",
                actions = {
                    TopBarAction("+", "Add profile", onAdd)
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState, enabled = false)
                .pagedScroll(scrollState),
        ) {
            if (loading && state == null) {
                NoteText("Loading\u2026")
            } else if (loadError != null) {
                StatusNote("Root unavailable", loadError)
                ActionRow("Retry", null, enabled = true, onAction = onRetry)
            } else if (state != null) {
                SectionHeader("Profiles")
                if (switching) {
                    NoteText(status ?: "Switching\u2026")
                } else if (actionError != null) {
                    StatusNote(actionError.first, actionError.second)
                } else if (!status.isNullOrBlank()) {
                    NoteText(status)
                }
                val isStock = state.activeId == STOCK_ID
                CompoundRow(
                    title = "Stock",
                    subtitle = "Stock NFC configuration",
                    trailing = if (isStock) "\u2713" else null,
                    enabled = !switching,
                    onClick = { onActivate(STOCK_ID) },
                )
                for (profile in state.profiles) {
                    val active = state.activeId == profile.id || state.activeId == profile.name
                    CompoundRow(
                        title = profile.name,
                        subtitle = "UID ${profile.uid} \u00b7 ATQA ${profile.atqa} \u00b7 SAK ${profile.sak}",
                        trailing = if (active) "\u2713" else null,
                        enabled = !switching,
                        onClick = { onActivate(profile.id) },
                    )
                }
            }
            Text(
                "cardem 0.1.3",
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun AddProfileScreen(
    name: String,
    onNameChange: (String) -> Unit,
    uid: String,
    onUidChange: (String) -> Unit,
    atqa: String,
    onAtqaChange: (String) -> Unit,
    sak: String,
    onSakChange: (String) -> Unit,
    saving: Boolean,
    error: Pair<String, String>?,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    val scrollState = rememberScrollState()
    BackHandler(enabled = !saving) { onBack() }
    Scaffold(
        topBar = {
            AppTopBar(title = "New profile", onBack = if (saving) null else onBack)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState, enabled = false)
                .pagedScroll(scrollState),
        ) {
            Column(Modifier.padding(horizontal = ScreenPadding)) {
                FormField(
                    value = name,
                    onValueChange = onNameChange,
                    label = "Name",
                    placeholder = "Office badge",
                )
                FormField(
                    value = uid,
                    onValueChange = onUidChange,
                    label = "UID",
                    placeholder = "Hex, 4/7/10 bytes",
                )
                FormField(
                    value = atqa,
                    onValueChange = onAtqaChange,
                    label = "ATQA",
                    placeholder = "0400",
                )
                FormField(
                    value = sak,
                    onValueChange = onSakChange,
                    label = "SAK",
                    placeholder = "28",
                )
            }
            NoteText("SAK 28 for MIFARE + ISO-DEP.")
            if (error != null) {
                ErrorLine(error.first, error.second)
            }
            ActionRow(
                label = "Add profile",
                result = if (saving) "Adding\u2026" else null,
                enabled = !saving,
                onAction = onSave,
            )
        }
    }
}

@Composable
private fun CardemApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var screen by rememberSaveable { mutableStateOf("list") }
    var state by remember { mutableStateOf<ProfileState?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var switching by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<Pair<String, String>?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    var name by rememberSaveable { mutableStateOf("") }
    var uid by rememberSaveable { mutableStateOf("") }
    var atqa by rememberSaveable { mutableStateOf("0400") }
    var sak by rememberSaveable { mutableStateOf("28") }
    var saving by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf<Pair<String, String>?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refresh) {
        loading = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val first = CardCtl.loadState()
                val seeded = context.getSharedPreferences("cardem", Context.MODE_PRIVATE)
                    .getBoolean("seeded", false)
                if (!seeded) {
                    val updated = if (first.profiles.none { it.id == "WeWork" || it.name == "WeWork" }) {
                        CardCtl.ensureWeWork()
                        CardCtl.loadState()
                    } else {
                        first
                    }
                    context.getSharedPreferences("cardem", Context.MODE_PRIVATE)
                        .edit().putBoolean("seeded", true).apply()
                    updated
                } else {
                    first
                }
            }
        }
        result.onSuccess {
            state = it
            loadError = null
        }.onFailure {
            loadError = shortError(it.message)
        }
        loading = false
    }

    fun openAddScreen() {
        name = ""
        uid = ""
        atqa = "0400"
        sak = "28"
        addError = null
        saving = false
        screen = "add"
    }

    fun activate(id: String, displayName: String) {
        if (switching) return
        switching = true
        actionError = null
        status = "Switching\u2026"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CardCtl.useProfile(id) }
            }
            if (result.isSuccess) {
                val reload = withContext(Dispatchers.IO) {
                    runCatching { CardCtl.loadState() }
                }
                reload.onSuccess { state = it }
                status = null
            } else {
                actionError = "Switch failed" to shortError(result.exceptionOrNull()?.message)
                status = null
            }
            switching = false
        }
    }

    fun saveProfile() {
        if (saving) return
        val n = name.trim()
        val u = normalizeHex(uid)
        val a = normalizeHex(atqa)
        val s = normalizeHex(sak)
        val validation = when {
            n.isEmpty() -> "Enter a profile name."
            !Regex("[A-Za-z0-9._-]+").matches(n) -> "Name: letters, digits, . _ -"
            u.isEmpty() -> "UID: enter hex."
            !Regex("[0-9A-F]+").matches(u) -> "UID: hex only."
            u.length !in setOf(8, 14, 20) -> "UID: 4, 7, or 10 bytes."
            !Regex("[0-9A-F]+").matches(a) || a.length != 4 -> "ATQA: 4 hex digits."
            !Regex("[0-9A-F]+").matches(s) || s.length != 2 -> "SAK: 2 hex digits."
            else -> null
        }
        if (validation != null) {
            addError = "Not added" to validation
            return
        }
        saving = true
        addError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CardCtl.addProfile(n, u, a, s) }
            }
            if (result.isSuccess) {
                saving = false
                screen = "list"
                status = null
                refresh++
            } else {
                addError = "Not added" to shortError(result.exceptionOrNull()?.message)
                saving = false
            }
        }
    }

    CardemTheme {
        if (screen == "add") {
            AddProfileScreen(
                name = name,
                onNameChange = { name = it; addError = null },
                uid = uid,
                onUidChange = { uid = it; addError = null },
                atqa = atqa,
                onAtqaChange = { atqa = it; addError = null },
                sak = sak,
                onSakChange = { sak = it; addError = null },
                saving = saving,
                error = addError,
                onBack = { screen = "list" },
                onSave = ::saveProfile,
            )
        } else {
            ProfileListScreen(
                state = state,
                loading = loading,
                loadError = loadError,
                switching = switching,
                status = status,
                actionError = actionError,
                onRetry = {
                    loadError = null
                    refresh++
                },
                onAdd = ::openAddScreen,
                onActivate = { id ->
                    val display = if (id == STOCK_ID) "Stock" else {
                        state?.profiles?.firstOrNull { it.id == id }?.name ?: id
                    }
                    activate(id, display)
                },
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CardemApp() }
    }
}
