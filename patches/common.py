"""Small helpers shared by all patches."""
import os
from pathlib import Path


class PatchError(Exception):
    """A REQUIRED patch could not be applied. The build must stop."""


class PatchSkipped(Exception):
    """An OPTIONAL patch does not fit this BlackBox version. The build continues."""


def blackbox_dir() -> Path:
    """Where the engine was cloned. Override with the BLACKBOX_DIR environment variable."""
    return Path(os.environ.get("BLACKBOX_DIR", "BlackBox"))


def core_file(relative: str) -> Path:
    """A file inside the engine sources, e.g. core_file('app/BActivityThread.java')."""
    return blackbox_dir() / "Bcore/src/main/java/top/niunaijun/blackbox" / relative


def app_manifest() -> Path:
    """The manifest of BlackBox's own app module (our host app)."""
    return blackbox_dir() / "app/src/main/AndroidManifest.xml"


def read(path: Path) -> str:
    try:
        return path.read_text(encoding="utf-8")
    except FileNotFoundError:
        raise PatchError("file not found: " + str(path))


def write(path: Path, text: str) -> None:
    path.write_text(text, encoding="utf-8")


def replace_once(text: str, old: str, new: str, what: str) -> str:
    """Replace the first occurrence of `old`; raise PatchError if it is missing."""
    if old not in text:
        raise PatchError(what + " not found")
    return text.replace(old, new, 1)


def append_to_class(source: str, member: str) -> str:
    """Insert `member` just before the final closing brace of a Java file."""
    last = source.rstrip().rfind("}")
    if last < 0:
        raise PatchError("no closing brace found")
    return source[:last] + member + "}\n"
