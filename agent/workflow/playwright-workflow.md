# Playwright workflow

Use headless Playwright by default, including for signed-in tasks. The user authorizes reusing their existing cookies and other authentication session data in a separate headless browser without additional approval. Reuse only what the task needs, keep session data private, and remove temporary session copies after the task.

The user prefers headless Playwright with their copied cookies whenever a site is likely to resist plain fetching or require a signed-in session — marketplaces, search engines, social sites, and price trackers especially. Try that route before falling back to unauthenticated URL fetches or a search-engine proxy; only skip it when the session adds nothing to the page.

## When no browser tool is connected

If the session has no Playwright MCP browser tool, drive the system Chromium headlessly instead of falling back to plain `curl`/`FetchURL`. Prefer this over an unauthenticated fetch whenever a search engine or JS-rendered page is involved — the user expects web research to go through a real browser.

```bash
chromium --headless=new --no-sandbox --disable-gpu \
  --user-data-dir="$PWD/.obj/<task>/profile" \
  --virtual-time-budget=15000 --dump-dom "<url>" > page.html
```

Then strip tags (`python3` + `re`, or `sed`) and grep for the terms; a raw `--dump-dom` is mostly script noise.

Search engines, tested from this host on 2026-11-28:

* Working, use first: SearXNG at `https://priv.au/search?q=...` (render it in Chromium; parse `article.result` blocks) and Marginalia at `https://search.marginalia.nu/search?query=...` (small index, but strong on exact quoted phrases from blogs/forums).
* Blocked or poisoned — don't waste turns: Google (CAPTCHA for this egress IP), Bing (returns one irrelevant spam site for every query), DuckDuckGo HTML (CAPTCHA), Brave (slider CAPTCHA), Startpage (403), Qwant (403).
* Vendor sites that strand the browser (HP support pages return an empty DOM) or curl (`HTTP/2 stream reset`): read through the public text proxy `https://r.jina.ai/<full-url>`, which returns clean Markdown including JS-rendered content.
* Official PDFs are usually reachable directly; extract with `pdftotext`.

Put profiles and dumps in a task directory under `.obj/` and delete it when done.

Use the user's currently open browser or attach to their existing browser session only when they explicitly request it for the current task. If headless access is unavailable, explain the limitation and ask before using their open browser.

Do not generate Playwright logs or log artifacts by default. Avoid enabling debug logging or saving browser, console, network, trace, video, or test-run output to log files. Keep routine Playwright output minimal. Generate logs or related artifacts only when the user explicitly asks for them or they are necessary to diagnose a specific issue.

The connected Playwright browser tool automatically writes page snapshots under `.playwright-mcp/` during navigation and can also leave `console-*.log` files there. The tool does not expose a way to disable the automatic snapshots. After each task using the tool, remove generated snapshots and logs unless the user explicitly requested their retention. Check the hidden `.playwright-mcp/` directory itself when confirming cleanup; reading this workflow does not verify that artifacts were removed.

When reusing this Linux Chromium profile in a separate Playwright browser, exclude Playwright's `--password-store=basic` and `--use-mock-keychain` defaults via `ignore_default_args`. Its stored cookies use the desktop keyring (v11); forcing the basic store caused copied Google authentication cookies to disappear and Google Voice to redirect to its public landing page. With the desktop D-Bus/keyring session available and those defaults excluded, the private temporary profile loaded the cookies and Google Voice login worked headlessly. Copy live cookie SQLite databases using SQLite backup, and delete the temporary profile afterward. Never print cookie values or save them in tracked files.
