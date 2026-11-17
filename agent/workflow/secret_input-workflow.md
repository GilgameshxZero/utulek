# Secret input (passwords, passphrases, tokens)

Standing user preference: when a task needs a secret from the user, ask for it with a **graphical dialog**, never as a chat message.

* The secret must not appear in the transcript. Do not use `AskUserQuestion` free-text, `read`, or any other path that echoes the value into agent output.
* Write it straight from the dialog into a `0700` temp directory inside the task's `.obj/` folder, use it, then delete it.
* Confirm the value was captured only by reporting byte count or dialog exit status, never the content.

## Recipe (zenity)

```
cd .obj/<task> && mkdir -p tmp && chmod 700 tmp
zenity --password --title="<what the secret is for>" > tmp/secret 2>/dev/null
echo "zenity_rc=$? bytes=$(wc -c < tmp/secret)"
```

`zenity --password` emits the value plus a trailing newline. Consumers that read a first line (for example `gpg --passphrase-file`) handle that correctly; if the program does not, strip the newline in place without printing it.

Run the dialog as its own foreground command (a 2-4 minute timeout is fine) so the user can type while the turn is open. If the dialog is cancelled, treat it as the user declining that action and say so.

## Cleanup

Delete the secret file as soon as the dependent command finishes, before any other work:

```
rm -f .obj/<task>/tmp/secret
```

Never copy the secret to the workspace root, `$HOME`, `/tmp`, or a synced location outside `.obj/`.
