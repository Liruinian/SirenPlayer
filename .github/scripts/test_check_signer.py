"""Exercise the release check with synthetic apksigner text and a fake certificate pin."""

import os
from pathlib import Path
import subprocess
import sys
import unittest

PIN = "ab01" * 16
COLONS = ":".join(["AB", "01"] * 16)
LINE = f"Signer #1 certificate SHA-256 digest: {PIN}\n"


class CheckSignerTest(unittest.TestCase):
    def check(self, pin, output=LINE, config_only=False, success=False):
        args = [sys.executable, "-B", str(Path(__file__).with_name("check_signer.py"))]
        if config_only:
            args.append("--config-only")
        env = {key: value for key, value in os.environ.items() if key != "EXPECTED_SIGNER_SHA256"}
        if pin is not None:
            env["EXPECTED_SIGNER_SHA256"] = pin
        result = subprocess.run(args, env=env, input=output, capture_output=True, text=True)
        self.assertEqual(result.returncode, 0 if success else 1, result.stderr)
        if not success:
            self.assertIn("::error::", result.stderr)
        self.assertNotIn(PIN, (result.stdout + result.stderr).lower())

    def test_matches_only_the_certificate_digest(self):
        output = "Signer #1 certificate DN: CN=Test\n" + LINE + "Signer #1 public key SHA-256 digest: unrelated\n"
        self.check(PIN, output, success=True)

    def test_accepts_case_and_byte_separators(self):
        self.check(COLONS, success=True)
        self.check(PIN.upper(), LINE.replace(PIN, COLONS), success=True)

    def test_rejects_missing_or_malformed_config(self):
        for pin in (None, "", " ", PIN[:-1], PIN + "0", "z" * 64, ":" + PIN, COLONS.replace(":", "", 1)):
            with self.subTest(pin=pin):
                self.check(pin)

    def test_preflight_rejects_missing_or_malformed_config_without_signing(self):
        self.check(None, "", config_only=True)
        self.check("wrong", "", config_only=True)
        self.check(COLONS, "", config_only=True, success=True)

    def test_rejects_different_signer(self):
        self.check("ff" * 32)

    def test_rejects_missing_malformed_or_ambiguous_output(self):
        for output in ("", LINE.replace("certificate", "public key"), LINE.replace(PIN, "wrong"),
                       LINE + LINE.replace("#1", "#2"), LINE.replace("#1", "#2")):
            with self.subTest(output=output):
                self.check(PIN, output)


if __name__ == "__main__":
    unittest.main()
