#!/usr/bin/env python3
"""Build Newsboat XP dependencies and binaries for Linux and/or Windows."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess

import deps
import prepare
from deps import (HOST_PREFIX, MANIFEST, ROOT, WIN_PREFIX, Toolchain, bin_dir,
                  build_root, cmake, jobs, newsboat_source, run, source,
                  stamp_matches, write_stamp)


def windows_env(**extra):
    toolchain = Toolchain()
    return toolchain.env(CFLAGS='-O2', CXXFLAGS='-O2', **extra)


def host_configure(source_dir, build_dir, prefix, options, name):
    env = dict(os.environ, CFLAGS='-O2')
    run([Path(source_dir) / 'configure', f'--prefix={prefix}', *options],
        build_dir, 'configure.log', env)


def build_host_deps(j):
    prefix = HOST_PREFIX
    # json-c
    payload = {'version': MANIFEST['json_c']['version'], 'options': 'static'}
    if not (stamp_matches('host-json-c', payload) and (prefix / 'lib/libjson-c.a').exists()):
        build = build_root('linux') / 'deps/json-c'
        if build.exists():
            shutil.rmtree(build)
        cmake('linux', build, source('json_c'), prefix)
        write_stamp('host-json-c', payload)
    # curl
    payload = {'version': MANIFEST['curl']['version'], 'options': 'openssl static'}
    if not (stamp_matches('host-curl', payload) and (prefix / 'lib/libcurl.a').exists()):
        build = build_root('linux') / 'deps/curl'
        if build.exists():
            shutil.rmtree(build)
        options = ['--disable-shared', '--enable-static', '--with-openssl',
                   '--without-libpsl', '--without-nghttp2', '--without-libidn2',
                   '--without-libssh2', '--without-brotli', '--without-zstd',
                   '--disable-ldap', '--disable-ldaps', '--disable-rtsp',
                   '--disable-dict', '--disable-telnet', '--disable-tftp',
                   '--disable-pop3', '--disable-imap', '--disable-smb',
                   '--disable-smtp', '--disable-gopher', '--disable-mqtt',
                   '--disable-manual']
        host_configure(source('curl'), build, prefix, options, 'curl')
        run(['make', f'-j{j}'], build, 'build.log')
        run(['make', 'install'], build, 'install.log')
        write_stamp('host-curl', payload)
    # stfl
    payload = {'version': MANIFEST['stfl']['version'], 'options': 'static'}
    if not (stamp_matches('host-stfl', payload)
            and (prefix / 'lib/libstfl.a').exists()
            and (prefix / 'include/stfl.h').exists()):
        build = build_root('linux') / 'deps/stfl'
        if build.exists():
            shutil.rmtree(build)
        shutil.copytree(source('stfl'), build)
        run(['make', f'-j{j}', 'CC=gcc -pthread', 'CFLAGS=-I. -O2 -D_GNU_SOURCE -fPIC',
             'LDLIBS=-lncursesw', 'libstfl.a'], build, 'build.log')
        (prefix / 'lib').mkdir(parents=True, exist_ok=True)
        (prefix / 'include').mkdir(parents=True, exist_ok=True)
        shutil.copy2(build / 'libstfl.a', prefix / 'lib/libstfl.a')
        shutil.copy2(build / 'stfl.h', prefix / 'include/stfl.h')
        write_stamp('host-stfl', payload)


def configure_windows(name, source_name, options, j, make_args=()):
    env = windows_env()
    item = MANIFEST[source_name]
    prefix = WIN_PREFIX
    payload = {'version': item['version'], 'options': options}
    build = build_root('windows') / f'deps/{name}'
    if stamp_matches(f'win-{name}', payload):
        return
    if build.exists():
        shutil.rmtree(build)
    src = source(source_name)
    run([src / 'configure', '--host=x86_64-w64-mingw32', f'--prefix={prefix}',
         '--disable-shared', '--enable-static', *options], build, 'configure.log', env)
    run(['make', f'-j{j}', *make_args], build, 'build.log', env)
    run(['make', 'install'], build, 'install.log', env)
    write_stamp(f'win-{name}', payload)


def build_windows_deps(j):
    prefix = WIN_PREFIX
    prefix.mkdir(parents=True, exist_ok=True)
    toolchain = Toolchain()
    env = windows_env()

    # zlib (no configure needed)
    payload = {'version': MANIFEST['zlib']['version']}
    if not (stamp_matches('win-zlib', payload) and (prefix / 'lib/libz.a').exists()):
        build = build_root('windows') / 'deps/zlib'
        if build.exists():
            shutil.rmtree(build)
        build.mkdir(parents=True)
        src = source('zlib')
        for name in ['adler32', 'compress', 'crc32', 'deflate', 'gzclose', 'gzlib',
                     'gzread', 'gzwrite', 'infback', 'inffast', 'inflate', 'inftrees',
                     'trees', 'uncompr', 'zutil']:
            run([toolchain.cc, '-O2', '-c', src / f'{name}.c', '-o', f'{name}.o'],
                build, f'{name}.log', env)
        run([toolchain.tool('llvm-ar'), 'rcs', 'libz.a',
             *[f'{n}.o' for n in ['adler32', 'compress', 'crc32', 'deflate', 'gzclose',
                                  'gzlib', 'gzread', 'gzwrite', 'infback', 'inffast',
                                  'inflate', 'inftrees', 'trees', 'uncompr', 'zutil']]],
            build, 'ar.log', env)
        (prefix / 'lib').mkdir(parents=True, exist_ok=True)
        (prefix / 'include').mkdir(parents=True, exist_ok=True)
        shutil.copy2(build / 'libz.a', prefix / 'lib/libz.a')
        shutil.copy2(src / 'zlib.h', prefix / 'include/zlib.h')
        shutil.copy2(src / 'zconf.h', prefix / 'include/zconf.h')
        write_stamp('win-zlib', payload)

    configure_windows('iconv', 'libiconv',
                      ['--disable-nls'], j)
    configure_windows('ncurses', 'ncurses',
                      ['--enable-widec', '--enable-term-driver', '--enable-sp-funcs',
                       '--without-shared', '--without-debug', '--without-ada',
                       '--without-cxx', '--without-cxx-binding', '--without-tests',
                       '--without-progs', '--disable-db-install', '--with-build-cc=cc',
                       '--with-fallbacks=xterm-256color', '--with-build-cflags=-include wchar.h'],
                      j, ['BUILD_CCFLAGS=-include wchar.h'])
    configure_windows('pcre2', 'pcre2',
                      ['--enable-unicode', '--disable-pcre2grep-libz',
                       '--disable-pcre2grep-libbz2', '--disable-pcre2test-libreadline',
                       '--disable-pcre2test-libedit'], j)
    configure_windows('sqlite', 'sqlite',
                      ['--disable-readline', '--disable-tcl'], j)
    configure_windows('libxml2', 'libxml2',
                      ['--without-python', '--without-lzma', '--without-http',
                       '--without-ftp', f'--with-iconv={prefix}', f'--with-zlib={prefix}'], j)

    payload = {'version': MANIFEST['json_c']['version'], 'options': 'static'}
    if not (stamp_matches('win-json-c', payload) and (prefix / 'lib/libjson-c.a').exists()):
        build = build_root('windows') / 'deps/json-c'
        if build.exists():
            shutil.rmtree(build)
        cmake('windows', build, source('json_c'), prefix)
        write_stamp('win-json-c', payload)

    configure_windows('curl', 'curl',
                      ['--with-schannel', f'--with-zlib={prefix}', '--without-libpsl',
                       '--without-nghttp2', '--without-libidn2', '--without-libssh2',
                       '--without-brotli', '--without-zstd', '--disable-ldap',
                       '--disable-ldaps', '--disable-rtsp', '--disable-dict',
                       '--disable-telnet', '--disable-tftp', '--disable-pop3',
                       '--disable-imap', '--disable-smb', '--disable-smtp',
                       '--disable-gopher', '--disable-mqtt', '--disable-manual'], j)

    payload = {'version': MANIFEST['stfl']['version'], 'options': 'static ncurses'}
    if not (stamp_matches('win-stfl', payload) and (prefix / 'lib/libstfl.a').exists()):
        build = build_root('windows') / 'deps/stfl'
        if build.exists():
            shutil.rmtree(build)
        build.mkdir(parents=True)
        src = source('stfl')
        compat = ROOT / 'compat'
        flags = ['-O2', '-D_GNU_SOURCE', '-DNCURSES_WIDECHAR=1', '-DNCURSES_STATIC',
                 '-D_XOPEN_SOURCE=700', '-include', str(compat / 'win_compat.h'),
                 f'-I{src}', f'-I{prefix}/include']
        objects = []
        for name in ['public', 'base', 'parser', 'dump', 'style', 'binding', 'iconv']:
            run([toolchain.cc, *flags, '-c', src / f'{name}.c', '-o', f'{name}.o'],
                build, f'{name}.log', env)
            objects.append(f'{name}.o')
        for path in sorted((src / 'widgets').glob('*.c')):
            obj = path.stem + '.o'
            run([toolchain.cc, *flags, '-c', path, '-o', obj], build, f'{obj}.log', env)
            objects.append(obj)
        run([toolchain.cc, *flags, '-c', compat / 'wcwidth_win.c', '-o', 'wcwidth_win.o'],
            build, 'wcwidth.log', env)
        objects.append('wcwidth_win.o')
        run([toolchain.tool('llvm-ar'), 'rcs', 'libstfl.a', *objects], build, 'ar.log', env)
        shutil.copy2(build / 'libstfl.a', prefix / 'lib/libstfl.a')
        shutil.copy2(src / 'stfl.h', prefix / 'include/stfl.h')
        write_stamp('win-stfl', payload)

    # Compatibility objects linked into both executables.
    build = build_root('windows') / 'compat'
    payload = {'compat': '2', 'version': MANIFEST['newsboat']['version']}
    compat_sources = [ROOT / 'compat/win_posix.c', ROOT / 'compat/regex_pcre2.c']
    if not (stamp_matches('win-compat', payload)
            and all((build / n).exists() for n in ['win_posix.o', 'regex_pcre2.o', 'newsboat.rc.o'])):
        if build.exists():
            shutil.rmtree(build)
        build.mkdir(parents=True)
        flags = ['-O2', f'-I{ROOT}/compat', f'-I{prefix}/include']
        run([toolchain.cc, *flags, '-c', compat_sources[0], '-o', 'win_posix.o'],
            build, 'win_posix.log', env)
        run([toolchain.cc, *flags, '-c', compat_sources[1], '-o', 'regex_pcre2.o'],
            build, 'regex_pcre2.log', env)
        run([toolchain.tool('x86_64-w64-mingw32-windres'), ROOT / 'compat/newsboat.rc',
             '-O', 'coff', '-o', 'newsboat.rc.o'], build, 'windres.log', env)
        write_stamp('win-compat', payload)


def tree_digest(root):
    digest = hashlib.sha256()
    for path in sorted(p for p in Path(root).rglob('*') if p.is_file()):
        rel = path.relative_to(root).as_posix()
        digest.update(rel.encode() + b'\0')
        digest.update(hashlib.sha256(path.read_bytes()).digest())
    return digest.hexdigest()


def sync_source(src, dst):
    src, dst = Path(src), Path(dst)
    digest_file = dst / '.source_digest'
    digest = tree_digest(src)
    if digest_file.exists() and digest_file.read_text().strip() == digest:
        return
    dst.mkdir(parents=True, exist_ok=True)
    for path in (p for p in src.rglob('*') if p.is_file()):
        rel = path.relative_to(src)
        target = dst / rel
        if target.exists() and target.read_bytes() == path.read_bytes():
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, target)
    digest_file.write_text(digest + '\n')


def build_newsboat(platform, j):
    build = build_root(platform) / 'newsboat'
    sync_source(newsboat_source(), build)
    compat = build_root('windows') / 'compat'
    if platform == 'linux':
        config = f'''CXX=g++
CXX_FOR_BUILD=g++
DEFINES+=-I{HOST_PREFIX}/include -I{HOST_PREFIX}/include/json-c -I/usr/include/ncursesw -I/usr/include/libxml2
LDFLAGS+=-L{HOST_PREFIX}/lib -lcurl -ljson-c -lstfl -lncursesw -ltinfo -lsqlite3 -lxml2 -lssl -lcrypto -lz -lpthread -ldl
'''
    else:
        config = f'''CXX={Toolchain().cxx}
CXX_FOR_BUILD=g++
DEFINES+=-DNCURSES_STATIC -DCURL_STATICLIB -DLIBXML_STATIC -I{ROOT}/compat -I{WIN_PREFIX}/include -I{WIN_PREFIX}/include/ncursesw -I{WIN_PREFIX}/include/json-c -I{WIN_PREFIX}/include/libxml2 -include {ROOT}/compat/win_posix.h
CXXFLAGS+=-DNOMINMAX -Wno-deprecated-declarations -Wno-unused-parameter
LDFLAGS+=-static -L{WIN_PREFIX}/lib -municode {compat}/win_posix.o {compat}/regex_pcre2.o {compat}/newsboat.rc.o -lcurl -ljson-c -lstfl -lncursesw -liconv -lsqlite3 -lxml2 -lpcre2-8 -lpcre2-posix -lz -lbcrypt -ladvapi32 -lcrypt32 -lws2_32 -lsynchronization -lpthread -luserenv -lntdll -lole32 -lshell32 -lpsapi -ldbghelp
'''
    (build / 'config.mk').write_text(config)
    env = {**os.environ, **deps.rust_env(platform)}
    env['CARGO_BUILD_JOBS'] = str(j)
    env['CARGO_TARGET_DIR'] = str(build_root(platform) / 'cargo-target')
    run([ROOT / '.obj/cargo/bin/cargo', 'build', '--package', 'libnewsboat-ffi', '--release'],
        build, 'rust-build.log', env)
    run(['make', f'-j{j}', 'newsboat', 'podboat'], build, 'build.log', env)

    out = bin_dir(platform)
    out.mkdir(parents=True, exist_ok=True)
    suffix = '.exe' if platform == 'windows' else ''
    for name in ['newsboat', 'podboat']:
        target = out / f'{name}{suffix}'
        shutil.copy2(build / f'{name}{suffix}', target)
        if platform == 'windows':
            subprocess.run([str(Toolchain().tool('llvm-strip')), str(target)], check=True)
        else:
            subprocess.run(['strip', '--strip-all', str(target)], check=True)
        print(f'built {target.relative_to(ROOT)} ({target.stat().st_size} bytes)')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--platform', choices=['linux', 'windows', 'all'], default='all')
    parser.add_argument('-j', '--jobs', type=int)
    args = parser.parse_args()
    j = jobs(args.jobs)
    prepare.main()
    platforms = ['linux', 'windows'] if args.platform == 'all' else [args.platform]
    for platform in platforms:
        if platform == 'linux':
            build_host_deps(j)
        else:
            build_windows_deps(j)
        build_newsboat(platform, j)


if __name__ == '__main__':
    main()
