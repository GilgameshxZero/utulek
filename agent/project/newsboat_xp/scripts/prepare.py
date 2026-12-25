#!/usr/bin/env python3
"""Download, verify and extract pinned sources, toolchain and patches."""
from pathlib import Path
import shutil
import subprocess
import sys

from deps import (CARGO_HOME, DOWNLOADS, MANIFEST, PYLIB, ROOT, RUSTUP_HOME,
                  SRC, TOOLCHAIN, download, extract, jobs, newsboat_source, run,
                  sha256_file, source, stamp_matches, write_stamp)

DEPS = ['zlib', 'libiconv', 'pcre2', 'ncurses', 'sqlite', 'libxml2', 'json_c',
        'curl', 'stfl']
PATCHES = sorted((ROOT / 'patches').glob('*.patch'))


def patch_digest(paths):
    return {p.name: sha256_file(p) for p in paths}


def apply_patch(workdir, patch):
    result = subprocess.run(['patch', '-p1', '--forward', '--batch', '-i', str(patch)],
                            cwd=workdir, text=True, capture_output=True)
    if result.returncode != 0:
        raise SystemExit(f'failed to apply {patch.name}:\n{result.stdout}\n{result.stderr}')


def fresh_extract(item, destination, patches=()):
    if destination.exists():
        shutil.rmtree(destination)
    extract(DOWNLOADS / item['archive'], destination)
    for patch in patches:
        apply_patch(destination, patch)


def setup_rust():
    spec = MANIFEST['rust']
    rustup = CARGO_HOME / 'bin/rustup'
    if not rustup.exists():
        rustup_init = download(MANIFEST['rustup_init'], 'rustup_init')
        print('installing Rust toolchain...', flush=True)
        env = {'CARGO_HOME': str(CARGO_HOME), 'RUSTUP_HOME': str(RUSTUP_HOME),
               'PATH': f'/usr/local/bin:/usr/bin:/bin',
               'RUSTUP_INIT_SKIP_PATH_CHECK': 'yes'}
        subprocess.run([str(rustup_init), '-y', '--no-modify-path', '--profile', 'minimal',
                        '--default-toolchain', spec['channel'], '--target', spec['target']],
                       env=env, check=True)
    env = dict(**{'CARGO_HOME': str(CARGO_HOME), 'RUSTUP_HOME': str(RUSTUP_HOME),
                  'PATH': f'{CARGO_HOME / "bin"}:/usr/bin:/bin'})
    installed = subprocess.run([str(rustup), 'toolchain', 'list'], env=env,
                               text=True, capture_output=True).stdout
    if f"{spec['channel']}-" not in installed:
        subprocess.run([str(rustup), 'toolchain', 'install', spec['channel'],
                        '--profile', 'minimal', '--target', spec['target']],
                       env=env, check=True)
    targets = subprocess.run([str(rustup), 'target', 'list', '--toolchain', spec['channel'],
                              '--installed'], env=env, text=True, capture_output=True).stdout
    if spec['target'] not in targets:
        subprocess.run([str(rustup), 'target', 'add', '--toolchain', spec['channel'],
                        spec['target']], env=env, check=True)
    version = subprocess.run([str(CARGO_HOME / 'bin/rustc'), '--version'],
                             env={**env, 'RUSTUP_TOOLCHAIN': spec['channel']},
                             text=True, capture_output=True, check=True).stdout
    if f"rustc {spec['version']}" not in version:
        raise SystemExit(f"Rust version mismatch: {version.strip()}, expected {spec['version']}")


def setup_cmake():
    spec = MANIFEST['cmake']
    binary = PYLIB / 'bin/cmake'
    current = ''
    if binary.exists():
        result = subprocess.run([str(binary), '--version'],
                                env={'PYTHONPATH': str(PYLIB)},
                                text=True, capture_output=True)
        if result.returncode == 0:
            current = result.stdout.split()[2]
    if current != spec['version']:
        print(f'installing cmake {spec["version"]}...', flush=True)
        PYLIB.mkdir(parents=True, exist_ok=True)
        subprocess.run([sys.executable, '-m', 'pip', 'install', '--quiet', '--upgrade',
                        '--target', str(PYLIB), spec['pip_spec']], check=True)


def prepare_sources():
    for name in DEPS:
        item = MANIFEST[name]
        download(item, name)
    toolchain = MANIFEST['llvm_mingw']
    download(toolchain, 'llvm_mingw')
    extract(DOWNLOADS / toolchain['archive'], TOOLCHAIN)

    # ncurses and newsboat are patched; re-extract when their patch set changes.
    ncurses_patch = next(p for p in PATCHES if 'ncurses' in p.name)
    ncurses_stamp = {'archive': MANIFEST['ncurses']['sha256'],
                     'patches': patch_digest([ncurses_patch])}
    if not stamp_matches('src-ncurses', ncurses_stamp) or not source('ncurses').exists():
        fresh_extract(MANIFEST['ncurses'], source('ncurses'), [ncurses_patch])
        write_stamp('src-ncurses', ncurses_stamp)

    for name in DEPS:
        if name == 'ncurses':
            continue
        extract(DOWNLOADS / MANIFEST[name]['archive'], source(name))

    newsboat_patches = [p for p in PATCHES if p.name != ncurses_patch.name]
    nb_stamp = {'archive': MANIFEST['newsboat']['sha256'],
                'patches': patch_digest(newsboat_patches)}
    if not stamp_matches('src-newsboat', nb_stamp) or not newsboat_source().exists():
        fresh_extract(MANIFEST['newsboat'], newsboat_source(), newsboat_patches)
        write_stamp('src-newsboat', nb_stamp)
    print('sources ready')


def main():
    DOWNLOADS.mkdir(parents=True, exist_ok=True)
    SRC.mkdir(parents=True, exist_ok=True)
    TOOLCHAIN.parent.mkdir(parents=True, exist_ok=True)
    setup_rust()
    setup_cmake()
    prepare_sources()
    print(f'Rust: {MANIFEST["rust"]["version"]}, LLVM-MinGW: {MANIFEST["llvm_mingw"]["version"]}, '
          f'Newsboat: {MANIFEST["newsboat"]["version"]}')


if __name__ == '__main__':
    main()
