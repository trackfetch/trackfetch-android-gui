# SPDX-License-Identifier: GPL-3.0-or-later
"""Android-facing wrapper around :mod:`trackfetch.bridge`.

Kotlin must only call the functions below. Keep this module free of Android
imports so it can also be exercised from CPython in host-side tests.

Two Android-specific adaptations live here:

* ``initialize`` applies the environment prepared by Kotlin (HOME, cache and
  DENO directories, PATH with the executable shims).
* ``yt-dlp`` is executed *in process*. Android 10+ forbids executing files from
  the app data directory, and Chaquopy has no standalone Python interpreter, so
  trackfetch's ``subprocess`` calls to ``yt-dlp`` are served by ``yt_dlp.main``
  in a background thread with faithful ``Popen``/``run`` semantics. Everything
  else (ffmpeg, ffprobe, deno) is a real Android binary executed from
  ``nativeLibraryDir``.
"""

import contextlib
import json
import os
import queue
import re
import signal
import subprocess
import sys
import threading
import traceback

__all__ = [
    "activate_ytdlp_update",
    "cancel_run",
    "initialize",
    "parse_songs_json",
    "run_json",
    "schema_json",
    "tool_status_json",
    "validate_config_json",
    "ytdlp_status_json",
]

_cancel_event = None
_cancel_lock = threading.Lock()


def _bridge():
    from trackfetch import bridge

    return bridge


def _ok(**payload):
    payload.setdefault("ok", True)
    return json.dumps(payload, ensure_ascii=False, default=str)


def _error(exc):
    return json.dumps(
        {"ok": False, "error": str(exc), "error_type": type(exc).__name__},
        ensure_ascii=False,
    )


# ---------------------------------------------------------------------------
# Environment and tool status
# ---------------------------------------------------------------------------


def initialize(env_json: str) -> str:
    """Apply the environment built by Kotlin and report the runtime details."""
    try:
        env = json.loads(env_json or "{}")
        for key, value in env.items():
            if value is None:
                continue
            os.environ[str(key)] = str(value)

        for key in ("HOME", "TMPDIR", "DENO_DIR", "TRACKFETCH_CACHE_DIR"):
            path = os.environ.get(key)
            if path:
                os.makedirs(path, exist_ok=True)

        return _ok(
            executable=sys.executable,
            version=sys.version.split()[0],
            home=os.environ.get("HOME"),
            path=os.environ.get("PATH"),
        )
    except Exception as exc:  # pragma: no cover - defensive
        return _error(exc)


def _tool_version(command):
    try:
        result = subprocess.run(
            command,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            timeout=30,
        )
        output = (result.stdout or result.stderr or "").strip().splitlines()
        return {
            "ok": result.returncode == 0,
            "version": output[0] if output else "",
            "returncode": result.returncode,
        }
    except Exception as exc:
        return {"ok": False, "version": "", "error": str(exc)}


def tool_status_json() -> str:
    """Report ffmpeg/ffprobe/deno locations and versions."""
    import shutil

    tools = {}
    for name in ("ffmpeg", "ffprobe", "deno"):
        path = shutil.which(name)
        entry = {"path": path, "present": path is not None}
        if path:
            entry.update(_tool_version([path, "-version"] if name != "deno" else [path, "--version"]))
            if not entry.get("version"):
                entry.update(_tool_version([path, "--version"]))
        tools[name] = entry

    return _ok(tools=tools)


def _ytdlp_info():
    import yt_dlp

    return {
        "version": getattr(getattr(yt_dlp, "version", None), "__version__", None),
        "module": getattr(yt_dlp, "__file__", None),
    }


def ytdlp_status_json() -> str:
    try:
        return _ok(**(_ytdlp_info()))
    except Exception as exc:
        return _error(exc)


def activate_ytdlp_update(path: str) -> str:
    """Put a verified pure-Python yt-dlp copy ahead of the bundled one.

    Returns ``ok: false`` (without raising) when the copy cannot be imported, so
    the caller can fall back to the bundled version.
    """
    try:
        if not path or not os.path.isdir(os.path.join(path, "yt_dlp")):
            raise RuntimeError("yt-dlp update directory is incomplete")

        for name in list(sys.modules):
            if name == "yt_dlp" or name.startswith("yt_dlp."):
                del sys.modules[name]

        while path in sys.path:
            sys.path.remove(path)
        sys.path.insert(0, path)

        info = _ytdlp_info()
        if not info.get("version"):
            raise RuntimeError("yt-dlp update has no version metadata")
        if not str(info.get("module") or "").startswith(path):
            raise RuntimeError("yt-dlp update was not imported from the update path")
        return _ok(**info, updated=True)
    except Exception as exc:
        # Roll back to the bundled copy.
        while path in sys.path:
            sys.path.remove(path)
        for name in list(sys.modules):
            if name == "yt_dlp" or name.startswith("yt_dlp."):
                del sys.modules[name]
        return _error(exc)


# ---------------------------------------------------------------------------
# Lyrics fallback
# ---------------------------------------------------------------------------

_LYRICS_BRACKETS_RE = re.compile(r"\s*[\(\[][^\)\]]*[\)\]]\s*$")


def _install_lyrics_fallback():
    """Improve LRCLIB hit rate without changing the engine package itself.

    Some Russian/Ukrainian titles are published on LRCLIB with a trailing
    parenthetical (for example a TV-series note) or under a transliterated
    artist name. The engine's strict metadata scorer rejects those even when
    the artist and base title match. Try the engine's normal lookup first;
    only when it finds nothing, retry with trailing bracketed title notes
    stripped and, as a last resort, by track title alone.
    """
    try:
        from trackfetch.core import pipeline
        from trackfetch.metadata import lyrics as lyrics_mod
    except ImportError:
        # Host-side tests may run without the engine's optional runtime deps.
        return

    if getattr(lyrics_mod, "_android_fallback_installed", False):
        return

    original_select = lyrics_mod.select_lyrics

    def select_with_stripped_brackets(results, artist, title, duration=None, *args, **kwargs):
        selected = original_select(results, artist, title, duration, *args, **kwargs)
        if selected is not None:
            return selected
        cleaned = []
        for item in results or []:
            if not isinstance(item, dict):
                continue
            candidate = dict(item)
            track_name = candidate.get("trackName")
            if isinstance(track_name, str):
                candidate["trackName"] = _LYRICS_BRACKETS_RE.sub("", track_name).strip()
            cleaned.append(candidate)
        if not cleaned:
            return None
        return original_select(cleaned, artist, title, duration, *args, **kwargs)

    lyrics_mod.select_lyrics = select_with_stripped_brackets

    original_fetch = pipeline.fetch_lyrics

    def fetch_with_title_fallback(artist, title, runtime=None, timeout=None, duration=None):
        selected = original_fetch(
            artist,
            title,
            runtime,
            **({"timeout": timeout} if timeout is not None else {}),
            duration=duration,
        )
        if selected is not None:
            return selected
        if artist and title:
            try:
                return original_fetch(
                    "",
                    title,
                    runtime,
                    **({"timeout": timeout} if timeout is not None else {}),
                    duration=duration,
                )
            except Exception:
                return None
        return None

    pipeline.fetch_lyrics = fetch_with_title_fallback
    lyrics_mod._android_fallback_installed = True


# ---------------------------------------------------------------------------
# Bridge calls
# ---------------------------------------------------------------------------


def schema_json() -> str:
    """Return the complete trackfetch config schema as JSON."""
    try:
        return _ok(schema=_bridge().config_schema())
    except Exception as exc:
        return _error(exc)


def validate_config_json(config_json: str) -> str:
    """Validate a JSON config object and return the normalised JSON object."""
    try:
        config = json.loads(config_json)
        return _ok(config=_bridge().validate_config(config))
    except Exception as exc:
        return _error(exc)


_SIMPLE_SEPARATOR_RE = re.compile(
    r"[\u00a0\u2000-\u200a\u202f\u205f\u3000]+"
    r"[-\u2010-\u2015\u2212\ufe58\ufe63\uff0d]"
    r"[\u00a0\u2000-\u200a\u202f\u205f\u3000]+"
)
_ONE_SIDED_SEPARATOR_RE = re.compile(
    r"(?:[\u00a0\u2000-\u200a\u202f\u205f\u3000]+"
    r"[-\u2010-\u2015\u2212\ufe58\ufe63\uff0d]"
    r"|[-\u2010-\u2015\u2212\ufe58\ufe63\uff0d]"
    r"[\u00a0\u2000-\u200a\u202f\u205f\u3000]+)"
)
_UNICODE_DASH_RE = re.compile(r"[\u2010-\u2015\u2212\ufe58\ufe63\uff0d]")
_WHITESPACE_RE = re.compile(r"[\u00a0\u2000-\u200a\u202f\u205f\u3000]")


def _normalize_song_line(line):
    """Accept the dash variants phones and music sites paste into set lists.

    trackfetch's CLI parser only accepts an ASCII ``" - "`` separator. Android
    keyboards and copy-pasted titles often contain en/em dashes, non-breaking
    spaces or missing spaces around the dash, so normalise those before calling
    the bridge. Non-string entries (already parsed pairs/objects) pass through.
    """
    if not isinstance(line, str):
        return line
    text = (
        line.replace("\ufeff", "")
        .replace("\u200b", "")
        .replace("\u200c", "")
        .replace("\u200d", "")
    )
    text = _WHITESPACE_RE.sub(" ", text).strip()
    if not text:
        return text

    for pattern in (_SIMPLE_SEPARATOR_RE, _UNICODE_DASH_RE, _ONE_SIDED_SEPARATOR_RE):
        match = pattern.search(text)
        if match is None:
            continue
        artist = text[: match.start()].strip()
        title = text[match.end() :].strip()
        if artist and title:
            return f"{artist} - {title}"

    # Bare Cyrillic "Артист-Название" (for example pasted from a filename).
    if text.count("-") == 1 and any(ord(ch) > 127 for ch in text):
        artist, title = (part.strip() for part in text.split("-", 1))
        if artist and title:
            return f"{artist} - {title}"
    return text


def parse_songs_json(songs_json) -> str:
    """Return parsed ``(artist, title)`` pairs as a JSON list."""
    try:
        songs = json.loads(songs_json) if isinstance(songs_json, str) else songs_json
        if isinstance(songs, list):
            songs = [_normalize_song_line(item) for item in songs]
        parsed = _bridge().parse_songs(songs)
        return _ok(songs=[list(item) for item in parsed])
    except Exception as exc:
        return _error(exc)


def cancel_run() -> str:
    """Ask the running bridge run to stop after the current song."""
    with _cancel_lock:
        event = _cancel_event
    if event is None:
        return _ok(cancelled=False, running=False)
    event.set()
    return _ok(cancelled=True, running=True)


def run_json(config_json: str, songs_json: str, emit) -> str:
    """Run trackfetch and forward JSON events to ``emit``.

    ``emit`` is a Kotlin/Python callable receiving one JSON string per event.
    The blocking call must be made from a background thread. A fresh
    ``threading.Event`` is created for each run so Kotlin can cancel it.
    """
    global _cancel_event

    event = threading.Event()
    with _cancel_lock:
        _cancel_event = event

    _install_subprocess_shim()
    _install_lyrics_fallback()

    try:
        config = json.loads(config_json)
        songs = json.loads(songs_json)
        if isinstance(songs, list):
            songs = [_normalize_song_line(item) for item in songs]

        def forward(payload):
            try:
                text = json.dumps(payload, ensure_ascii=False, default=str)
                accept = getattr(emit, "accept", None)
                if accept is not None:
                    accept(text)
                else:
                    emit(text)
            except Exception:  # pragma: no cover - emit must never break the run
                traceback.print_exc()

        summary = _bridge().run(config, songs, forward, cancel=event)
        return _ok(summary=summary, cancelled=bool(summary.get("cancelled")))
    except BaseException as exc:  # noqa: BLE001 - report instead of crashing the app
        traceback.print_exc()
        return _error(exc)
    finally:
        with _cancel_lock:
            if _cancel_event is event:
                _cancel_event = None


# ---------------------------------------------------------------------------
# In-process yt-dlp
# ---------------------------------------------------------------------------

_YTDLP_BASENAMES = frozenset({"yt-dlp", "yt-dlp.exe"})
_shim_installed = False
_real_popen = subprocess.Popen
_real_run = subprocess.run


def _is_ytdlp_command(args):
    if isinstance(args, (str, bytes)):
        return os.path.basename(str(args)) in _YTDLP_BASENAMES
    try:
        return bool(args) and os.path.basename(str(args[0])) in _YTDLP_BASENAMES
    except Exception:
        return False


@contextlib.contextmanager
def _signals_allowed():
    """Make ``signal.signal`` a no-op off the main thread.

    yt-dlp installs a SIGINT handler. That raises ``ValueError`` inside a worker
    thread, so calls are swallowed for the duration of the in-process run.
    """
    original = signal.signal

    def safe_signal(*args, **kwargs):
        try:
            return original(*args, **kwargs)
        except ValueError:
            return None

    signal.signal = safe_signal
    try:
        yield
    finally:
        signal.signal = original


class _PipeCollector:
    """Background line reader with iterator, ``read`` and ``readline`` support."""

    def __init__(self, stream):
        self._stream = stream
        self._chunks = []
        self._queue = queue.Queue()
        self._thread = threading.Thread(target=self._pump, daemon=True)
        self._thread.start()

    def _pump(self):
        try:
            for line in self._stream:
                self._chunks.append(line)
                self._queue.put(line)
        except Exception:
            pass
        finally:
            self._queue.put(None)

    def __iter__(self):
        while True:
            item = self._queue.get()
            if item is None:
                return
            yield item

    def read(self):
        for _ in self:
            pass
        return "".join(self._chunks)

    def readline(self):
        item = self._queue.get()
        return "" if item is None else item

    def close(self):
        try:
            self._stream.close()
        except Exception:
            pass


class _InProcessPopen:
    """Minimal ``subprocess.Popen`` replacement for ``yt-dlp`` on Android."""

    def __init__(self, args, bufsize=-1, executable=None, stdin=None, stdout=None,
                 stderr=None, preexec_fn=None, close_fds=True, shell=False, cwd=None,
                 env=None, universal_newlines=None, startupinfo=None, creationflags=0,
                 restore_signals=True, start_new_session=False, pass_fds=(),
                 *, text=None, encoding=None, errors=None, user=None, group=None,
                 extra_groups=None, umask=-1, pipesize=-1, process_group=-1):
        if shell:
            raise NotImplementedError("shell=True is not supported for in-process yt-dlp")
        if isinstance(args, (str, bytes)):
            raise ValueError("in-process yt-dlp needs an argument list")

        self.args = args
        self.text_mode = bool(text or universal_newlines)
        self.encoding = encoding or "utf-8"
        self.errors = errors or "replace"
        self.cwd = cwd
        self.pid = -1
        self.returncode = None
        self.stdin = None
        self._killed = False
        self._stdout_collector = None
        self._stderr_collector = None
        self._writers = []

        out_writer = self._make_pipe(stdout, self.encoding, self.errors, "stdout")
        err_writer = self._make_pipe(stderr, self.encoding, self.errors, "stderr")

        self._thread = threading.Thread(
            target=self._run,
            args=(list(args)[1:], out_writer, err_writer),
            daemon=True,
        )
        self._thread.start()

    def _make_pipe(self, target, encoding, errors, name):
        if target != subprocess.PIPE:
            return None
        read_fd, write_fd = os.pipe()
        reader = os.fdopen(read_fd, "r", encoding=encoding, errors=errors, buffering=1)
        writer = os.fdopen(write_fd, "w", encoding=encoding, errors=errors, buffering=1)
        self._writers.append(writer)
        collector = _PipeCollector(reader)
        if name == "stdout":
            self._stdout_collector = collector
        else:
            self._stderr_collector = collector
        return writer

    def _run(self, argv, out_writer, err_writer):
        out = out_writer or sys.stdout
        err = err_writer or sys.stderr
        code = 0
        try:
            with _signals_allowed(), contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                import yt_dlp

                result = yt_dlp.main(argv)
                code = 0 if result is None else int(result)
        except SystemExit as exc:
            value = exc.code
            code = value if isinstance(value, int) else (0 if value is None else 1)
        except BaseException:  # noqa: BLE001
            traceback.print_exc(file=err)
            code = 1
        finally:
            self.returncode = code
            for writer in self._writers:
                try:
                    writer.close()
                except Exception:
                    pass

    @property
    def stdout(self):
        return self._stdout_collector

    @property
    def stderr(self):
        return self._stderr_collector

    def poll(self):
        return self.returncode

    def wait(self, timeout=None):
        self._thread.join(timeout)
        if self._thread.is_alive():
            raise subprocess.TimeoutExpired(self.args, timeout)
        return self.returncode

    def communicate(self, input=None, timeout=None):
        try:
            self._thread.join(timeout)
        except Exception:
            pass
        if self._thread.is_alive():
            self._killed = True
            raise subprocess.TimeoutExpired(self.args, timeout)
        out = self._stdout_collector.read() if self._stdout_collector else None
        err = self._stderr_collector.read() if self._stderr_collector else None
        return out, err

    def kill(self):
        # A Python thread cannot be killed. The bridge only cancels between
        # songs; trackfetch calls kill() solely on its own hard failures.
        self._killed = True

    terminate = kill

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc, tb):
        for collect in (self._stdout_collector, self._stderr_collector):
            if collect is not None:
                collect.close()
        return False


class _ShimPopen(_real_popen):
    """Drop-in ``subprocess.Popen`` replacement that stays a real class.

    Third-party code (notably ``yt_dlp.utils.Popen``) subclasses
    ``subprocess.Popen`` at import time, so it must remain a class. Only
    commands whose executable is ``yt-dlp`` are redirected in-process; every
    other command (ffmpeg, ffprobe, deno) keeps normal subprocess semantics.
    """

    def __new__(cls, args, *pargs, **kwargs):
        command = kwargs.get("args", args)
        if _is_ytdlp_command(command):
            return _InProcessPopen(command, *pargs, **kwargs)
        return super().__new__(cls)

    def __init__(self, args, *pargs, **kwargs):
        # Not reached for in-process yt-dlp: __new__ returned another type.
        super().__init__(args, *pargs, **kwargs)


def _shim_run(*args, **kwargs):
    command = args[0] if args else kwargs.get("args")
    if not _is_ytdlp_command(command):
        return _real_run(*args, **kwargs)

    timeout = kwargs.pop("timeout", None)
    kwargs.pop("input", None)
    capture_output = kwargs.pop("capture_output", False)
    check = kwargs.pop("check", False)
    if capture_output:
        kwargs.setdefault("stdout", subprocess.PIPE)
        kwargs.setdefault("stderr", subprocess.PIPE)

    with _InProcessPopen(*args, **kwargs) as process:
        try:
            stdout, stderr = process.communicate(timeout=timeout)
        except subprocess.TimeoutExpired:
            process.kill()
            raise
    result = subprocess.CompletedProcess(process.args, process.returncode, stdout, stderr)
    if check:
        result.check_returncode()
    return result


def _install_subprocess_shim():
    global _shim_installed
    if _shim_installed:
        return
    subprocess.Popen = _ShimPopen
    subprocess.run = _shim_run
    _shim_installed = True
