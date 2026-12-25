"""Shared dependency, toolchain and build-stamp helpers."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = json.loads((ROOT / 'dependencies.json').read_text())
OBJ = ROOT / '.obj'
DOWNLOADS = OBJ / 'downloads'
SRC = OBJ / 'src'
STAMPS = OBJ / 'stamps'
TOOLCHAIN = OBJ / 'toolchain' / MANIFEST['llvm_mingw']['extract_dir']
HOST_PREFIX = OBJ / 'prefix/host'
WIN_PREFIX = OBJ / 'prefix/windows'
CARGO_HOME = OBJ / 'cargo'
RUSTUP_HOME = OBJ / 'rustup'
PYLIB = OBJ / 'py'
CHUNK = 1024 * 1024


def sha256_file(path):
    digest = hashlib.sha256()
    with open(path, 'rb') as stream:
        while block := stream.read(CHUNK):
            digest.update(block)
    return digest.hexdigest()


def verify(path, expected, label):
    if not path.exists():
        raise SystemExit(f'{label}: missing {path}')
    actual = sha256_file(path)
    if actual != expected:
        raise SystemExit(f'{label}: SHA256 mismatch: {actual} != {expected}')


def download(item, name):
    DOWNLOADS.mkdir(parents=True, exist_ok=True)
    archive = DOWNLOADS / item['archive']
    if not archive.exists():
        print(f'downloading {item["archive"]}...', flush=True)
        temporary = archive.with_name(archive.name + '.part')
        urllib.request.urlretrieve(item['url'], temporary)
        temporary.rename(archive)
    verify(archive, item['sha256'], name)
    return archive


def extract(archive, destination):
    destination.parent.mkdir(parents=True, exist_ok=True)
    if destination.exists():
        return
    partial = destination.with_name(destination.name + '.partial')
    if partial.exists():
        shutil.rmtree(partial)
    partial.mkdir(parents=True)
    with tarfile.open(archive) as tar:
        tar.extractall(partial)
    entries = list(partial.iterdir())
    if len(entries) == 1 and entries[0].is_dir():
        entries[0].rename(destination)
        partial.rmdir()
    else:
        partial.rename(destination)


def source(name):
    item = MANIFEST[name]
    return SRC / 'deps' / item['extract_dir']


def newsboat_source():
    return SRC / MANIFEST['newsboat']['extract_dir']


def build_root(platform):
    return OBJ / 'build' / platform


def bin_dir(platform):
    return ROOT / '.bin' / platform


def stamp_path(name):
    return STAMPS / f'{name}.json'


def stamp_matches(name, payload):
    path = stamp_path(name)
    if not path.exists():
        return False
    try:
        return json.loads(path.read_text()) == payload
    except ValueError:
        return False


def write_stamp(name, payload):
    STAMPS.mkdir(parents=True, exist_ok=True)
    stamp_path(name).write_text(json.dumps(payload, sort_keys=True, indent=2) + '\n')


def jobs(requested):
    return requested or os.cpu_count() or 4


def run(command, cwd, log, env=None):
    cwd = Path(cwd)
    cwd.mkdir(parents=True, exist_ok=True)
    with (cwd / log).open('w') as output:
        subprocess.run([str(item) for item in command], cwd=cwd, env=env,
                       stdout=output, stderr=subprocess.STDOUT, check=True)


class Toolchain:
    def __init__(self):
        self.path = TOOLCHAIN
        self.bin = self.path / 'bin'

    def tool(self, name):
        return self.bin / name

    @property
    def cc(self):
        return self.tool('x86_64-w64-mingw32-clang')

    @property
    def cxx(self):
        return self.tool('x86_64-w64-mingw32-clang++')

    def env(self, **extra):
        base = {
            'PATH': f'{self.bin}:{os.environ.get("PATH", "")}',
            'CC': str(self.cc),
            'CXX': str(self.cxx),
            'AR': str(self.tool('llvm-ar')),
            'RANLIB': str(self.tool('llvm-ranlib')),
            'STRIP': str(self.tool('llvm-strip')),
            'WINDRES': str(self.tool('x86_64-w64-mingw32-windres')),
            'RC': str(self.tool('x86_64-w64-mingw32-windres')),
        }
        base.update({key: str(value) for key, value in extra.items()})
        return base


def rust_env(platform=None, **extra):
    toolchain = MANIFEST['rust']['channel']
    env = dict(os.environ)
    env.update({
        'CARGO_HOME': str(CARGO_HOME),
        'RUSTUP_HOME': str(RUSTUP_HOME),
        'RUSTUP_TOOLCHAIN': toolchain,
        'PATH': f'{CARGO_HOME / "bin"}:{TOOLCHAIN / "bin"}:{env.get("PATH", "")}',
        'NEWSBOAT_VERSION_OVERRIDE': MANIFEST['newsboat']['version'],
    })
    if platform == 'windows':
        toolchain = Toolchain()
        env.update({
            'CARGO_BUILD_TARGET': MANIFEST['rust']['target'],
            'CARGO_TARGET_X86_64_PC_WINDOWS_GNU_LINKER': str(toolchain.cc),
            'CC_x86_64_pc_windows_gnu': str(toolchain.cc),
            'CXX_x86_64_pc_windows_gnu': str(toolchain.cxx),
            'AR_x86_64_pc_windows_gnu': str(toolchain.tool('llvm-ar')),
            'CFLAGS_x86_64_pc_windows_gnu': '-O2',
            'CXXFLAGS_x86_64_pc_windows_gnu': '-O2',
        })
    env.update({key: str(value) for key, value in extra.items()})
    return env


def cmake(platform, build, source_dir, prefix, extra=()):
    env = dict(os.environ, PYTHONPATH=str(PYLIB))
    cmd = [
        str(PYLIB / 'bin/cmake'), '-G', 'Unix Makefiles', str(source_dir),
        f'-DCMAKE_INSTALL_PREFIX={prefix}',
        '-DCMAKE_POLICY_VERSION_MINIMUM=3.5',
        '-DBUILD_SHARED_LIBS=OFF', '-DBUILD_STATIC_LIBS=ON',
        '-DBUILD_TESTING=OFF', '-DDISABLE_WERROR=ON', *extra,
    ]
    if platform == 'windows':
        cmd.append(f'-DCMAKE_TOOLCHAIN_FILE={toolchain_file()}')
    else:
        cmd += ['-DCMAKE_C_COMPILER=gcc', '-DCMAKE_C_FLAGS=-O2']
    run(cmd, build, 'configure.log', env)
    run(['make', f'-j{jobs(None)}'], build, 'build.log', env)
    run(['make', 'install'], build, 'install.log', env)


def toolchain_file():
    path = build_root('windows') / 'mingw-toolchain.cmake'
    path.parent.mkdir(parents=True, exist_ok=True)
    toolchain = Toolchain()
    path.write_text(
        'set(CMAKE_SYSTEM_NAME Windows)\n'
        'set(CMAKE_SYSTEM_PROCESSOR x86_64)\n'
        f'set(CMAKE_C_COMPILER {toolchain.cc})\n'
        f'set(CMAKE_CXX_COMPILER {toolchain.cxx})\n'
        f'set(CMAKE_AR {toolchain.tool("llvm-ar")})\n'
        f'set(CMAKE_RANLIB {toolchain.tool("llvm-ranlib")})\n'
        'set(CMAKE_C_FLAGS_INIT "-O2")\n'
        f'set(CMAKE_FIND_ROOT_PATH {WIN_PREFIX})\n'
        'set(CMAKE_FIND_ROOT_PATH_MODE_PROGRAM NEVER)\n'
        'set(CMAKE_FIND_ROOT_PATH_MODE_LIBRARY ONLY)\n'
        'set(CMAKE_FIND_ROOT_PATH_MODE_INCLUDE ONLY)\n')
    return path
