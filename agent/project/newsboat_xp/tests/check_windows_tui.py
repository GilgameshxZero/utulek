#!/usr/bin/env python3
"""End-to-end Windows ConPTY checks for newsboat_xp (run on Windows)."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time

sys.stdout.reconfigure(encoding='utf-8', errors='replace')
sys.stderr.reconfigure(encoding='utf-8', errors='replace')

sys.path.insert(0, str(Path(__file__).resolve().parent))
from conpty import ConPtySession

ROOT = Path(os.environ.get('NB_STAGE', Path(__file__).resolve().parents[1]))
FIXTURES = Path(__file__).resolve().parent / 'fixtures'
NEWSBOAT = Path(os.environ.get('NB_EXE', ROOT / 'newsboat.exe'))
PODBOAT = Path(os.environ.get('NB_PODBOAT', ROOT / 'podboat.exe'))
FIXTURE_HOST = os.environ.get('FIXTURE_HOST', 'http://10.8.40.42:18080')
WORK = Path(os.environ.get('NB_WORK', ROOT / 'work'))

checks = []


def check(name, condition, detail=''):
    checks.append((name, bool(condition), detail))
    status = 'PASS' if condition else 'FAIL'
    print(f'{status} {name}' + (f': {detail}' if detail and not condition else ''), flush=True)


def write_env(home):
    if home.exists():
        shutil.rmtree(home)
    home.mkdir(parents=True)
    shutil.copy(FIXTURES / 'monochrome-config', home / 'config')
    urls = (FIXTURES / 'urls-windows').read_text(encoding='utf-8').replace('{{HOST}}', FIXTURE_HOST)
    (home / 'urls').write_text(urls, encoding='utf-8', newline='\n')
    bindir = home / 'bin'
    bindir.mkdir()
    log = ROOT / 'browser.log'
    if log.exists():
        log.unlink()
    for name in ('xdg-open', 'clip'):
        script = bindir / f'{name}.bat'
        script.write_text(
            f'@echo off\r\necho {name} %*>>"{log}"\r\n', encoding='ascii')
    return bindir, log


def run_headless(home, bindir, args, timeout=40):
    env = os.environ.copy()
    env['HOME'] = str(home)
    env['USERPROFILE'] = str(home)
    env['PATH'] = str(bindir) + os.pathsep + env.get('PATH', '')
    return subprocess.run([str(NEWSBOAT), *args], cwd=home, env=env,
                          text=True, encoding='utf-8', errors='replace',
                          capture_output=True, timeout=timeout)


def main():
    if WORK.exists():
        shutil.rmtree(WORK)
    # Exercise non-ASCII and spaces in the working directory.
    unicode_dir = WORK / 'work space & 日本語 ü'
    write_env(unicode_dir)
    bindir, blog = write_env(unicode_dir)
    cache = unicode_dir / 'cache.db'
    common = ['-C', 'config', '-u', 'urls', '-c', 'cache.db',
              '--queue-file', 'queue', '--search-history-file', 'history.search',
              '--cmdline-history-file', 'history.cmdline']
    env = os.environ.copy()
    env['HOME'] = str(unicode_dir)
    env['USERPROFILE'] = str(unicode_dir)
    env['PATH'] = str(bindir) + os.pathsep + env.get('PATH', '')

    version = subprocess.run([str(NEWSBOAT), '--version'], env=env, text=True,
                             encoding='utf-8', capture_output=True, timeout=15)
    check('version reports 2.36.0', 'Newsboat 2.36.0' in version.stdout, version.stdout)
    check('version links Schannel curl', 'Schannel' in version.stdout, version.stdout)

    reload = run_headless(unicode_dir, bindir, common + ['-q', '-x', 'reload'])
    check('headless reload exits cleanly', reload.returncode == 0 and reload.stderr == '',
          f'rc={reload.returncode} out={reload.stdout!r} err={reload.stderr!r}')
    unread = run_headless(unicode_dir, bindir, common + ['-q', '-x', 'print-unread'])
    check('headless 5 unread', unread.stdout.strip() == '5 unread articles', unread.stdout)
    opml = run_headless(unicode_dir, bindir, common + ['-q', '-e'])
    check('OPML lists 3 feeds', opml.stdout.count('<outline type="rss"') == 3, opml.stdout)
    # Encoding conversion through libiconv on Windows.
    try:
        rows = subprocess.run(['sqlite3', '-readonly', str(cache),
                               "select title, content from rss_item order by title;"],
                              text=True, encoding='utf-8', errors='replace',
                              capture_output=True)
    except FileNotFoundError:
        rows = None
    if rows is not None and rows.returncode == 0:
        check('Latin-1 content converted', 'Caf|café naïve' in rows.stdout, rows.stdout)
        check('UTF-8 content preserved', 'Grüße, 日本語 and an emoji 😀.' in rows.stdout, rows.stdout)
    else:
        print('sqlite3 not available on Windows host; skipping direct row check')

    # TUI in ConPTY.
    session = ConPtySession([str(NEWSBOAT), *common, '-r'], cwd=str(unicode_dir),
                            cols=120, rows=35, env={'HOME': str(unicode_dir),
                            'USERPROFILE': str(unicode_dir), 'TMP': str(unicode_dir),
                            'TEMP': str(unicode_dir),
                            'PATH': str(bindir) + os.pathsep + env.get('PATH', '')})
    try:
        ok = (session.wait_for('Fixture RSS') and session.wait_for('Fixture Atom')
              and session.wait_for('Latin-1 Fixture')
              and session.wait_for('(1/1) Latin-1 Fixture')
              and session.wait_for('(5/5) Unread'))
        screen = session.text().decode('utf-8', 'replace')
        check('TUI feed list loads', ok, screen[-1500:])
        check('TUI feed counts', '(3/3) Fixture RSS' in screen and '(1/1) Fixture Atom' in screen
              and '(1/1) Latin-1 Fixture' in screen and '(5/5) Unread' in screen, screen[-1500:])

        session.write('\r')
        ok = session.wait_for('First fixture article') and session.wait_for('Second fixture article')
        check('article list shows items', ok, session.text().decode('utf-8', 'replace')[-1200:])

        session.write('\r')
        ok = (session.wait_for('Grüße, 日本語 and an emoji')
              and session.wait_for('Link: http://example.invalid/rss/first'))
        check('article view renders Unicode and link', ok,
              session.text().decode('utf-8', 'replace')[-1500:])

        session.write(',c')
        time.sleep(0.8)
        log = blog.read_text(encoding='utf-8', errors='replace') if blog.exists() else ''
        normalized = log.replace("'", '').replace('"', '')
        check('macro c uses clip browser (bat launcher)',
              'clip http://example.invalid/rss/first' in normalized, log)
        session.write('o')
        time.sleep(0.8)
        log = blog.read_text(encoding='utf-8', errors='replace') if blog.exists() else ''
        normalized = log.replace("'", '').replace('"', '')
        check('macro restores xdg-open browser (bat launcher)',
              'xdg-open http://example.invalid/rss/first' in normalized, log)
        check('process still alive after browser launch', session.poll() is None, str(session.poll()))

        session.resize(80, 24)
        time.sleep(0.8)
        check('resize smaller keeps article view',
              'First fixture article' in session.text().decode('utf-8', 'replace'),
              session.text().decode('utf-8', 'replace')[-1000:])
        session.resize(120, 35)
        time.sleep(0.8)

        # Leave article view (marks read), enqueue third article with Shift+J, return to feed list.
        session.write('q')
        time.sleep(0.4)
        session.write('JJ')
        time.sleep(0.4)
        session.write('e')
        time.sleep(0.6)
        queue_files = list(unicode_dir.rglob('queue'))
        queue_text = '\n'.join(q.read_text(errors='replace') for q in queue_files)
        check('enqueue writes podcast queue', 'audio.wav' in queue_text,
              queue_text if queue_text else 'missing')
        session.write('q')
        ok = session.wait_for('(2/3) Fixture RSS') and session.wait_for('(4/5) Unread')
        check('read state reflected in feed counts', ok,
              session.text().decode('utf-8', 'replace')[-1200:])

        # Query feed (arrow keys move list entries in 2.36 defaults).
        mark = len(session.text())
        session.write('\x1b[B\x1b[B\x1b[B\r')
        ok = (session.wait_for('Atom entry one') and session.wait_for('Second fixture article')
              and session.wait_for('Caf'))
        screen = session.text()[mark:].decode('utf-8', 'replace')
        check('query feed lists unread across feeds', ok and 'First fixture article' not in screen,
              screen[-1500:])
        session.write('q')
        time.sleep(0.4)

        # Search from article list.
        session.write('\x1b[A\x1b[A\x1b[A\r')
        session.wait_for('First fixture article')
        session.write('/')
        time.sleep(0.3)
        session.write('Second fixture article\r')
        ok = session.wait_for('Second fixture article')
        check('search results dialog', ok, session.text().decode('utf-8', 'replace')[-1000:])
        session.write('q')
        time.sleep(0.3)
        session.write('q')
        time.sleep(0.4)

        check('back at feed list before lock test',
              '(2/3) Fixture RSS' in session.text().decode('utf-8', 'replace'),
              session.text().decode('utf-8', 'replace')[-1000:])
        second = subprocess.run([str(NEWSBOAT), *common], cwd=unicode_dir, env=env,
                                text=True, encoding='utf-8', errors='replace',
                                capture_output=True, timeout=6)
        lock_output = second.stdout + second.stderr
        check('second instance refused by lock',
              second.returncode == 1 and 'already running' in lock_output
              and 'PID: 0' not in lock_output and 'PID: ' in lock_output,
              f'rc={second.returncode} out={lock_output!r}')

        session.write('q')
        code = session.wait(8.0)
        check('clean quit', code == 0, f'exit={code}')
    finally:
        session.close()

    # Restart persistence and query refresh.
    session = ConPtySession([str(NEWSBOAT), *common], cwd=str(unicode_dir),
                            cols=120, rows=35, env={'HOME': str(unicode_dir),
                            'USERPROFILE': str(unicode_dir), 'TMP': str(unicode_dir),
                            'TEMP': str(unicode_dir),
                            'PATH': str(bindir) + os.pathsep + env.get('PATH', '')})
    try:
        ok = session.wait_for('(2/3) Fixture RSS')
        check('read state persists across restart', ok,
              session.text().decode('utf-8', 'replace')[-1200:])
        mark = len(session.text())
        session.write('\x1b[B\x1b[B\x1b[B\r')
        ok = (session.wait_for('Atom entry one') and session.wait_for('Second fixture article')
              and session.wait_for('Caf'))
        screen = session.text()[mark:].decode('utf-8', 'replace')
        check('query feed after restart excludes read article',
              ok and 'First fixture article' not in screen, screen[-1500:])
        session.write('q')
        time.sleep(0.3)
        session.write('q')
        code = session.wait(8.0)
        check('clean second quit', code == 0, f'exit={code}')
    finally:
        session.close()

    pod = subprocess.run([str(PODBOAT), '-h'], env=env, text=True,
                         encoding='utf-8', errors='replace', capture_output=True, timeout=15)
    check('podboat usage', 'Podboat 2.36.0' in pod.stdout and 'usage ' in pod.stdout,
          pod.stdout + pod.stderr)

    # Podboat downloads the audio queued by the TUI to the Unicode/space path.
    queue_files = list(unicode_dir.rglob('queue'))
    pod_config = unicode_dir / 'podboat-config'
    pod_config.write_text('', encoding='utf-8')
    audio_target = unicode_dir / 'audio.wav'
    if audio_target.exists():
        audio_target.unlink()
    if queue_files:
        pod_env = {'HOME': str(unicode_dir), 'USERPROFILE': str(unicode_dir),
                   'TMP': str(unicode_dir), 'TEMP': str(unicode_dir),
                   'PATH': str(bindir) + os.pathsep + env.get('PATH', '')}
        pod_session = ConPtySession([str(PODBOAT), '-C', str(pod_config), '-q', str(queue_files[0])],
                                    cwd=str(unicode_dir), cols=100, rows=25, env=pod_env)
        try:
            time.sleep(0.8)
            pod_session.write('d')
            start = time.time()
            while time.time() - start < 8:
                candidates = list(unicode_dir.rglob('audio.wav'))
                if candidates:
                    break
                time.sleep(0.1)
            candidates = list(unicode_dir.rglob('audio.wav'))
            fixture = (FIXTURES / 'audio.wav').read_bytes()
            check('podboat downloads queued file',
                  bool(candidates) and candidates[0].read_bytes() == fixture,
                  f'candidates={candidates} screen={pod_session.text()[-400:]!r}')
            pod_session.write('q')
            pod_code = pod_session.wait(5)
            check('podboat clean quit', pod_code == 0, f'exit={pod_code}')
        finally:
            pod_session.close()
    else:
        check('podboat downloads queued file', False, 'queue file missing')

    failed = [name for name, ok, _ in checks if not ok]
    print(f'\n{len(checks) - len(failed)}/{len(checks)} checks passed')
    if failed:
        print('FAILED: ' + ', '.join(failed))
        return 1
    if not os.environ.get('NB_KEEP'):
        shutil.rmtree(WORK, ignore_errors=True)
        log = ROOT / 'browser.log'
        if log.exists():
            log.unlink()
    return 0


if __name__ == '__main__':
    sys.exit(main())
