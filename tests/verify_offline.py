"""Verify the offline directory and artwork policy in the distributed APK."""
import argparse
from collections import Counter
import hashlib
import csv
import io
import os
from pathlib import Path
import re
import subprocess
import zipfile
import xml.etree.ElementTree as ET


PROJECT = Path(__file__).resolve().parents[1]


def verify_translations():
    res = PROJECT / "src/main/res"
    language_attribute = "{http://schemas.android.com/apk/res/android}name"
    locales = {tag.attrib[language_attribute] for tag in ET.parse(res / "xml/locales_config.xml").getroot()}
    formats = re.compile(r"%(?:[0-9]+\$)?[dfs]")
    def schema(directory):
        result = {}
        for file in ("strings.xml", "settings_strings.xml", "directory_strings.xml"):
            for node in ET.parse(directory / file).getroot():
                values = list(node) if len(node) else [node]
                result[node.tag, node.attrib["name"]] = [
                    (item.get("quantity"), sorted(formats.findall("".join(item.itertext())))) for item in values
                ]
        return result
    default = schema(res / "values")
    if not {"en", "es", "fr", "de", "it", "pt"}.issubset(locales):
        raise ValueError("Expected supported DialLane languages")
    for locale in locales - {"en"}:
        if schema(res / ("values-" + locale)) != default:
            raise ValueError(f"Missing or incompatible translated resource: {locale}")
    return locales


def verify(apk, sdk):
    locales = verify_translations()
    aapt = sdk / "build-tools" / "35.0.1" / "aapt2"
    manifest = subprocess.check_output([aapt, "dump", "permissions", apk], text=True)
    if "android.permission.INTERNET" in manifest:
        raise ValueError("The APK requests internet access")

    with zipfile.ZipFile(apk) as archive:
        files = archive.namelist()
        def table(name):
            text = archive.read("assets/" + name).decode("utf-8")
            return [row.split("\t") for row in text.splitlines()]

        credits = {}
        for art, title, author, license_name, license_url, source, digest, entities in table("artwork.tsv"):
            if not re.fullmatch(r"[0-9a-f]{20}", art) or art in credits or not title or not author:
                raise ValueError(f"Invalid image credit: {art}")
            if not license_url.startswith(("https://", "http://")) or not source.startswith("https://commons.wikimedia.org/wiki/File:"):
                raise ValueError(f"Missing image provenance: {art}")
            if not entities or not license_name:
                raise ValueError(f"Missing license or station identity: {art}")
            picture = archive.read("assets/logos/" + art + ".webp")
            if picture[:4] != b"RIFF" or picture[8:12] != b"WEBP" or hashlib.sha256(picture).hexdigest() != digest:
                raise ValueError(f"Invalid station image: {art}")
            credits[art] = digest
        expected_paths = {"assets/logos/" + art + ".webp" for art in credits}
        logo_paths = [path for path in files if path.startswith("assets/logos/")]
        if expected_paths != set(logo_paths) or len(logo_paths) != len(expected_paths):
            raise ValueError("The shipped images and their credits differ")
        if len(set(credits.values())) != len(credits):
            raise ValueError("Multiple artwork IDs contain the same WebP")
        overlays = {(art, name, region): logo for art, name, region, logo in table("espana-art.tsv")}
        international = table("international.tsv")
        rbds = table("rbds.tsv")
        uk_signals = table("rds-gb.tsv")
        catalog = archive.read("assets/espana.tsv")
        for name in ("avisos.txt", "licencia_apache.txt", "espana.tsv", "espana-art.tsv", "international.tsv", "artwork.tsv", "rbds.tsv", "rds-gb.tsv"):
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

    referenced = set(overlays.values())
    spanish_keys = {(r[2], r[0], r[1]) for r in rows}
    if set(overlays) - spanish_keys:
        raise ValueError("Spanish logo has no station")
    covered = Counter(ES=len(overlays))
    totals = Counter(ES=len(rows))
    identities = set()
    with_logo = set()
    for country, qid, name, aliases, art in international:
        if not re.fullmatch(r"[A-Z]{2}", country) or not re.fullmatch(r"Q[1-9][0-9]*", qid):
            raise ValueError(f"Invalid directory identity: {country}/{qid}")
        if (country, qid) in identities or not name or "://" in name + aliases:
            raise ValueError(f"Invalid station: {qid}")
        identities.add((country, qid))
        totals[country] += 1
        if art:
            with_logo.add((country, qid))
            referenced.add(art)
            covered[country] += 1
    if not {("GB", "Q795585"), ("US", "Q761627")}.issubset(with_logo):
        raise ValueError("Expected the bundled BBC Radio 1 and KEXP logos")
    knews = {qid: art for country, qid, name, aliases, art in international
             if country == "US" and qid in {"Q67188816", "Q14682666"}}
    if len(knews) != 2 or len(set(knews.values())) != 1 or not all(knews.values()):
        raise ValueError("KNWQ and KNWZ must share the same K-NEWS logo")
    assignments = {}
    for country, code, qid in rbds:
        if country != "US" or (country, qid) not in identities or not re.fullmatch(r"[A-F0-9]{4}", code) or code in assignments:
            raise ValueError(f"Ambiguous or missing RBDS station: {country}/{code}/{qid}")
        assignments[code] = qid
    if assignments.get("1CF5") != "Q761627" or len(set(assignments.values())) != len(assignments):
        raise ValueError("RBDS fixture or unique station IDs differ")
    uk = {}
    for country, code, qid, ps in uk_signals:
        if country != "GB" or (country, qid) not in identities or not re.fullmatch(r"[A-F0-9]{4}", code) or code in uk or not ps:
            raise ValueError(f"Invalid UK signal: {qid}/{code}")
        uk[code] = qid
    if uk.get("C201") != "Q795585":
        raise ValueError("Expected BBC Radio 1 at UK PI C201")
    if referenced != set(credits):
        raise ValueError("Image credits and directory references differ")
    with (PROJECT / "catalogo/coverage.tsv").open(encoding="utf-8") as counts:
        published = {r[0]: (int(r[1]), int(r[2])) for r in list(csv.reader(counts, delimiter="\t"))[1:]}
    if published != {c: (totals[c], covered[c]) for c in totals}:
        raise ValueError("Coverage counts differ from the APK")
    if not all(covered[c] for c in ("GB", "ES", "US")):
        raise ValueError("Expected offline images in all three regions")
    print(f"Offline APK: {sum(totals.values())} entries, {len(credits)} distinct logo images, "
          f"{sum(covered.values())} entries with logos, {len(locales)} languages. "
          f"PI mappings: ES {len(pi_stations)}, GB {len(uk)}, US {len(assignments)}.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    verify(parser.parse_args().apk, Path(os.environ["ANDROID_SDK_ROOT"]))
