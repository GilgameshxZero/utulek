package com.gilgamesh.maildirt

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

@Serializable
enum class FolderRole { INBOX, ARCHIVE, SENT, POSTPONED, OTHER }

@Serializable
enum class AuthMode { STANDARD, XOAUTH2 }

@Serializable
enum class SmtpSecurity { STARTTLS, SSL, NONE }

@Serializable
enum class MimePreference { PLAIN, HTML }

@Serializable
data class SenderIdentity(
    val id: String,
    val email: String,
    val displayName: String = "",
    val signature: String = "",
    val authMode: AuthMode = AuthMode.STANDARD,
    val smtpHost: String = "",
    val smtpPort: Int = 587,
    val security: SmtpSecurity = SmtpSecurity.STARTTLS,
    val username: String = "",
    val tokenFilePath: String = "",
)

val SenderIdentity.displayLabel: String
    get() = if (displayName.isBlank()) email else "$displayName <$email>"

@Serializable
data class MaildirFolder(
    val id: String,
    val path: String,
    val role: FolderRole = FolderRole.OTHER,
    // Full role set for multi-role maildirs. `role` stays the legacy primary so older
    // configs (and this app before the upgrade) still read one meaningful role.
    val roles: List<FolderRole> = emptyList(),
    // INBOX is gone; each maildir opts in to new-mail notifications instead.
    val notifyOnNew: Boolean = false,
) {
    val allRoles: Set<FolderRole>
        get() {
            val set = if (roles.isEmpty()) setOf(role) else roles.toSet()
            return (set - FolderRole.OTHER).ifEmpty { setOf(FolderRole.OTHER) }
        }

    fun hasRole(role: FolderRole): Boolean = role in allRoles
}

fun primaryRole(roles: Set<FolderRole>): FolderRole =
    FolderRole.values().firstOrNull { it != FolderRole.OTHER && it in roles } ?: FolderRole.OTHER

fun MaildirFolder.withRoles(roles: Set<FolderRole>): MaildirFolder {
    val clean = roles.ifEmpty { setOf(FolderRole.OTHER) }
    return copy(role = primaryRole(clean), roles = clean.toList())
}

val MaildirFolder.displayName: String
    get() {
        val base = File(path).name
        return base.removeSuffix(".maildir").ifBlank { base }.ifBlank { path }
    }

@Serializable
data class AppConfig(
    val folders: List<MaildirFolder> = emptyList(),
    val selectedFolderId: String? = null,
    val pagedScrolling: Boolean = true,
    val searchBody: Boolean = false,
    val identities: List<SenderIdentity> = emptyList(),
    val defaultIdentityId: String? = null,
    val defaultReplyAll: Boolean = true,
    val configVersion: Int = 0,
    val notifySound: Boolean = true,
    val notifyShowContent: Boolean = true,
    val notifyPollSeconds: Int = 3600,
    val loadRemoteImages: Boolean = true,
    val imageCacheMb: Int = 64,
    val defaultMime: MimePreference = MimePreference.PLAIN,
)

class ConfigStore(context: Context) {
    private val file = File(context.filesDir, "config.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun load(): AppConfig {
        val loaded = runCatching {
            if (file.exists()) json.decodeFromString(AppConfig.serializer(), file.readText())
            else AppConfig()
        }.getOrDefault(AppConfig())
        var migrated = loaded
        if (migrated.configVersion < 1) {
            migrated = migrated.copy(defaultReplyAll = true, configVersion = 1)
        }
        if (migrated.configVersion < 2) {
            var folders = migrated.folders.map { it.withRoles(it.allRoles) }
            if (folders.none { it.hasRole(FolderRole.SENT) }) {
                val archiveIndex = folders.indexOfFirst { it.hasRole(FolderRole.ARCHIVE) }
                if (archiveIndex >= 0) {
                    folders = folders.mapIndexed { index, folder ->
                        if (index == archiveIndex) {
                            folder.withRoles(folder.allRoles + FolderRole.SENT)
                        } else {
                            folder
                        }
                    }
                }
            }
            migrated = migrated.copy(folders = folders, configVersion = 2)
        }
        if (migrated.configVersion < 3) {
            // The INBOX role became a per-maildir notification flag.
            val folders = migrated.folders.map { folder ->
                val hadInbox = folder.hasRole(FolderRole.INBOX)
                if (!hadInbox && !folder.allRoles.contains(FolderRole.INBOX)) {
                    folder
                } else {
                    val remaining = folder.allRoles - FolderRole.INBOX
                    folder.withRoles(remaining.ifEmpty { setOf(FolderRole.OTHER) })
                        .copy(notifyOnNew = folder.notifyOnNew || hadInbox)
                }
            }
            migrated = migrated.copy(folders = folders, configVersion = 3)
        }
        if (migrated.configVersion != loaded.configVersion) runCatching { save(migrated) }
        return migrated
    }

    fun save(config: AppConfig) {
        file.parentFile?.mkdirs()
        val text = json.encodeToString(AppConfig.serializer(), config)
        val tmp = File(file.parentFile, "config.json.tmp")
        tmp.writeText(text)
        runCatching {
            Files.move(
                tmp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        }.onFailure {
            runCatching {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }
}
