# Third-party notices

Newsboat XP links the following components into its binaries. The project
sources, build recipes and pinned versions are recorded in `dependencies.json`;
the original license texts are kept in this directory.

| Component | Version | License | Notice |
| --- | --- | --- | --- |
| Newsboat / Podboat | 2.36.0 | MIT | `newsboat_LICENSE` |
| STFL (newsboat fork) | bbb2404 | LGPL-3.0-or-later | `stfl_COPYING` |
| ncurses (with native Windows console driver patch) | 6.5 | MIT-style (X11) | `ncurses_COPYING` |
| libiconv | 1.19 | LGPL-2.1-or-later | `libiconv_COPYING`, `libiconv_COPYING.LIB` |
| PCRE2 (POSIX wrapper used for Windows regexes) | 10.46 | BSD-3-Clause | `pcre2_LICENCE.md` |
| zlib | 1.3.1 | zlib | `zlib_LICENSE` |
| libcurl (OpenSSL on Linux, Schannel on Windows) | 8.14.1 | curl | `curl_COPYING` |
| libxml2 | 2.9.14 | MIT | `libxml2_COPYING`, `libxml2_Copyright` |
| SQLite | 3.46.1 | Public domain | — |
| json-c | 0.17 | MIT | `json-c_COPYING` |
| LLVM-MinGW runtime (libc++, libunwind) and mingw-w64 runtime | 20260908 | Apache-2.0 WITH LLVM-exception / MIT-style | `llvm-mingw_LICENSE.TXT`, `mingw-w64-*` |
| Rust standard library | 1.101.0 | MIT / Apache-2.0 (bundled crates: permissive) | `rust-licenses/`; upstream Rust `COPYRIGHT` lists bundled-crate notices |

Linux builds link the system OpenSSL, zlib, SQLite, libxml2 and ncurses
libraries in place of the pinned static copies built for Windows.

The full Rust `COPYRIGHT` HTML files from the toolchain are not checked in
(they total ~345k lines); `setup.sh` installs the pinned Rust toolchain, from
which they can be regenerated/copied if needed.
