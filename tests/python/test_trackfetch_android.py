# SPDX-License-Identifier: GPL-3.0-or-later
"""Host-side tests for app/src/main/python/trackfetch_android.py.

Run from the repository root with the sibling engine checkout on PYTHONPATH:

    PYTHONPATH=../trackfetch/src python3 -m unittest discover -s tests/python
"""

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


if __name__ == "__main__":
    unittest.main()
