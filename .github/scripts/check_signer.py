"""Validate the release certificate pin and the output of apksigner verify --print-certs."""

import argparse
import os
import re
import sys

HEX = r"[0-9A-Fa-f]"
DIGEST = re.compile(rf"(?:{HEX}{{64}}|(?:{HEX}{{2}}:){{31}}{HEX}{{2}})")
SIGNER_LINE = re.compile(r"Signer #([0-9]+) certificate SHA-256 digest:[ \t]*(.*)")


def normalize(value, field):
    if not value or DIGEST.fullmatch(value) is None:
        raise ValueError(f"{field} must contain 32 hexadecimal bytes, optionally colon-separated.")
    return value.replace(":", "").lower()


def verify(expected, output):
    signers = []
    for line in output.splitlines():
        match = SIGNER_LINE.fullmatch(line.strip())
        if match:
            signers.append(match.groups())
    if len(signers) != 1 or signers[0][0] != "1":
        raise ValueError("Expected exactly one APK signer certificate SHA-256 digest.")
    actual = normalize(signers[0][1], "APK signer digest")
    if actual != expected:
        raise ValueError("APK signing certificate does not match EXPECTED_SIGNER_SHA256.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--config-only", action="store_true", help="Check the configured pin before signing.")
    args = parser.parse_args()
    try:
        expected = normalize(os.environ.get("EXPECTED_SIGNER_SHA256"), "EXPECTED_SIGNER_SHA256")
        if not args.config_only:
            verify(expected, sys.stdin.read())
    except ValueError as exc:
        print(f"::error::{exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
