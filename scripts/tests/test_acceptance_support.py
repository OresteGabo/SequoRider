import base64
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import tempfile
import types
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("acceptance_support", ROOT / "acceptance_support.py")
support = importlib.util.module_from_spec(spec)
import sys
sys.modules[spec.name] = support
spec.loader.exec_module(support)


class AcceptanceSupportTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.der = b"synthetic certificate metadata fixture only"
        self.identity = hashlib.sha1(self.der).hexdigest().upper()
        self.team = "TESTTEAM01"
        self.reference = self.root / "private.json"
        self.reference.write_text(json.dumps({"identity": self.identity, "team": self.team}))
        self.reference.chmod(0o600)

    def metadata(self, command, **kwargs):
        if command[:2] == ["security", "find-identity"]:
            return types.SimpleNamespace(returncode=0, stdout=f'  1) {self.identity} "Apple Development: Synthetic fixture"\n', stderr="")
        if command[:2] == ["security", "find-certificate"]:
            pem = "-----BEGIN CERTIFICATE-----\n" + base64.b64encode(self.der).decode() + "\n-----END CERTIFICATE-----\n"
            return types.SimpleNamespace(returncode=0, stdout=pem, stderr="")
        return types.SimpleNamespace(returncode=0, stdout=f"subject=CN=Apple Development: Synthetic fixture,OU={self.team},O=Fixture\nCertificate will not expire\n", stderr="")

    def test_unsigned_default_and_nonfixture_signing_make_no_keychain_calls(self):
        with patch.object(support.subprocess, "run") as run:
            self.assertIsNone(support.validate_development_signing(None, "ios", "STAGING"))
            for platform, environment in [("android", "LOCAL_FIXTURE"), ("ios", "STAGING"), ("ios", "PRODUCTION")]:
                with self.assertRaises(support.SigningConfigurationError):
                    support.validate_development_signing(self.reference, platform, environment)
            run.assert_not_called()

    def test_private_installed_development_certificate_and_real_team_are_required(self):
        with patch.object(support.subprocess, "run", side_effect=self.metadata) as run:
            signing = support.validate_development_signing(self.reference, "ios", "LOCAL_FIXTURE")
        self.assertEqual(4, run.call_count)
        flags = signing.xcode_flags()
        self.assertIn("CODE_SIGN_STYLE=Automatic", flags)
        self.assertIn("DEVELOPMENT_TEAM=" + self.team, flags)
        self.assertFalse(any("ENTITLEMENTS" in flag for flag in flags))
        self.assertNotIn(self.identity, repr(signing))

    def test_ad_hoc_malformed_and_public_or_symlink_references_fail_before_metadata(self):
        with patch.object(support.subprocess, "run") as run:
            self.reference.chmod(0o644)
            with self.assertRaises(support.SigningConfigurationError):
                support.validate_development_signing(self.reference, "ios", "LOCAL_FIXTURE")
            self.reference.chmod(0o600)
            self.reference.write_text(json.dumps({"identity": "-", "team": self.team}))
            with self.assertRaises(support.SigningConfigurationError):
                support.validate_development_signing(self.reference, "ios", "LOCAL_FIXTURE")
            link = self.root / "link.json"; link.symlink_to(self.reference)
            with self.assertRaises(support.SigningConfigurationError):
                support.validate_development_signing(link, "ios", "LOCAL_FIXTURE")
            run.assert_not_called()

    def test_distribution_identity_or_other_team_cannot_sign(self):
        original = self.metadata
        def distribution(command, **kwargs):
            result = original(command, **kwargs)
            if command[:2] == ["security", "find-identity"]:
                result.stdout = result.stdout.replace("Apple Development:", "Apple Distribution:")
            return result
        with patch.object(support.subprocess, "run", side_effect=distribution):
            with self.assertRaises(support.SigningConfigurationError):
                support.validate_development_signing(self.reference, "ios", "LOCAL_FIXTURE")
        self.reference.write_text(json.dumps({"identity": self.identity, "team": "OTHERTEAM1"}))
        with patch.object(support.subprocess, "run", side_effect=original):
            with self.assertRaises(support.SigningConfigurationError):
                support.validate_development_signing(self.reference, "ios", "LOCAL_FIXTURE")

    def test_unmatched_or_expired_certificate_fails_closed(self):
        original = self.metadata
        def expired(command, **kwargs):
            result = original(command, **kwargs)
            if command[0] == "openssl": result.returncode = 1
            return result
        with patch.object(support.subprocess, "run", side_effect=expired):
            with self.assertRaises(support.SigningConfigurationError):
                support.validate_development_signing(self.reference, "ios", "LOCAL_FIXTURE")
        def unmatched(command, **kwargs):
            result = original(command, **kwargs)
            if command[:2] == ["security", "find-certificate"]: result.stdout = ""
            return result
        with patch.object(support.subprocess, "run", side_effect=unmatched):
            with self.assertRaises(support.SigningConfigurationError):
                support.validate_development_signing(self.reference, "ios", "LOCAL_FIXTURE")

    def test_payload_changes_when_debug_code_changes_even_with_unchanged_launcher(self):
        app = self.root / "Fixture.app"; app.mkdir()
        (app / "Fixture").write_bytes(b"unchanged Xcode launcher")
        (app / "Fixture.debug.dylib").write_bytes(b"code version one")
        first = support.app_payload_metadata(app)
        (app / "Fixture.debug.dylib").write_bytes(b"code version two")
        second = support.app_payload_metadata(app)
        self.assertNotEqual(first["payloadSha256"], second["payloadSha256"])
        self.assertNotEqual(first["debugDylibSha256"], second["debugDylibSha256"])
        self.assertEqual(2, second["payloadFileCount"])

    def test_payload_does_not_read_external_symlinks(self):
        app = self.root / "Fixture.app"; app.mkdir()
        outside = self.root / "outside"; outside.write_bytes(b"not part of app")
        (app / "external").symlink_to(outside)
        with self.assertRaises(ValueError): support.app_payload_metadata(app)

    def test_staging_uses_only_the_configured_google_clients_and_callback(self):
        info = {
            "GIDClientID": "100-test-normal.apps.googleusercontent.com",
            "GIDServerClientID": "100-test-web.apps.googleusercontent.com",
            "CFBundleURLTypes": [{"CFBundleURLSchemes": ["com.googleusercontent.apps.100-test-normal", "sequo"]}],
        }
        self.assertTrue(support.ios_staging_google_configuration(info,
                        "200-test-ios.apps.googleusercontent.com", "200-test-web.apps.googleusercontent.com"))
        self.assertEqual("200-test-ios.apps.googleusercontent.com", info["GIDClientID"])
        self.assertEqual("200-test-web.apps.googleusercontent.com", info["GIDServerClientID"])
        self.assertEqual([{"CFBundleURLSchemes": ["sequo"]},
                          {"CFBundleURLSchemes": ["com.googleusercontent.apps.200-test-ios"]}], info["CFBundleURLTypes"])

    def test_staging_without_its_own_google_clients_fails_closed(self):
        normal_client = "100-test-normal.apps.googleusercontent.com"
        info = {"GIDClientID": normal_client,
                "CFBundleURLTypes": [{"CFBundleURLSchemes": ["com.googleusercontent.apps.100-test-normal"]}]}
        self.assertFalse(support.ios_staging_google_configuration(info, "", ""))
        self.assertNotIn("GIDClientID", info)
        self.assertEqual([], info["CFBundleURLTypes"])
        for ios_client, web_client in [(normal_client, "100-other.apps.googleusercontent.com"),
                ("200-test-ios.apps.googleusercontent.com", ""),
                ("200-test-ios.apps.googleusercontent.com", "300-test-web.apps.googleusercontent.com")]:
            with self.assertRaises(ValueError):
                support.ios_staging_google_configuration({"GIDClientID": normal_client}, ios_client, web_client)


if __name__ == "__main__":
    unittest.main()
