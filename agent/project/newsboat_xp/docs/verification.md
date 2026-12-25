# Verification summary

Verified on 2026-12-25 UTC against Newsboat 2.36.0 (system Debian package and
our tree). All test work directories and the remote Windows staging directory
were removed after the final runs.

## Build

* `./setup.sh` verified pinned archives and prepared sources; Rust 1.101.0 and
  LLVM-MinGW 20260908 were used.
* `make windows` and `make linux` produced stripped binaries under `.bin/`.
* An unchanged rebuild of Windows took ~1.1 s (no-op cargo/make/dep stamps).

## Linux (`tests/check_linux_tui.py`, 22/22)

Headless: reload with local RSS/Atom/Latin-1 fixtures -> 5 unread, 3 feeds in
OPML, `Caf|café naïve`, `Grüße, 日本語 and an emoji 😀.` stored correctly, a
second instance refused by the lock, and the system `/usr/bin/newsboat` read
our cache with identical results.

TUI (tmux 120x35, monochrome config copy): feed counts `(3/3)`, `(1/1)`,
`(1/1)`, `(5/5)`; article list/view Unicode and link; macro `,c` invoked
`clip` then restored `xdg-open`; read toggle/quitting article changed counts
and persisted across restart; query feed listed the four unread items and
excluded the read one after restart; `e` enqueued the enclosure; search dialog
worked; resize 80x24 preserved content; second instance refused while the TUI
held the cache lock; Podboat downloaded the queued WAV byte-identically.

## Windows (`tests/check_windows_tui.py`, 26/26)

Compiled with LLVM-MinGW 20260908 (static). `--version` reports Newsboat 2.36.0
with libcurl Schannel, ncurses 6.5, SQLite 3.46.1 and libxml2 2.9.14.

Run over ConPTY in a directory named `work space & 日本語 ü`:

* headless reload/OPML/unread count, UTF-8 feed/query handling;
* article view Unicode; resize 80x24;
* macro `,c` -> `clip.bat` -> restored `xdg-open.bat`, process surviving
  browser launch;
* mark-read persistence, query feed before/after restart, search;
* lock refusal with `(PID: <nonzero>)`;
* Podboat usage and download of queued audio to the Unicode/space path;
* clean exit codes (0).

Additional Windows checks: real HTTPS feed (`https://ploum.net/atom_en.xml`)
reloaded with Schannel -> 10 unread articles; a Windows-generated cache copied
to Linux gave `4 unread articles` and `fixture-rss-1` in the read list with both
stock Debian Newsboat and our Linux build.

## Real cache parity and performance

Using a read-only copy of the production cache (29,728,768 bytes, SHA256
`e8962358afeca5e88c740deb4a12904ee1b61b2742e913381ddb2ccf3fc92ab5`) and the
monochrome configuration, both binaries produced identical output for
`-x print-unread`, `-e` (OPML), and `-E` (read list). The source cache hash was
unchanged before and after.

Median of 5 runs (Linux, empty HOME, warm cache):

| Operation | System Newsboat | Newsboat XP |
| --- | --- | --- |
| `-x print-unread` | 85.2 ms | 84.1 ms |
| `-e` OPML export | 96.7 ms | 80.4 ms |
| `-E` read-list export | 91.2 ms | 85.0 ms |

The identity encoding conversion shortcut in `utils.rs` accounts for the
article-rendering savings; output bytes are identical.
