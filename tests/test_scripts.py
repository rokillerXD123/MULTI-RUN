"""Tests for the build scripts in scripts/, using fake projects, a fake Gradle and a local git repo.

Run with:  python3 -m unittest discover -s tests -v
"""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
SCRIPTS = ROOT / "scripts"
sys.path.insert(0, str(HERE))

from test_patches import write_fixtures  # noqa: E402


def run(cmd, cwd=None, env=None):
    return subprocess.run(cmd, cwd=cwd, env=env, capture_output=True, text=True)


class TempDirCase(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)


class RenameAppTests(TempDirCase):
    def make_app(self, root, gradle_name, gradle_text):
        app = root / "app"
        (app / "src/main/res/values").mkdir(parents=True)
        (app / "src/main/res/values/strings.xml").write_text(
            '<resources>\n    <string name="app_name">BlackBox</string>\n</resources>\n', encoding="utf-8")
        (app / gradle_name).write_text(gradle_text, encoding="utf-8")
        return app

    def test_groovy_build_file(self):
        engine = self.tmp / "engine"
        app = self.make_app(engine, "build.gradle",
                            'defaultConfig {\n    applicationId "top.niunaijun.blackboxa"\n    applicationIdSuffix ".x"\n}\n')
        result = run(["bash", str(SCRIPTS / "rename_app.sh"), str(engine), "com.multirun.test", "Engine Test"])
        self.assertEqual(result.returncode, 0, result.stderr)
        gradle = (app / "build.gradle").read_text(encoding="utf-8")
        self.assertIn('applicationId "com.multirun.test"', gradle)
        self.assertIn('applicationIdSuffix ".x"', gradle)
        self.assertIn(">Engine Test<", (app / "src/main/res/values/strings.xml").read_text(encoding="utf-8"))

    def test_kotlin_build_file_keeps_its_equals_sign(self):
        engine = self.tmp / "engine"
        app = self.make_app(engine, "build.gradle.kts", 'defaultConfig {\n    applicationId = "top.niunaijun.blackboxa"\n}\n')
        result = run(["bash", str(SCRIPTS / "rename_app.sh"), str(engine), "com.multirun.test", "Engine Test"])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn('applicationId = "com.multirun.test"', (app / "build.gradle.kts").read_text(encoding="utf-8"))

    def test_defaults_match_the_original_behaviour(self):
        self.make_app(self.tmp / "BlackBox", "build.gradle", 'defaultConfig {\n    applicationId "top.niunaijun.blackboxa"\n}\n')
        result = run(["bash", str(SCRIPTS / "rename_app.sh")], cwd=self.tmp)
        self.assertEqual(result.returncode, 0, result.stderr)
        app = self.tmp / "BlackBox/app"
        self.assertIn('applicationId "com.multirun.app"', (app / "build.gradle").read_text(encoding="utf-8"))
        self.assertIn(">Multi Run<", (app / "src/main/res/values/strings.xml").read_text(encoding="utf-8"))

    def test_missing_app_module_is_not_an_error(self):
        (self.tmp / "engine").mkdir()
        result = run(["bash", str(SCRIPTS / "rename_app.sh"), str(self.tmp / "engine")])
        self.assertEqual(result.returncode, 0, result.stderr)


class BuildApkTests(TempDirCase):
    def fake_gradle_env(self, script_body):
        bin_dir = self.tmp / "bin"
        bin_dir.mkdir(exist_ok=True)
        gradle = bin_dir / "gradle"
        gradle.write_text("#!/bin/sh\n" + script_body, encoding="utf-8")
        gradle.chmod(0o755)
        return {**os.environ, "PATH": str(bin_dir) + os.pathsep + os.environ["PATH"]}

    def test_failure_prints_the_errors_and_exits_1(self):
        env = self.fake_gradle_env(
            'echo "e: file:///x/Foo.kt:3:5 Unresolved reference: boom"\n'
            'echo "* What went wrong:"\necho "Execution failed for task compile."\nexit 1\n')
        project = self.tmp / "project"
        project.mkdir()
        result = run(["bash", str(SCRIPTS / "build_apk.sh"), str(project)], env=env)
        self.assertEqual(result.returncode, 1)
        self.assertIn("BUILD ERRORS", result.stdout)
        self.assertIn("Unresolved reference: boom", result.stdout)

    def test_success_exits_0(self):
        env = self.fake_gradle_env("exit 0\n")
        project = self.tmp / "project"
        project.mkdir()
        result = run(["bash", str(SCRIPTS / "build_apk.sh"), str(project)], env=env)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("build finished", result.stdout)

    def test_prefers_the_projects_own_gradle_wrapper(self):
        env = self.fake_gradle_env("exit 1\n")  # the installed gradle must NOT be used
        project = self.tmp / "project"
        project.mkdir()
        wrapper = project / "gradlew"
        wrapper.write_text("#!/bin/sh\necho used > wrapper-was-used\nexit 0\n", encoding="utf-8")
        result = run(["bash", str(SCRIPTS / "build_apk.sh"), str(project), "assembleDebug"], env=env)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertTrue((project / "wrapper-was-used").exists())


@unittest.skipUnless(shutil.which("git"), "git is not installed")
class FetchEngineTests(TempDirCase):
    def git(self, *args, cwd):
        env = {**os.environ, "GIT_AUTHOR_NAME": "t", "GIT_AUTHOR_EMAIL": "t@t", "GIT_COMMITTER_NAME": "t", "GIT_COMMITTER_EMAIL": "t@t"}
        return subprocess.run(["git", *args], cwd=cwd, env=env, capture_output=True, text=True, check=True).stdout.strip()

    def make_repo(self):
        repo = self.tmp / "origin"
        repo.mkdir()
        self.git("init", "-q", cwd=repo)
        (repo / "a.txt").write_text("one", encoding="utf-8")
        self.git("add", ".", cwd=repo)
        self.git("commit", "-q", "-m", "first", cwd=repo)
        first = self.git("rev-parse", "HEAD", cwd=repo)
        (repo / "a.txt").write_text("two", encoding="utf-8")
        self.git("commit", "-q", "-am", "second", cwd=repo)
        second = self.git("rev-parse", "HEAD", cwd=repo)
        return repo, first, second

    def test_without_a_ref_it_takes_the_latest_commit(self):
        repo, _first, second = self.make_repo()
        dest = self.tmp / "dest"
        result = run(["bash", str(SCRIPTS / "fetch_engine.sh"), "file://" + str(repo), str(dest)])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("BlackBox commit: " + second, result.stdout)

    def test_with_a_ref_it_checks_out_that_exact_commit(self):
        repo, first, _second = self.make_repo()
        dest = self.tmp / "dest"
        result = run(["bash", str(SCRIPTS / "fetch_engine.sh"), "file://" + str(repo), str(dest), first])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("BlackBox commit: " + first, result.stdout)
        self.assertEqual((dest / "a.txt").read_text(encoding="utf-8"), "one")


class SkipPatchesTests(TempDirCase):
    def test_skipped_patches_are_left_out_and_reported(self):
        root = write_fixtures(self.tmp)
        env = {**os.environ, "BLACKBOX_DIR": str(root), "SKIP_PATCHES": "05, 6"}
        result = run([sys.executable, str(SCRIPTS / "apply_patches.py")], env=env)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("4 ok, 2 skipped, 0 failed", result.stdout)
        self.assertIn("skipped on request", result.stdout)
        slots = (root / "Bcore/src/main/java/top/niunaijun/blackbox/core/system/BProcessManagerService.java").read_text(encoding="utf-8")
        self.assertNotIn("mrBusySlots", slots)

    def test_skipping_a_required_patch_is_allowed_but_warned(self):
        root = write_fixtures(self.tmp)
        env = {**os.environ, "BLACKBOX_DIR": str(root), "SKIP_PATCHES": "02"}
        result = run([sys.executable, str(SCRIPTS / "apply_patches.py")], env=env)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("is REQUIRED", result.stdout)


if __name__ == "__main__":
    unittest.main()
