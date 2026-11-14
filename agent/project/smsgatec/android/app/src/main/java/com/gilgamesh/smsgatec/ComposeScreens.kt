package com.gilgamesh.smsgatec

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalEink.current
    val config = state.config
    var reconcile by remember(config.reconcileSeconds) { mutableStateOf(config.reconcileSeconds.toString()) }
    var timeout by remember(config.timeoutSeconds) { mutableStateOf(config.timeoutSeconds.toString()) }
    var error by remember { mutableStateOf("") }
    var accountMenu by remember { mutableStateOf<String?>(null) }

    fun commit() {
        val reconcileValue = reconcile.toIntOrNull()
        val timeoutValue = timeout.toIntOrNull()
        if (reconcileValue == null || timeoutValue == null) {
            error = "Intervals and timeout must be numbers"
            return
        }
        val next = config.copy(
            reconcileSeconds = reconcileValue,
            timeoutSeconds = timeoutValue,
        )
        error = vm.saveSettings(next) ?: ""
    }

    BackHandler(enabled = true) { commit() }

    Column(Modifier.fillMaxSize()) {
        EinkTopBar(
            title = "Settings",
            onBack = { commit() },
        )
        FormError(error)
        EinkScrollColumn(paged = state.config.pagedScrolling, modifier = Modifier.weight(1f)) {
            EinkSection("Accounts", addLabel = "Add account") {
                vm.openScreen(Screen.AccountEditor(null))
            }
            for ((index, account) in state.accounts.withIndex()) {
                EinkItemRow(
                    title = account.name,
                    subtitle = buildString {
                        append(account.server)
                        if (account.id == config.activeAccount) append(" · current")
                    },
                    onClick = { vm.openScreen(Screen.AccountEditor(account.id)) },
                    trailing = {
                        Box {
                            IconAction(
                                R.drawable.ic_more_vert,
                                "Account actions",
                                width = 36.dp,
                                height = 36.dp,
                            ) { accountMenu = account.id }
                            EinkMenu(
                                expanded = accountMenu == account.id,
                                onDismissRequest = { accountMenu = null },
                            ) {
                                if (index > 0) {
                                    EinkMenuItem("Move up") {
                                        accountMenu = null
                                        vm.moveAccount(account.id, -1)
                                    }
                                }
                                if (index < state.accounts.lastIndex) {
                                    EinkMenuItem("Move down") {
                                        accountMenu = null
                                        vm.moveAccount(account.id, 1)
                                    }
                                }
                                if (state.accounts.size > 1) {
                                    EinkMenuItem("Remove") {
                                        accountMenu = null
                                        error = vm.deleteAccount(account.id) ?: ""
                                    }
                                }
                            }
                        }
                    },
                )
            }
            EinkSection("Updates")
            FormField("Reconcile seconds (60–86400)", reconcile, { reconcile = it }, numeric = true)
            FormField("Timeout seconds (3–120)", timeout, { timeout = it }, numeric = true)
            EinkSection("Appearance")
            SectionRow(
                "Theme",
                value = when (config.theme) {
                    "dark" -> "Dark"
                    "light" -> "Light"
                    else -> "Auto"
                },
                onClick = {
                    val next = when (config.theme) {
                        "auto" -> "light"
                        "light" -> "dark"
                        else -> "auto"
                    }
                    vm.setTheme(next)
                },
            )
            SectionRow(
                "Scrolling",
                value = if (config.pagedScrolling) "Paged" else "Smooth",
                onClick = { vm.togglePagedScrolling() },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${state.messageCount} messages · ${state.contactCount} contacts · v${BuildConfig.VERSION_NAME}",
                color = palette.fg,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 4.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun AccountEditorScreen(vm: AppViewModel, state: UiState, id: String?) {
    val palette = LocalEink.current
    val existing = state.accounts.firstOrNull { it.id == id }
    var name by remember(id) { mutableStateOf(existing?.name ?: "") }
    var server by remember(id) { mutableStateOf(existing?.server ?: "http://") }
    var username by remember(id) { mutableStateOf(existing?.username ?: "") }
    var password by remember(id) { mutableStateOf("") }
    var showPassword by remember(id) { mutableStateOf(false) }
    var error by remember(id) { mutableStateOf("") }
    var testResult by remember(id) { mutableStateOf("") }

    fun commit() {
        val result = vm.saveAccount(id, name, server, username, password)
        if (result != null) {
            error = result
        } else {
            vm.openScreen(Screen.Settings)
        }
    }

    fun commitOrDiscard() {
        if (existing == null && name.isBlank() && username.isBlank() && password.isBlank() &&
            (server.isBlank() || server == "http://")
        ) {
            vm.back()
        } else {
            commit()
        }
    }

    BackHandler(enabled = true) { commitOrDiscard() }

    Column(Modifier.fillMaxSize()) {
        EinkTopBar(
            title = if (existing == null) "New account" else "Edit account",
            onBack = { commitOrDiscard() },
        )
        FormError(error)
        EinkScrollColumn(paged = state.config.pagedScrolling, modifier = Modifier.weight(1f)) {
            FormField("Name", name, { name = it }, placeholder = "Android phone")
            FormField("Server", server, { server = it }, placeholder = "http://127.0.0.1:8080")
            FormField("Username", username, { username = it })
            FormField(
                "Password", password, { password = it }, secret = !showPassword,
                placeholder = if (existing != null) "Leave blank to keep the current password" else "",
                trailing = {
                    Box(
                        Modifier.size(24.dp).clickable { showPassword = !showPassword },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(
                                if (showPassword) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                            ),
                            contentDescription = if (showPassword) "Hide password" else "Show password",
                            tint = palette.fg,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
            )
            if (existing != null) {
                Text(
                    "Leave the password blank to keep the one stored on this device.",
                    color = palette.fg,
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 4.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .border(1.dp, palette.fg)
                        .clickable {
                            val candidate = Account(
                                id = id ?: "test",
                                name = name,
                                server = server.trim().trimEnd('/'),
                                username = username.trim(),
                            )
                            testResult = "Testing…"
                            vm.testAccount(candidate, password) { result -> testResult = result }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("Test connection", color = palette.fg, fontSize = 16.sp)
                }
                if (testResult.isNotEmpty()) {
                    Text(
                        text = testResult,
                        color = palette.fg,
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
