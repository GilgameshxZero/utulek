#!/usr/bin/env python3
"""End-to-end Linux TUI checks for newsboat_xp using tmux and local feeds."""
import os
from pathlib import Path
import shutil
import socket
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[1]
FIXTURES = ROOT / 'tests/fixtures'
WORK = ROOT / '.obj/checks/linux_tui'
TMUX = ['tmux', '-L', 'newsboat_xp_test', '-f', '/dev/null']
NEWSBOAT = Path(os.environ.get('NEWSBOAT', ROOT / '.bin/linux/newsboat'))
SYSTEM_NEWSBOAT = Path('/usr/bin/newsboat')
URLS = f'''http://127.0.0.1:18080/rss.xml
http://127.0.0.1:18080/atom.xml
http://127.0.0.1:18080/latin1.xml
"query:Unread:unread = \\"yes\\""
'''

checks = []


def check(name, condition, detail=''):
    checks.append((name, bool(condition), detail))
    status = 'PASS' if condition else 'FAIL'
    print(f'{status} {name}' + (f': {detail}' if detail and not condition else ''))


def tmux(*args):
    return subprocess.run(TMUX + list(args), text=True, capture_output=True, check=False)


def capture():
    return tmux('capture-pane', '-t', 'nb', '-p').stdout


def send(keys, delay=0.35):
    tmux('send-keys', '-t', 'nb', *keys)
    time.sleep(delay)


def wait_for(token, timeout=10.0):
    start = time.time()
    while time.time() - start < timeout:
        if token in capture():
            return True
        time.sleep(0.1)
    return False


def start_session(home, refresh=False):
    tmux('kill-server')
    flag = ' -r' if refresh else ''
    cmd = (f'cd {home} && HOME={home} PATH={home}/bin:$PATH TERM=xterm-256color '
           f'{NEWSBOAT} -C config -u urls -c cache.db{flag}')
    result = tmux('new-session', '-d', '-s', 'nb', '-x', '120', '-y', '35', cmd)
    if result.returncode != 0:
        raise RuntimeError(result.stderr)


def write_env(home):
    home.mkdir(parents=True, exist_ok=True)
    shutil.copy(FIXTURES / 'monochrome-config', home / 'config')
    (home / 'urls').write_text(URLS)
    (home / '.newsboat').symlink_to(home)
    bindir = home / 'bin'
    bindir.mkdir(exist_ok=True)
    for name in ('xdg-open', 'clip'):
        script = bindir / name
        script.write_text(f'#!/bin/sh\necho "{name} $*" >> "$HOME/browser.log"\n')
        script.chmod(0o755)


def ensure_fixture_server():
    import urllib.request
    try:
        urllib.request.urlopen('http://127.0.0.1:18080/rss.xml', timeout=1).read(1)
        return None
    except Exception:
        proc = subprocess.Popen([sys.executable, '-m', 'http.server', '18080',
                                 '--bind', '127.0.0.1', '--directory', str(FIXTURES)],
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        for _ in range(50):
            try:
                urllib.request.urlopen('http://127.0.0.1:18080/rss.xml', timeout=1).read(1)
                return proc
            except Exception:
                time.sleep(0.1)
        raise RuntimeError('fixture server did not start')


def main():
    server = ensure_fixture_server()
    try:
        return run_checks()
    finally:
        if server is not None:
            server.terminate()
            server.wait(timeout=5)


def run_checks():
    if WORK.exists():
        shutil.rmtree(WORK)
    WORK.mkdir(parents=True)
    env = os.environ.copy()
    env['HOME'] = str(WORK / 'home')
    (WORK / 'home').mkdir()

    # Headless cache/feeds/encoding checks.
    headless = WORK / 'headless'
    write_env(headless)
    reload = subprocess.run([NEWSBOAT, '-C', 'config', '-u', 'urls', '-c', 'cache.db',
                             '-q', '-x', 'reload'], cwd=headless, env={**env, 'HOME': str(headless)},
                            text=True, capture_output=True, timeout=40)
    check('headless reload exits cleanly', reload.returncode == 0 and reload.stderr == '',
          f'rc={reload.returncode} stderr={reload.stderr!r}')
    unread = subprocess.run([NEWSBOAT, '-C', 'config', '-u', 'urls', '-c', 'cache.db',
                             '-q', '-x', 'print-unread'], cwd=headless,
                            env={**env, 'HOME': str(headless)}, text=True,
                            capture_output=True, timeout=20)
    check('headless 5 unread', unread.stdout.strip() == '5 unread articles', unread.stdout)
    opml = subprocess.run([NEWSBOAT, '-C', 'config', '-u', 'urls', '-c', 'cache.db', '-q', '-e'],
                          cwd=headless, env={**env, 'HOME': str(headless)}, text=True,
                          capture_output=True, timeout=20)
    check('OPML lists 3 feeds', opml.stdout.count('<outline type="rss"') == 3, opml.stdout)
    rows = subprocess.run(['sqlite3', '-readonly', 'cache.db',
                           "select title, content from rss_item order by title;"],
                          cwd=headless, text=True, capture_output=True)
    for expected in ['Caf|café naïve', 'First fixture article|First body with Grüße, 日本語 and an emoji 😀.',
                     'Third fixture article|Third body.']:
        check(f'cache text {expected.split("|")[0]}', expected in rows.stdout, rows.stdout)
    sys_unread = subprocess.run([SYSTEM_NEWSBOAT, '-C', 'config', '-u', 'urls', '-c',
                                 'cache.db', '-q', '-x', 'print-unread'], cwd=headless,
                                env={**env, 'HOME': str(headless)}, text=True,
                                capture_output=True, timeout=20)
    check('system newsboat reads our cache', sys_unread.stdout.strip() == '5 unread articles',
          sys_unread.stdout + sys_unread.stderr)

    # Download queue created by enqueue.
    home = WORK / 'tui'
    write_env(home)
    start_session(home, refresh=True)
    ok = wait_for('Fixture RSS') and wait_for('Fixture Atom') and wait_for('Latin-1 Fixture')
    check('TUI feed list loads', ok, capture()[:600])
    screen = capture()
    check('TUI feed counts', '(3/3) Fixture RSS' in screen and '(1/1) Fixture Atom' in screen
          and '(1/1) Latin-1 Fixture' in screen and '(5/5) Unread' in screen, screen[:600])

    send(['Enter'])
    ok = wait_for('First fixture article') and wait_for('Second fixture article')
    check('article list shows items', ok, capture()[:600])

    send(['Enter'])
    ok = wait_for('Grüße, 日本語 and an emoji') and wait_for('Link: http://example.invalid/rss/first')
    check('article view renders Unicode and link', ok, capture()[:600])

    # Macro `c` (macro-prefix + c) sets browser to clip and opens; `o` uses restored xdg-open.
    send([',', 'c'])
    time.sleep(0.5)
    log = (home / 'browser.log').read_text() if (home / 'browser.log').exists() else ''
    check('macro c uses clip browser', 'clip http://example.invalid/rss/first' in log, log)
    send(['o'])
    time.sleep(0.5)
    log = (home / 'browser.log').read_text() if (home / 'browser.log').exists() else ''
    check('macro restores xdg-open browser', 'xdg-open http://example.invalid/rss/first' in log, log)

    # Return to the article list (quitting the article marks it read), enqueue the
    # third article, and return to the feed list. Uppercase J moves between items.
    send(['q'])
    send(['J', 'J'])
    send(['e'])
    queue_path = home / 'queue'
    if not queue_path.exists():
        queue_path = home / '.newsboat/queue'
    queue = queue_path.read_text() if queue_path.exists() else ''
    check('enqueue writes podcast queue', 'audio.wav' in queue, queue)
    send(['q'])
    ok = wait_for('(2/3) Fixture RSS') and wait_for('(4/5) Unread')
    check('read state reflected in feed counts', ok, capture()[:600])

    # Query feed: four unread articles across all feeds. List movement in 2.36
    # defaults is the arrow keys (Shift+J/K are next/previous entries).
    send(['Down', 'Down', 'Down'])
    send(['Enter'])
    ok = wait_for('Atom entry one') and wait_for('Second fixture article') and wait_for('Caf')
    screen = capture()
    check('query feed lists unread across feeds', ok and 'First fixture article' not in screen,
          screen[:700])
    send(['q'])

    # Search articles from the article list.
    send(['Up', 'Up', 'Up'])
    send(['Enter'])
    wait_for('First fixture article')
    send(['/'])
    send(['Second fixture article', 'Enter'])
    ok = wait_for('Second fixture article') and wait_for('Fixture RSS')
    check('search results dialog', ok, capture()[:500])
    send(['q'])
    send(['q'])
    time.sleep(0.3)

    # Resize and restore.
    tmux('resize-window', '-t', 'nb', '-x', '80', '-y', '24')
    time.sleep(0.6)
    check('resize keeps feed list', 'Fixture RSS' in capture(), capture()[:400])
    tmux('resize-window', '-t', 'nb', '-x', '120', '-y', '35')
    time.sleep(0.6)

    # Lock conflict while the TUI holds the cache lock.
    try:
        second = subprocess.run([NEWSBOAT, '-C', 'config', '-u', 'urls', '-c', 'cache.db'],
                                cwd=home, env={**env, 'HOME': str(home)}, text=True,
                                capture_output=True, timeout=5)
        second_rc = second.returncode
        second_out = second.stdout + second.stderr
    except subprocess.TimeoutExpired as exc:
        second_rc = 'timeout'
        second_out = (exc.stdout or b'').decode() + (exc.stderr or b'').decode()
    check('second instance refused by lock',
          second_rc == 1 and 'already running' in second_out,
          f'rc={second_rc} out={second_out!r}')

    send(['q'])
    time.sleep(0.5)
    # Restart confirms read state persisted; opening the query feed refreshes it.
    start_session(home)
    ok = wait_for('(2/3) Fixture RSS')
    check('read state persists across restart', ok, capture()[:600])
    send(['Down', 'Down', 'Down'])
    send(['Enter'])
    ok = (wait_for('Atom entry one') and wait_for('Second fixture article') and wait_for('Caf'))
    check('query feed after restart excludes read article',
          ok and 'First fixture article' not in capture(), capture()[:700])
    send(['q'])
    time.sleep(0.4)
    tmux('kill-server')

    tmux('kill-server')
    # Podboat downloads the queued audio to its destination path.
    pod_dir = WORK / 'pod'
    pod_dir.mkdir()
    target = pod_dir / 'audio.wav'
    (pod_dir / 'queue').write_text(f'http://127.0.0.1:18080/audio.wav "{target}"\n')
    (pod_dir / 'config').write_text('player /bin/true\n')
    tmux('new-session', '-d', '-s', 'pb', '-x', '100', '-y', '25',
         f'cd {pod_dir} && HOME={pod_dir} TERM=xterm-256color '
         f'{NEWSBOAT.parent / "podboat"} -C config -q queue')
    time.sleep(1.0)
    tmux('send-keys', '-t', 'pb', 'd')
    start = time.time()
    while time.time() - start < 8 and not target.exists():
        time.sleep(0.1)
    check('podboat downloads queued file',
          target.exists() and target.read_bytes() == (FIXTURES / 'audio.wav').read_bytes(),
          f'exists={target.exists()}')
    tmux('send-keys', '-t', 'pb', 'q')
    time.sleep(0.5)
    tmux('kill-server')

    failed = [name for name, ok, _ in checks if not ok]
    print(f'\n{len(checks) - len(failed)}/{len(checks)} checks passed')
    if failed:
        print('FAILED: ' + ', '.join(failed))
        return 1
    if not os.environ.get('NB_KEEP'):
        shutil.rmtree(WORK, ignore_errors=True)
    return 0


if __name__ == '__main__':
    sys.exit(main())
