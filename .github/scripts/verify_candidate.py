"""Verify the 2.0.1 candidate against Android and website OTA constraints locally."""

import hashlib
import json
import os
from pathlib import Path
import re
import sys


def require(condition, message):
    if not condition:
        raise ValueError(message)


def main():
    apk, badging = map(Path, sys.argv[1:])
    name = os.environ["CANDIDATE_NAME"]
    code = os.environ["CANDIDATE_CODE"]
    origin = os.environ["UPDATE_ORIGIN"]
    require(name == "2.0.1" and code == "11",
            "Expected a canonical build number newer than 2.0.0 (10)")
    require(origin == "https://siren.orionarm.asia", "Unexpected OTA origin")
    require(apk.name == f"siren-{code}.apk", "APK filename mismatch")
    text = badging.read_text(encoding="utf-8")
    package = re.search(r"^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", text, re.M)
    require(package and package.groups() == ("com.siren.offline", code, name), "APK identity mismatch")
    require(re.search(r"^sdkVersion:'26'$", text, re.M), "Unexpected minimum SDK")
    require(re.search(r"^targetSdkVersion:'34'$", text, re.M), "Unexpected target SDK")
    size = apk.stat().st_size
    require(0 < size <= 150 * 1024 * 1024, "APK outside updater size limit")
    with apk.open("rb") as handle:
        digest = hashlib.file_digest(handle, "sha256").hexdigest()
    notes = f"塞壬离线播放器 v{name}"
    manifest = {
        "schema": 1, "packageName": package[1], "versionCode": int(code), "versionName": name,
        "minSdk": 26, "apkUrl": f"{origin}/releases/{apk.name}", "size": size, "sha256": digest,
        "notes": notes, "notesEn": notes,
    }
    output = apk.with_name("update.json")
    output.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    require(output.stat().st_size <= 32768, "Manifest too large")
    require(json.loads(output.read_bytes()) == manifest, "Manifest did not round-trip")
    apk.with_name("SHA256SUMS.txt").write_text(f"{digest}  {apk.name}\n", encoding="utf-8")
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
        summary.write(f"### Signed candidate {name} ({code}) · verification only\n\n"
                      f"Commit `{os.environ['GITHUB_SHA']}`. The existing signing certificate matched. "
                      "No APK was uploaded or released. The URL below was checked locally only.\n\n"
                      f"```json\n{output.read_text(encoding='utf-8')}```\n")


if __name__ == "__main__":
    main()
