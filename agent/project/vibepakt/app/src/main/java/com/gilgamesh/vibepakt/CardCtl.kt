package com.gilgamesh.vibepakt

data class CardProfile(
    val id: String,
    val name: String,
    val uid: String,
    val atqa: String,
    val sak: String,
)

data class ProfileState(
    val activeId: String,
    val profiles: List<CardProfile>,
)

object CardCtl {
    private const val CARDCTL = "/data/adb/nfc_cards/cardctl"

    fun loadState(): ProfileState {
        val output = RootShell.run("$CARDCTL dump", timeoutSeconds = 20)
        var active = "default"
        val profiles = mutableListOf<CardProfile>()
        for (line in output.lineSequence()) {
            val parts = line.split('\t')
            when (parts.firstOrNull()) {
                "active" -> if (parts.size >= 2) active = parts[1]
                "profile" -> if (parts.size >= 6) {
                    profiles += CardProfile(
                        id = parts[1],
                        name = parts[2].ifBlank { parts[1] },
                        uid = parts[3],
                        atqa = parts[4],
                        sak = parts[5],
                    )
                }
            }
        }
        return ProfileState(active, profiles.sortedBy { it.name.lowercase() })
    }

    fun ensureWeWork(state: ProfileState): Boolean {
        if (state.profiles.any { it.id == "WeWork" || it.name == "WeWork" }) return false
        RootShell.run("$CARDCTL add WeWork 3C536508 0400 28", timeoutSeconds = 20)
        return true
    }

    fun useProfile(id: String) {
        RootShell.run("$CARDCTL use ${RootShell.quote(id)}", timeoutSeconds = 75)
    }

    fun addProfile(name: String, uid: String, atqa: String, sak: String) {
        RootShell.run(
            "$CARDCTL add ${RootShell.quote(name)} ${RootShell.quote(uid)} " +
                "${RootShell.quote(atqa)} ${RootShell.quote(sak)}",
            timeoutSeconds = 20,
        )
    }

    fun removeProfile(id: String) {
        val state = loadState()
        val active = state.activeId == id ||
            state.profiles.any { it.id == id && it.name == state.activeId }
        if (active) {
            useProfile("default")
        }
        RootShell.run("$CARDCTL remove ${RootShell.quote(id)}", timeoutSeconds = 20)
    }
}
