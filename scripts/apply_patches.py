#!/usr/bin/env python3
"""Apply every patch in patches/ to the cloned BlackBox source, in numeric order.

Run from the repository root:  python3 scripts/apply_patches.py
Prints a one-line result per patch and exits with 1 if a REQUIRED patch failed.
"""
import importlib
import pkgutil
import sys
import traceback
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))

import patches  # noqa: E402
from patches.common import PatchError, PatchSkipped  # noqa: E402


def discover():
    """Patch modules are named pNN_something.py; NN decides the order."""
    names = sorted(
        m.name for m in pkgutil.iter_modules(patches.__path__)
        if len(m.name) > 3 and m.name[0] == "p" and m.name[1:3].isdigit()
    )
    return [importlib.import_module("patches." + n) for n in names]


def main() -> int:
    results = []
    for mod in discover():
        number = mod.__name__.split(".")[-1][1:3]
        try:
            status, message = "OK", mod.apply()
        except PatchSkipped as e:
            status, message = "SKIP", str(e)
        except PatchError as e:
            status, message = "FAIL", str(e)
        except Exception:
            status, message = "FAIL", traceback.format_exc()
        if status == "SKIP" and mod.REQUIRED:
            status = "FAIL"
        results.append((status, number, mod.NAME, message))

    print("BlackBox patch summary")
    for status, number, name, message in results:
        print("  [%-4s] %s %-22s %s" % (status, number, name, message))

    failed = [r for r in results if r[0] == "FAIL"]
    skipped = [r for r in results if r[0] == "SKIP"]
    print("%d ok, %d skipped, %d failed" % (len(results) - len(failed) - len(skipped), len(skipped), len(failed)))
    if failed:
        print("PATCH FAILED: a required patch did not apply, so the engine source looks different from what was expected.")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
