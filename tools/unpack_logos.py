"""Prepare build assets, validating names and contents against the artwork credits."""
import csv
import hashlib
import sys
import zipfile
from pathlib import Path


def unpack(packs, destination):
    with (destination / "artwork.tsv").open(encoding="utf-8", newline="") as f:
        expected = {row[0] + ".webp": row[6] for row in csv.reader(f, delimiter="\t")}
    if len(expected) != len(set(expected.values())):
        raise ValueError("Identical WebP files must share one credited artwork ID")
    output = destination / "logos"
    output.mkdir()
    for pack in sorted(packs.glob("*.zip")):
        with zipfile.ZipFile(pack) as images:
            for filename in images.namelist():
                if filename not in expected or Path(filename).name != filename:
                    raise ValueError(f"Unexpected image in {pack.name}: {filename}")
                data = images.read(filename)
                if hashlib.sha256(data).hexdigest() != expected.pop(filename):
                    raise ValueError(f"Image differs from credits: {filename}")
                (output / filename).write_bytes(data)
    if expected:
        raise ValueError(f"Missing images: {len(expected)}")


if __name__ == "__main__":
    unpack(Path(sys.argv[1]), Path(sys.argv[2]))
