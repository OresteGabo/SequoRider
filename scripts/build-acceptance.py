#!/usr/bin/env python3
"""Build an explicitly targeted acceptance artifact; never installs or launches it."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import plistlib
import re
import shutil
import subprocess
from urllib.parse import urlsplit
from acceptance_support import (SigningConfigurationError, validate_development_signing, app_payload_metadata,
                                ios_staging_google_configuration)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--platform", choices=("android", "ios", "ios-device"), required=True)
    parser.add_argument("--api-base-url", required=True)
    parser.add_argument("--release-id", required=True)
    parser.add_argument("--environment", choices=("LOCAL_FIXTURE", "STAGING"), required=True)
    parser.add_argument("--output-dir", type=Path)
    parser.add_argument("--development-signing-reference", type=Path,
                        help="Private identity/team reference for an installed Apple Development certificate; iOS LOCAL_FIXTURE only.")
    parser.add_argument("--build-number", help="Positive App Store build number for an iOS device archive.")
    parser.add_argument("--unsigned-archive", action="store_true", help="Build an iOS device archive for offline inspection only.")
    parser.add_argument("--allow-provisioning-updates", action="store_true",
                        help="Allow an authorized Xcode account to manage signing for the staged iOS archive.")
    args = parser.parse_args()
    device_archive = args.platform == "ios-device"
    apple_team = None
    if device_archive:
        if args.environment != "STAGING" or not re.fullmatch(r"[1-9][0-9]{0,3}", args.build_number or ""):
            parser.error("An iOS device archive requires STAGING and a positive build number of up to four digits.")
        if args.unsigned_archive and args.allow_provisioning_updates:
            parser.error("An unsigned archive cannot update provisioning.")
        if not args.unsigned_archive:
            apple_team = os.environ.get("SEQUO_RIDER_STAGING_APPLE_TEAM_ID", "").strip()
            if not re.fullmatch(r"[A-Z0-9]{10}", apple_team):
                parser.error("Set SEQUO_RIDER_STAGING_APPLE_TEAM_ID to the authorized Apple team ID for a signed archive.")
    elif args.build_number or args.unsigned_archive or args.allow_provisioning_updates:
        parser.error("Archive options require --platform ios-device.")
    try:
        development_signing = validate_development_signing(args.development_signing_reference, args.platform, args.environment)
    except SigningConfigurationError as error:
        parser.error(str(error))
    target = urlsplit(args.api_base_url)
    local = target.hostname in ("127.0.0.1", "localhost", "10.0.2.2", "::1")
    if (target.username is not None or target.password is not None or target.query or target.fragment or
            target.path not in ("", "/") or not target.hostname or
            (args.environment == "LOCAL_FIXTURE" and (not local or target.scheme not in ("http", "https"))) or
            (args.environment == "STAGING" and (local or target.scheme != "https"))):
        parser.error("Use a root local origin for LOCAL_FIXTURE or a nonlocal HTTPS origin for STAGING, without credentials.")
    if args.environment == "STAGING" and target.hostname.rstrip(".") == "api.sequoservice.com":
        parser.error("STAGING requires an API origin separate from production.")
    try:
        port = target.port
        if port is not None and not 1 <= port <= 65535:
            raise ValueError()
    except ValueError:
        parser.error("Invalid API port.")
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]{0,79}", args.release_id):
        parser.error("Use a release ID containing letters, digits, dots, underscores or hyphens.")
    root = Path(__file__).resolve().parents[1]
    output = (args.output_dir or root / "build" / "acceptance" / args.release_id / args.platform).resolve()
    output.mkdir(parents=True, exist_ok=True)
    values = {"sequoApiBaseUrl": args.api_base_url.rstrip("/"), "sequoReleaseId": args.release_id,
              "sequoEnvironment": args.environment}
    gradle = [str(root / "gradlew"), "--offline"] + [f"-P{key}={value}" for key, value in values.items()]
    suffix = "fixture" if args.environment == "LOCAL_FIXTURE" else "staging"
    env = os.environ.copy()
    env.update({"ORG_GRADLE_PROJECT_" + key: value for key, value in values.items()})
    google_configuration = "local fixture"
    if args.environment == "STAGING":
        web_client = env.get("SEQUO_RIDER_STAGING_GOOGLE_WEB_CLIENT_ID", "").strip()
        google_configuration = "unavailable"
    if args.platform == "android":
        if args.environment == "LOCAL_FIXTURE" and target.hostname != "10.0.2.2":
            parser.error("Android emulator fixture builds require the host alias 10.0.2.2.")
        if args.environment == "STAGING":
            if web_client:
                env["ORG_GRADLE_PROJECT_sequoStagingGoogleWebClientId"] = web_client
            if env.get("ORG_GRADLE_PROJECT_sequoStagingGoogleWebClientId", "").strip():
                google_configuration = "staging client configured"
        subprocess.run(gradle + [":androidApp:assembleDebug"], cwd=root, env=env, check=True)
        artifact = output / f"SequoRider-{args.release_id}-{args.environment}.apk"
        shutil.copy2(root / "androidApp/build/outputs/apk/debug/androidApp-debug.apk", artifact)
        app_id = "dev.orestegabo.sequorider." + suffix
        app = None
        signing = "debug key"
    else:
        if args.environment == "LOCAL_FIXTURE" and target.hostname not in ("127.0.0.1", "localhost", "::1"):
            parser.error("iOS simulator fixture builds require a loopback API origin.")
        info = plistlib.loads((root / "iosApp/iosApp/Info.plist").read_bytes())
        if args.environment == "LOCAL_FIXTURE":
            info["NSAppTransportSecurity"] = {"NSAllowsArbitraryLoads": True, "NSAllowsLocalNetworking": True}
        else:
            try:
                configured = ios_staging_google_configuration(
                    info, env.get("SEQUO_RIDER_STAGING_GOOGLE_IOS_CLIENT_ID", "").strip(), web_client)
            except ValueError as error:
                parser.error(str(error))
            if configured:
                google_configuration = "staging clients configured"
            if device_archive and not args.unsigned_archive and not configured:
                parser.error("A signed staging archive requires the staging iOS and Web Google client IDs.")
        info["CFBundleDisplayName"] = f"SequoRider [{args.environment}]"
        fixture_info = output / "Acceptance-Info.plist"
        fixture_info.write_bytes(plistlib.dumps(info))
        app_id = "dev.orestegabo.sequorider.SequoRider." + suffix
        xcode = ["xcodebuild", "-project", str(root / "iosApp/iosApp.xcodeproj"), "-scheme", "iosApp",
                 "-derivedDataPath", str(output / "DerivedData"), "-disableAutomaticPackageResolution",
                 "-skipPackageUpdates", "PRODUCT_BUNDLE_IDENTIFIER=" + app_id, "INFOPLIST_FILE=" + str(fixture_info)]
        if device_archive:
            artifact = output / f"SequoRider-{args.release_id}-{args.build_number}.xcarchive"
            if artifact.exists():
                parser.error("An archive already exists for this release and build number.")
            xcode.extend(["-configuration", "Release", "-sdk", "iphoneos", "-destination", "generic/platform=iOS",
                          "-archivePath", str(artifact), "CURRENT_PROJECT_VERSION=" + args.build_number])
            if args.unsigned_archive:
                xcode.append("CODE_SIGNING_ALLOWED=NO")
            else:
                xcode.extend(["DEVELOPMENT_TEAM=" + apple_team, "CODE_SIGNING_REQUIRED=YES"])
            if args.allow_provisioning_updates:
                xcode.append("-allowProvisioningUpdates")
            subprocess.run(gradle + [":shared:linkReleaseFrameworkIosArm64"], cwd=root, env=env, check=True)
            subprocess.run(xcode + ["archive"], cwd=root, env=env, check=True)
            apps = list((artifact / "Products/Applications").glob("*.app"))
            if len(apps) != 1:
                raise RuntimeError("Expected one iPhoneOS app in the archive.")
            app = apps[0]
            if not args.unsigned_archive:
                subprocess.run(["codesign", "--verify", "--strict", str(app)], check=True)
            signing = "unsigned archive inspection" if args.unsigned_archive else "Xcode archive signing"
        else:
            subprocess.run(gradle + [":shared:linkDebugFrameworkIosSimulatorArm64"], cwd=root, env=env, check=True)
            signing_flags = development_signing.xcode_flags() if development_signing else ["CODE_SIGNING_ALLOWED=NO"]
            subprocess.run(xcode + ["-configuration", "Debug", "-sdk", "iphonesimulator", "-destination",
                "generic/platform=iOS Simulator", *signing_flags, "ARCHS=arm64", "ONLY_ACTIVE_ARCH=YES", "build"],
                cwd=root, env=env, check=True)
            apps = list((output / "DerivedData/Build/Products/Debug-iphonesimulator").glob("*.app"))
            if len(apps) != 1:
                raise RuntimeError("Expected one simulator app artifact.")
            artifact = output / f"SequoRider-{args.release_id}-{args.environment}.app"
            if artifact.exists():
                shutil.rmtree(artifact)
            shutil.copytree(apps[0], artifact, symlinks=True)
            app = artifact
            signing = "validated local Apple Development simulator" if development_signing else "unsigned simulator only"
    dirty_paths = subprocess.check_output(["git", "diff", "--name-only", "-z", "HEAD", "--"], cwd=root).decode().split("\0")
    dirty_paths = [path for path in dirty_paths if path]
    metadata = {"app": "SequoRider", "platform": args.platform, "environment": args.environment,
        "releaseId": args.release_id, "apiBaseUrl": values["sequoApiBaseUrl"], "applicationId": app_id,
        "sourceHead": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip(),
        "artifact": str(artifact), "installedOrLaunched": False,
        "trackedDirtyPaths": dirty_paths, "signing": signing, "googleConfiguration": google_configuration}
    if app is None:
        metadata["sha256"] = hashlib.sha256(artifact.read_bytes()).hexdigest()
    else:
        built_info = plistlib.loads((app / "Info.plist").read_bytes())
        if built_info["CFBundleIdentifier"] != app_id:
            raise RuntimeError("Xcode built a different bundle identifier.")
        if device_archive and str(built_info["CFBundleVersion"]) != args.build_number:
            raise RuntimeError("Xcode built a different archive build number.")
        executable = app / built_info["CFBundleExecutable"]
        metadata["executableSha256"] = hashlib.sha256(executable.read_bytes()).hexdigest()
        metadata.update(app_payload_metadata(app))
        if device_archive:
            metadata["buildNumber"] = args.build_number
    (output / "build-target.json").write_text(json.dumps(metadata, indent=2) + "\n")
    print(json.dumps(metadata, indent=2))


if __name__ == "__main__":
    main()
