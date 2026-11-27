"""Verify the offline directory and artwork policy in the distributed APK."""
import argparse
import csv
import io
import os
from pathlib import Path
import re
import subprocess
import zipfile


PROJECT = Path(__file__).resolve().parents[1]


def verify(apk, sdk):
    aapt = sdk / "build-tools" / "35.0.1" / "aapt2"
    manifest = subprocess.check_output([aapt, "dump", "permissions", apk], text=True)
    if "android.permission.INTERNET" in manifest:
        raise ValueError("The APK requests internet access")

    with zipfile.ZipFile(apk) as archive:
        files = archive.namelist()
        for path in files:
            if path.startswith(("assets/logos/", "assets/station-logos/")):
                raise ValueError(f"Unexpected bundled station artwork: {path}")
        catalog = archive.read("assets/espana.tsv")
        for name in ("avisos.txt", "licencia_apache.txt", "espana.tsv"):
            if archive.read("assets/" + name) != (PROJECT / "src/main/assets" / name).read_bytes():
                raise ValueError(f"The APK differs from the source distribution: {name}")

    text = catalog.decode("utf-8")
    rows = list(csv.reader(io.StringIO(text), delimiter="\t"))
    if len(rows) < 923 or "://" in text:
        raise ValueError("Expected the offline Spanish directory without streaming URLs")

    artwork_ids = set()
    pi_stations = {}
    for row in rows:
        if len(row) != 5 or not row[0] or not row[1] or not re.fullmatch(r"[0-9a-f]{20}", row[2]):
            raise ValueError(f"Invalid station entry: {row}")
        artwork_ids.add(row[2])
        for code in filter(None, row[4].split("|")):
            if not re.fullmatch(r"[0-9A-F]{4}", code) or code in pi_stations:
                raise ValueError(f"Invalid or ambiguous PI: {code}")
            pi_stations[code] = row[0]

    with (PROJECT / "catalogo/rds-pi.tsv").open(encoding="utf-8", newline="") as source:
        records = list(csv.DictReader(source, delimiter="\t"))
    if not records or any(not row["Source"].startswith("https://") for row in records):
        raise ValueError("Missing documentation for a PI assignment")
    if len(records) != len(pi_stations) or {row["PI"]: row["Station"] for row in records} != pi_stations:
        raise ValueError("The APK and the documented station assignments differ")

    print(f"Offline APK: {len(rows)} stations, {len(artwork_ids)} local artwork IDs, "
          f"{len(pi_stations)} verified PI codes, no packaged station logos.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    verify(parser.parse_args().apk, Path(os.environ["ANDROID_SDK_ROOT"]))
