"""Minimal ConPTY harness for running Windows console applications.

Uses only the Python standard library and ctypes.
"""
import ctypes
import ctypes.wintypes as wt
import os
import threading
import time

kernel32 = ctypes.WinDLL('kernel32', use_last_error=True)
PROC_THREAD_ATTRIBUTE_PSEUDOCONSOLE = 0x00020016
EXTENDED_STARTUPINFO_PRESENT = 0x00080000
CREATE_UNICODE_ENVIRONMENT = 0x00000400
INFINITE = 0xFFFFFFFF
STILL_ACTIVE = 259


class COORD(ctypes.Structure):
    _fields_ = [('X', wt.SHORT), ('Y', wt.SHORT)]


class STARTUPINFOW(ctypes.Structure):
    _fields_ = [
        ('cb', wt.DWORD), ('lpReserved', wt.LPWSTR), ('lpDesktop', wt.LPWSTR),
        ('lpTitle', wt.LPWSTR), ('dwX', wt.DWORD), ('dwY', wt.DWORD),
        ('dwXSize', wt.DWORD), ('dwYSize', wt.DWORD),
        ('dwXCountChars', wt.DWORD), ('dwYCountChars', wt.DWORD),
        ('dwFillAttribute', wt.DWORD), ('dwFlags', wt.DWORD),
        ('wShowWindow', wt.WORD), ('cbReserved2', wt.WORD),
        ('lpReserved2', ctypes.POINTER(wt.BYTE)),
        ('hStdInput', wt.HANDLE), ('hStdOutput', wt.HANDLE),
        ('hStdError', wt.HANDLE),
    ]


class STARTUPINFOEXW(ctypes.Structure):
    _fields_ = [('StartupInfo', STARTUPINFOW), ('lpAttributeList', ctypes.c_void_p)]


class PROCESS_INFORMATION(ctypes.Structure):
    _fields_ = [('hProcess', wt.HANDLE), ('hThread', wt.HANDLE),
                ('dwProcessId', wt.DWORD), ('dwThreadId', wt.DWORD)]


kernel32.CreatePipe.argtypes = [ctypes.POINTER(wt.HANDLE), ctypes.POINTER(wt.HANDLE),
                                ctypes.c_void_p, wt.DWORD]
kernel32.CreatePipe.restype = wt.BOOL
kernel32.CreatePseudoConsole.argtypes = [COORD, wt.HANDLE, wt.HANDLE, wt.DWORD,
                                         ctypes.POINTER(wt.HANDLE)]
kernel32.CreatePseudoConsole.restype = ctypes.c_long
kernel32.ClosePseudoConsole.argtypes = [wt.HANDLE]
kernel32.ClosePseudoConsole.restype = None
kernel32.ResizePseudoConsole.argtypes = [wt.HANDLE, COORD]
kernel32.ResizePseudoConsole.restype = ctypes.c_long
kernel32.InitializeProcThreadAttributeList.argtypes = [
    ctypes.c_void_p, wt.DWORD, wt.DWORD, ctypes.POINTER(ctypes.c_size_t)]
kernel32.InitializeProcThreadAttributeList.restype = wt.BOOL
kernel32.UpdateProcThreadAttribute.argtypes = [
    ctypes.c_void_p, wt.DWORD, ctypes.c_size_t, ctypes.c_void_p,
    ctypes.c_size_t, ctypes.c_void_p, ctypes.c_void_p]
kernel32.UpdateProcThreadAttribute.restype = wt.BOOL
kernel32.DeleteProcThreadAttributeList.argtypes = [ctypes.c_void_p]
kernel32.CreateProcessW.argtypes = [
    wt.LPCWSTR, wt.LPWSTR, ctypes.c_void_p, ctypes.c_void_p, wt.BOOL,
    wt.DWORD, ctypes.c_void_p, wt.LPCWSTR, ctypes.c_void_p,
    ctypes.POINTER(PROCESS_INFORMATION)]
kernel32.CreateProcessW.restype = wt.BOOL
kernel32.ReadFile.argtypes = [wt.HANDLE, ctypes.c_void_p, wt.DWORD,
                              ctypes.POINTER(wt.DWORD), ctypes.c_void_p]
kernel32.ReadFile.restype = wt.BOOL
kernel32.WriteFile.argtypes = [wt.HANDLE, ctypes.c_void_p, wt.DWORD,
                               ctypes.POINTER(wt.DWORD), ctypes.c_void_p]
kernel32.WriteFile.restype = wt.BOOL
kernel32.WaitForSingleObject.argtypes = [wt.HANDLE, wt.DWORD]
kernel32.WaitForSingleObject.restype = wt.DWORD
kernel32.GetExitCodeProcess.argtypes = [wt.HANDLE, ctypes.POINTER(wt.DWORD)]
kernel32.GetExitCodeProcess.restype = wt.BOOL
kernel32.CloseHandle.argtypes = [wt.HANDLE]
kernel32.CloseHandle.restype = wt.BOOL
kernel32.GetProcessId.argtypes = [wt.HANDLE]
kernel32.GetProcessId.restype = wt.DWORD


def _quote_argument(arg):
    if arg == '':
        return '""'
    if not any(c in arg for c in ' \t\n\v"'):
        return arg
    out = ['"']
    backslashes = 0
    for ch in arg:
        if ch == '\\':
            backslashes += 1
        elif ch == '"':
            out.append('\\' * (backslashes * 2 + 1))
            out.append('"')
            backslashes = 0
        else:
            out.append('\\' * backslashes)
            out.append(ch)
            backslashes = 0
    out.append('\\' * (backslashes * 2))
    out.append('"')
    return ''.join(out)


def build_command_line(args):
    return ' '.join(_quote_argument(a) for a in args)


class ConPtySession:
    def __init__(self, argv, cwd=None, cols=100, rows=30, env=None):
        self.argv = argv
        self.cwd = cwd
        self.cols = cols
        self.rows = rows
        self.output = bytearray()
        self._lock = threading.Lock()
        self._closed = False
        self._create(env or {})

    def _create(self, env):
        in_read = wt.HANDLE()
        in_write = wt.HANDLE()
        out_read = wt.HANDLE()
        out_write = wt.HANDLE()
        if not kernel32.CreatePipe(ctypes.byref(in_read), ctypes.byref(in_write), None, 0):
            raise ctypes.WinError(ctypes.get_last_error())
        if not kernel32.CreatePipe(ctypes.byref(out_read), ctypes.byref(out_write), None, 0):
            raise ctypes.WinError(ctypes.get_last_error())
        self.hpc = wt.HANDLE()
        hr = kernel32.CreatePseudoConsole(COORD(self.cols, self.rows), in_read, out_write, 0,
                                          ctypes.byref(self.hpc))
        if hr != 0:
            raise OSError(f'CreatePseudoConsole failed: 0x{hr & 0xffffffff:08x}')
        self.in_read = in_read
        self.out_write = out_write
        self.in_write = in_write
        self.out_read = out_read

        size = ctypes.c_size_t(0)
        kernel32.InitializeProcThreadAttributeList(None, 1, 0, ctypes.byref(size))
        attr_buf = ctypes.create_string_buffer(size.value)
        if not kernel32.InitializeProcThreadAttributeList(attr_buf, 1, 0, ctypes.byref(size)):
            raise ctypes.WinError(ctypes.get_last_error())
        if not kernel32.UpdateProcThreadAttribute(attr_buf, 0, PROC_THREAD_ATTRIBUTE_PSEUDOCONSOLE,
                                                  ctypes.c_void_p(self.hpc.value), ctypes.sizeof(wt.HANDLE),
                                                  None, None):
            raise ctypes.WinError(ctypes.get_last_error())
        startup = STARTUPINFOEXW()
        startup.StartupInfo.cb = ctypes.sizeof(STARTUPINFOEXW)
        startup.lpAttributeList = ctypes.cast(attr_buf, ctypes.c_void_p)
        info = PROCESS_INFORMATION()
        cmdline = ctypes.create_unicode_buffer(build_command_line(self.argv))

        old_env = {}
        if env:
            for key, value in env.items():
                old_env[key] = os.environ.get(key)
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = str(value)
        try:
            ok = kernel32.CreateProcessW(self.argv[0], cmdline, None, None, False,
                                         EXTENDED_STARTUPINFO_PRESENT,
                                         None, self.cwd, ctypes.byref(startup),
                                         ctypes.byref(info))
            if not ok:
                raise ctypes.WinError(ctypes.get_last_error())
        finally:
            for key, value in old_env.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value
            kernel32.DeleteProcThreadAttributeList(attr_buf)
        self.hProcess = info.hProcess
        self.hThread = info.hThread
        self.pid = info.dwProcessId
        kernel32.CloseHandle(self.hThread)
        self._reader = threading.Thread(target=self._read_loop, daemon=True)
        self._reader.start()

    def _read_loop(self):
        buf = ctypes.create_string_buffer(65536)
        read = wt.DWORD(0)
        while True:
            ok = kernel32.ReadFile(self.out_read, buf, len(buf), ctypes.byref(read), None)
            if not ok or read.value == 0:
                break
            data = buf.raw[:read.value]
            with self._lock:
                self.output.extend(data)
            if b'\x1b[6n' in data:
                self.write('\x1b[1;1R')
            if b'\x1b[c' in data:
                self.write('\x1b[?1;2c')
        with self._lock:
            self._closed = True

    def write(self, data):
        if isinstance(data, str):
            data = data.encode('utf-8')
        written = wt.DWORD(0)
        kernel32.WriteFile(self.in_write, data, len(data), ctypes.byref(written), None)

    def resize(self, cols, rows):
        self.cols, self.rows = cols, rows
        kernel32.ResizePseudoConsole(self.hpc, COORD(cols, rows))

    def text(self):
        with self._lock:
            return bytes(self.output)

    def wait_for(self, needle, timeout=10.0):
        if isinstance(needle, str):
            needle = needle.encode('utf-8')
        start = time.time()
        while time.time() - start < timeout:
            if needle in self.text():
                return True
            if self.poll() is not None:
                time.sleep(0.1)
                return needle in self.text()
            time.sleep(0.05)
        return False

    def poll(self):
        code = wt.DWORD(0)
        kernel32.GetExitCodeProcess(self.hProcess, ctypes.byref(code))
        return None if code.value == STILL_ACTIVE else code.value

    def wait(self, timeout=15.0):
        start = time.time()
        while time.time() - start < timeout:
            code = self.poll()
            if code is not None:
                return code
            time.sleep(0.05)
        return None

    def close(self):
        code = self.wait(5.0)
        if code is None:
            kernel32.TerminateProcess(self.hProcess, 1)
            code = self.wait(2.0)
        kernel32.ClosePseudoConsole(self.hpc)
        kernel32.CloseHandle(self.in_read)
        kernel32.CloseHandle(self.out_write)
        kernel32.CloseHandle(self.in_write)
        self._reader.join(3.0)
        kernel32.CloseHandle(self.out_read)
        kernel32.CloseHandle(self.hProcess)
        return code
