# Newsboat XP

Native Linux and Windows builds of **Newsboat 2.36.0** and **Podboat**, built
from the upstream source with a small set of cross-platform patches and
Windows compatibility helpers. It follows the same model as `neomutt_xp`: one
shared codebase, pinned dependencies, reproducible build scripts, and a
Windows executable that needs no WSL, Cygwin or companion DLLs.

The existing Newsboat cache database, configuration, URL list, podcast queue
and history files are used unchanged. A Windows build can read a cache created
on Linux and vice versa; no database migration is performed.

## Features and Windows behavior

All upstream commands, dialogs, key bindings, macros, query feeds, filters,
ignore rules, podcast queue, remote APIs and cache formats are present. The
Windows port adds:

* **Console UI** via NCurses 6.5's `win32con` term-driver with the same
  native-console patch used by `neomutt_xp`. Works in Windows Terminal,
  ConPTY sessions and redirected console hosts; resizing and wide characters
  are supported.
* **UTF-8 everywhere** through an embedded application manifest
  (`activeCodePage=UTF-8`, `longPathAware`) and a `wmain` entry point that
  converts Unicode command lines to UTF-8. Paths with spaces and non-ASCII
  characters work for config, cache, queue and downloads.
* **TLS** via libcurl 8.14.1 with Windows Schannel and the native certificate
  store (no OpenSSL DLLs on Windows).
* **Character encodings** via libiconv, including Latin-1 feeds and `//TRANSLIT`.
* **Regular expressions** via PCRE2's POSIX interface for filter expressions
  and article matching (all upstream call sites use POSIX extended regexes).
* **Windows launchers** such as `xdg-open.bat`, `clip.bat` or `.cmd` scripts
  work for `browser`, macros and `open-in-browser`. Shell commands configured
  for filters, bookmarks and `exec:` run through `cmd.exe /C` instead of
  `sh -c`; scripts written with a Unix shebang need a `.bat`/`.cmd` wrapper or
  an executable extension.
* **Filesystem and process shims** for `opendir`, `lstat`, `mkdir`, `unlink`,
  `chdir`, `glob`, `strptime`, `sleep`, `getpass`, `uname`, password database
  lookups and `strcasestr`; Windows byte-range locks use `LockFileEx` (at a
  high offset so another instance can still read the PID from the lock file).

### Known differences on Windows

* Messages are English: no gettext runtime is linked on Windows. Linux builds
  keep the system gettext behavior.
* `getpwuid`/`getgrgid` return the current user name/home and a placeholder
  group; file-browser permission columns remain cosmetic on Windows.
* Symbolic links are reported as regular files/directories.
* The upstream `podboat --version` option is parsed but not handled by upstream
  (it starts the UI); `podboat -h` prints the version like upstream does.
* Configuration lookup follows upstream: `$HOME/.newsboat` if `HOME` is set,
  otherwise `%USERPROFILE%\.newsboat`. On the main Windows machine, create a
  directory junction to the synced configuration, mirroring the Unix symlink:

  ```bat
  mklink /J "%USERPROFILE%\.newsboat" "%USERPROFILE%\main.syncthing\monochrome\module\rss\newsboat"
  ```

## Build

Requirements on the Linux build host: Python 3.11+, `gcc`/`g++`, `make`,
`patch`, `curl`-capable network for the first setup, plus development headers
for the system libraries used by the Linux executable:
`libncursesw5-dev`/`libncurses-dev`, `libsqlite3-dev`, `libxml2-dev`,
`libssl-dev`, `zlib1g-dev`.

```sh
./setup.sh          # download/verify pinned archives, toolchain, Rust, patches
make windows        # -> .bin/windows/newsboat.exe and podboat.exe
make linux          # -> .bin/linux/newsboat and podboat
make test           # Linux headless/TUI/podboat suite (starts its own fixture server)
make clean          # removes .obj and .bin
```

`dependencies.json` is the single source of truth for versions, URLs, SHA256
checksums and the Rust/cmake toolchains. `setup.sh` runs `scripts/prepare.py`,
which verifies archives, extracts sources under `.obj/src/`, installs the pinned
LLVM-MinGW and Rust toolchains under `.obj/toolchain` and `.obj/rustup`, and
applies the patches. `scripts/build.py` builds the pinned dependencies
(zlib, libiconv, ncurses, PCRE2, SQLite, libxml2, json-c, curl, STFL) into
`.obj/prefix/{host,windows}` and builds Newsboat/Podboat in
`.obj/build/{linux,windows}/newsboat`. Dependency steps are stamped under
`.obj/stamps/`; an unchanged rebuild takes about 1 second and does not
reconfigure or recompile dependencies.

The Windows toolchain is LLVM-MinGW (UCRT) and the executables are linked
statically (`-static`), so only Windows system DLLs are required. Finished
binaries are stripped in `.bin/`.

## Install

* Windows: copy `.bin/windows/newsboat.exe` and `.bin/windows/podboat.exe` to
  `~/main.syncthing/monochrome/app/`, and the launchers from this repo's
  documented install step to `~/main.syncthing/monochrome/bin/`:
  `newsboat.bat`, `podboat.bat` (they simply exec `..\app\newsboat.exe %*`).
  Add the config junction above. The Linux system Newsboat stays untouched.
* Linux: `.bin/linux/newsboat` and `.bin/linux/podboat` are standalone
  executables for testing or a user-local install; the project does not
  replace `/usr/bin/newsboat`.

## Testing

`tests/check_linux_tui.py` exercises the Linux build end to end in an isolated
`tmux` session using local HTTP fixtures in `tests/fixtures/`:

* headless reload, unread count, OPML export, cache text/encoding checks;
* system Newsboat reading the cache written by the XP build;
* feed list, article list, article view with CJK/emoji/größe text, resize;
* macro `,c` (`clip` then restored `xdg-open`), read-state persistence;
* query feed, search dialog, podcast enqueue and queue-file format;
* second-instance lock refusal;
* Podboat downloading queued audio to the destination path.

`tests/check_windows_tui.py` runs the same scenarios through a pure-ctypes
ConPTY harness (`tests/conpty.py`) in a directory containing spaces and
non-ASCII characters, plus `.bat` browser launchers and Podboat downloads. To
run it on the Windows host, stage `newsboat.exe`, `podboat.exe`, `tests/` and
`tests/fixtures/` under `C:\Users\0\.obj\newsboat_xp\`, start the fixture HTTP
server on the Linux side (`python3 -m http.server 18080 --bind 0.0.0.0 --directory tests/fixtures`),
then run:

```bat
cd /d C:\Users\0\.obj\newsboat_xp
set FIXTURE_HOST=http://10.8.40.42:18080
python -X utf8 tests\check_windows_tui.py
```

Both scripts clean their temporary work directories on success
(`NB_KEEP=1` preserves them for debugging).

## Source layout

| Path | Purpose |
| --- | --- |
| `patches/0001-newsboat-rust-windows.patch` | Rust FFI/platform support: portable `fslock` (LockFileEx), Windows paths/process helpers (`cmd.exe`, `.bat` launchers, UTF-8 argv), home directory, Windows regex bridge, local gettext compatibility crate, removal of unused curl-sys build probe, portable `strprintf`, `iconv` symbol names, Windows backslash tokenization. |
| `patches/0002-newsboat-cpp-windows.patch` | C++ Windows support: `wmain`/console code page, locale guards, signal guards, temp directory, Windows `http_method` macro conflicts avoided, PCRE2 header for `regex.h`, `tm_gmtoff` guard, 16-bit `wchar_t` fix in the Coco/R filter scanner, Makefile library selection. |
| `patches/ncurses-native_windows.patch` | Native Windows console driver patch from `neomutt_xp`. |
| `compat/` | Headers and C helpers used on Windows: `libintl.h`, `langinfo.h`, `pwd.h`, `grp.h`, `sys/utsname.h`, `glob.h`, `regex.h`, `windows.h` macro cleanup, `win_posix.c`, `regex_pcre2.c`, `wcwidth_win.c` (generated from Unicode data by `scripts/gen_wcwidth.py`), and the application manifest. |
| `scripts/` | `prepare.py`, `build.py`, `deps.py`, `gen_wcwidth.py`. |
| `tests/` | Linux and Windows end-to-end checks, ConPTY harness and local feed fixtures. |
| `licenses/` | Third-party license texts and `NOTICE.md`. |
| `docs/verification.md` | Verification results and performance measurements. |

## Efficiency notes

* `text/*_to_locale` conversions short-circuit when source and target
  encodings are identical (the Windows locale is always UTF-8), avoiding two
  iconv calls per rendered title/description/line.
* The Rust build no longer compiles the unused `curl-sys` vendored curl or the
  system gettext C shim; HTTP and localization are handled by the C++/platform
  layers.
* Dependency and Newsboat builds are incremental and stamped; the STFL/NCurses
  and compat objects are built once per platform.
* `make test` results on the full real cache show equal or slightly faster
  startup than the stock Debian Newsboat 2.36.0; see `docs/verification.md`.

## Current verification

Newsboat XP 2.36.0 passed 22/22 Linux checks and 26/26 Windows ConPTY checks,
including Unicode paths, `.bat` launchers, lock refusal with the real PID,
HTTPS via Schannel, Podboat downloads and cross-platform cache reading. See
`docs/verification.md` for the exact commands, outputs and cleanup notes.
