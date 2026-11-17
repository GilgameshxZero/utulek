# Codex and Kimi Code transcript cleanup

Remove conversation transcripts for both CLIs on a machine with the usual per-user layout. Most data lives under `$HOME/.codex` (often 2+ GB, mostly binaries) and `$HOME/.kimi-code` (a few hundred MB, mostly binaries). Deleting transcripts is irreversible; confirm the intended scope before removing anything.

## What counts as what

| Data | Codex | Kimi Code |
| --- | --- | --- |
| Conversation transcripts | `sessions/` (JSONL rollouts), `thread_history_1.sqlite`, `state_5.sqlite` thread tables | `sessions/` (one dir per session), `file-history/` |
| Prompt / command history | `history.jsonl`, `session_index.jsonl` | `user-history/`, `session_index.jsonl` |
| Logs | `logs_2.sqlite` (+ `-wal`/`-shm`), `log/` | `logs/`, `telemetry/` |
| Caches | `cache/`, `.tmp/`, `tmp/`, `models_cache.json` | `cache/`, `~/.cache/kimi-code/` |
| Leave alone by default | `config.toml`, `auth.json`, `skills/`, `plugins/`, `packages/`, `goals_*.sqlite`, `memories_*.sqlite`, `queue_*.sqlite` | `config.toml`, `tui.toml`, `bin/`, `projects.json`, `workspaces.json`, `workspace-trust/`, `locks/` |

`packages/` and `bin/` hold the installed binaries and dominate directory size; deleting them forces a reinstall. Delete `auth.json` / `config.toml` only for a full app-data wipe, which also requires re-login and reconfiguration.

## Pre-flight

* List what exists and its size before deciding:
  * `du -sh ~/.codex ~/.kimi-code ~/.cache/kimi-code 2>/dev/null`
  * `du -sh ~/.codex/* ~/.codex/.[!.]* 2>/dev/null | sort -h`
* Look for alternate stores: `find ~ -maxdepth 3 \( -iname '*codex*' -o -iname '*kimi*' \) -not -path '*/main.syncthing/*' 2>/dev/null`
* Check for live processes: `pgrep -af 'codex|kimi'`. Unlinking files under a running app is safe on Linux/macOS, but the app will recreate indexes/logs and may log errors until restarted. For a guaranteed clean slate, quit both apps first; if `codex resume` or another Codex thread matters, ask before killing it.
* When the cleanup is run from inside a Kimi Code session, that session's own directory is under `~/.kimi-code/sessions/`. Preserve the newest session directory unless the user wants live data removed too; otherwise the running agent loses its transcript/log target.

## Scope options

1. Transcripts only: sessions, thread history/state, prompt history, indexes, Kimi file history.
2. Transcripts + logs and caches: adds the log DBs, `log/`, caches, temp dirs, Kimi telemetry and `~/.cache/kimi-code`.
3. Full app-data wipe: everything except `packages/` and `bin/`, including config and auth.

Default to option 2 when asked for "all transcripts" and the user does not need history or logs. Use option 1 when config/auth must survive untouched.

## Deletion

Set the roots first so the commands work on any machine:

```
CODEX_HOME="${CODEX_HOME:-$HOME/.codex}"
KIMI_HOME="${KIMI_HOME:-$HOME/.kimi-code}"
```

Codex transcripts, state, logs and caches:

```
rm -rf "$CODEX_HOME/sessions"
rm -f "$CODEX_HOME"/thread_history_*.sqlite "$CODEX_HOME/history.jsonl" "$CODEX_HOME/session_index.jsonl" "$CODEX_HOME/session_index.jsonl.lock"
rm -f "$CODEX_HOME"/logs_*.sqlite* "$CODEX_HOME"/state_*.sqlite*
rm -rf "$CODEX_HOME/log" "$CODEX_HOME/cache" "$CODEX_HOME/.tmp" "$CODEX_HOME/tmp"
rm -f "$CODEX_HOME/models_cache.json"
```

Kimi Code, preserving the most recent session (adjust or drop `CUR` for a complete removal):

```
CUR=$(ls -dt "$KIMI_HOME"/sessions/*/*/ 2>/dev/null | head -1); CUR=${CUR%/}
[ -n "$CUR" ] && find "$KIMI_HOME/sessions" -mindepth 2 -maxdepth 2 -type d ! -path "$CUR" -exec rm -rf {} +
rm -rf "$KIMI_HOME/sessions/.index-cache"
rm -f "$KIMI_HOME/session_index.jsonl"
rm -rf "$KIMI_HOME/user-history" "$KIMI_HOME/file-history" "$KIMI_HOME/logs" "$KIMI_HOME/cache" "$KIMI_HOME/telemetry"
rm -rf "$HOME/.cache/kimi-code"
```

If the Kimi workspace has a single session, `CUR` resolves to it and nothing is deleted from `sessions/`; remove the session directory explicitly to include it.

## Verify

* `du -sh "$CODEX_HOME" "$KIMI_HOME"` — Codex should be down to binaries/config (roughly 2 GB if `packages/` remains); Kimi roughly `bin/` plus the preserved session.
* `find "$CODEX_HOME" "$KIMI_HOME" -type f \( -name '*.jsonl' -o -name '*sqlite*' -o -name '*.log' \)` — remaining hits should be config/state files, preserved current-session logs and app-server stderr logs, not transcripts.
* Restart both apps to let them recreate clean indexes and state DBs.

## Notes

* macOS uses the same `$HOME` paths. On Windows the roots are `%USERPROFILE%\.codex` and `%USERPROFILE%\.kimi-code`; use PowerShell `Remove-Item -Recurse -Force`.
* `state_*.sqlite` also holds projects, read receipts and enrollments. Deleting it is the reliable way to drop all thread data, but it resets that app state; the app recreates the schema on next start.
* `memories_*.sqlite` can contain conversation-derived notes. Treat it as transcript-adjacent and delete it only if the user wants memory gone too.
* Never run `git status`/`git diff` as part of this procedure; workspace instructions may forbid index refresh.
