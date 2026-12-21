# SPDX-License-Identifier: GPL-3.0-or-later
"""Host-side tests for app/src/main/python/trackfetch_android.py.

Run from the repository root with the sibling engine checkout on PYTHONPATH:

    PYTHONPATH=../trackfetch/src python3 -m unittest discover -s tests/python
"""

import importlib.util
import json
import os
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "python"))

import trackfetch_android as wrapper  # noqa: E402


class WrapperTests(unittest.TestCase):
    def test_schema_contains_all_groups_and_secrets(self):
        result = json.loads(wrapper.schema_json())
        self.assertTrue(result["ok"])
        keys = result["schema"]["keys"]
        # Every key published by trackfetch.bridge must reach Kotlin.
        from trackfetch import bridge

        self.assertEqual(set(bridge.config_schema()["keys"]), set(keys))
        self.assertTrue(keys["spotify_client_secret"].get("secret"))
        self.assertEqual(keys["format"]["type"], "enum")
        self.assertEqual(keys["provider_opt"]["type"], "string_list")

    def test_validate_config_reports_errors_instead_of_raising(self):
        ok = json.loads(wrapper.validate_config_json(json.dumps({"format": "mp3", "delay": 1.5})))
        self.assertTrue(ok["ok"])
        self.assertEqual(ok["config"]["format"], "mp3")

        bad = json.loads(wrapper.validate_config_json(json.dumps({"delay": -5})))
        self.assertFalse(bad["ok"])
        self.assertIn("delay", bad["error"])

        unknown = json.loads(wrapper.validate_config_json(json.dumps({"nope": 1})))
        self.assertFalse(unknown["ok"])

    def test_parse_songs(self):
        parsed = json.loads(wrapper.parse_songs_json(json.dumps(["Artist - Title", "A - B"])))
        self.assertTrue(parsed["ok"])
        self.assertEqual(parsed["songs"], [["Artist", "Title"], ["A", "B"]])

        cyrillic_lines = [
            "Океан Ельзи - Обійми",
            "Жара - Девушки как звёзды",
            "ЖАРА – Девушки как звезды",
            "Николай Емелин — Русь",
            "Кукрынсы - Жизнь бывает разная",
            "\ufeffНиколай\u00a0Емелин\u00a0-\u00a0Русь",
            "Кино-Группа крови",
        ]
        cyrillic = json.loads(
            wrapper.parse_songs_json(json.dumps(cyrillic_lines, ensure_ascii=False))
        )
        self.assertTrue(cyrillic["ok"])
        self.assertEqual(
            cyrillic["songs"],
            [
                ["Океан Ельзи", "Обійми"],
                ["Жара", "Девушки как звёзды"],
                ["ЖАРА", "Девушки как звезды"],
                ["Николай Емелин", "Русь"],
                ["Кукрынсы", "Жизнь бывает разная"],
                ["Николай Емелин", "Русь"],
                ["Кино", "Группа крови"],
            ],
        )

        bad = json.loads(wrapper.parse_songs_json(json.dumps(["no separator"])))
        self.assertFalse(bad["ok"])

    def test_run_reports_missing_tools_without_crashing(self):
        # On a host without ffmpeg in PATH the bridge returns a clean error.
        events = []

        class Sink:
            def accept(self, raw):
                events.append(json.loads(raw))

        path = os.environ.get("PATH", "")
        os.environ["PATH"] = "/nonexistent"
        try:
            result = json.loads(
                wrapper.run_json(
                    json.dumps({"output": "/tmp/trackfetch-test-out"}),
                    json.dumps(["Artist - Title"]),
                    Sink(),
                )
            )
        finally:
            os.environ["PATH"] = path

        self.assertIn("ok", result)
        if not result["ok"]:
            self.assertIn("error", result)
            self.assertIn("ffmpeg", result["error"])

    def test_cancel_without_run_is_safe(self):
        result = json.loads(wrapper.cancel_run())
        self.assertTrue(result["ok"])
        self.assertFalse(result["cancelled"])

    def test_initialize_creates_directories(self):
        import tempfile

        with tempfile.TemporaryDirectory() as tmp:
            env = {
                "HOME": os.path.join(tmp, "home"),
                "TMPDIR": os.path.join(tmp, "tmp"),
                "DENO_DIR": os.path.join(tmp, "deno"),
                "TRACKFETCH_CACHE_DIR": os.path.join(tmp, "cache"),
            }
            result = json.loads(wrapper.initialize(json.dumps(env)))
            self.assertTrue(result["ok"])
            for path in env.values():
                self.assertTrue(os.path.isdir(path), path)


    @unittest.skipUnless(
        importlib.util.find_spec("mutagen") is not None
        and importlib.util.find_spec("requests") is not None,
        "engine runtime dependencies are not installed",
    )
    def test_lyrics_fallback_accepts_parenthetical_lrclib_titles(self):
        wrapper._install_lyrics_fallback()
        wrapper._install_lyrics_fallback()  # idempotent
        from trackfetch.metadata import lyrics as lyrics_mod

        results = [
            {
                "trackName": "Мёртвый Анархист (Из сериала «Король и Шут»)",
                "artistName": "Король и Шут",
                "duration": 272.0,
                "plainLyrics": "line one\nline two",
                "syncedLyrics": "[00:01.00]line one\n[00:02.00]line two",
            }
        ]
        selected = lyrics_mod.select_lyrics(results, "Король и Шут", "Мёртвый Анархист")
        self.assertIsNotNone(selected)
        self.assertTrue(selected["synced"])
        self.assertEqual(selected["score"], 1.0)

    def test_subprocess_shim_keeps_popen_subclassable_and_redirects_only_ytdlp(self):
        import subprocess
        import types

        wrapper._install_subprocess_shim()

        # yt_dlp.utils subclasses subprocess.Popen at import time; the shim must
        # remain a real class, not a function replacing Popen.
        self.assertIsInstance(subprocess.Popen, type)
        self.assertIs(subprocess.Popen.__mro__[1], wrapper._real_popen)

        class CustomPopen(subprocess.Popen):
            pass

        self.assertTrue(issubclass(CustomPopen, wrapper._real_popen))

        # Ordinary commands still execute as real subprocesses.
        result = subprocess.run(
            [sys.executable, "-c", "print('native-ok')"],
            capture_output=True,
            text=True,
            check=True,
        )
        self.assertEqual(result.stdout.strip(), "native-ok")

        # Only yt-dlp commands are routed through yt_dlp.main in-process.
        fake = types.ModuleType("yt_dlp")
        calls = []

        def fake_main(argv):
            calls.append(list(argv))
            print("fake-ytdlp-output")
            return 0

        fake.main = fake_main  # type: ignore[attr-defined]
        old_modules = {
            name: module
            for name, module in list(sys.modules.items())
            if name == "yt_dlp" or name.startswith("yt_dlp.")
        }
        for name in list(old_modules):
            del sys.modules[name]
        sys.modules["yt_dlp"] = fake
        try:
            redirected = subprocess.run(
                ["yt-dlp", "--version"],
                capture_output=True,
                text=True,
                check=True,
            )
            self.assertEqual(redirected.returncode, 0)
            self.assertEqual(redirected.stdout.strip(), "fake-ytdlp-output")
            self.assertEqual(calls, [["--version"]])
        finally:
            sys.modules.pop("yt_dlp", None)
            sys.modules.update(old_modules)


if __name__ == "__main__":
    unittest.main()
