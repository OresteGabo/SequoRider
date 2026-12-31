# Rider acceptance builds

The signed MVP covers a testable rider app (13, 105, 121–125) and acceptance delivery (§9). Record packaging, signing, installation, and an authenticated delivery as separate checks.

Normal builds retain `https://api.sequoservice.com`. All clients, including authentication, use one generated target. Account settings display the release ID, environment and API origin in English and French. Any target override requires the three Gradle properties `sequoApiBaseUrl`, `sequoReleaseId` and `sequoEnvironment`. `LOCAL_FIXTURE` permits loopback origins. `STAGING` requires a nonlocal HTTPS origin and rejects the production API host. The server origin accepts a scheme, host and optional port. Credentials, paths, queries and fragments are rejected.

## Local fixtures

Build an isolated Android emulator artifact:

```sh
python3 scripts/build-acceptance.py --platform android --api-base-url http://10.0.2.2:55828 --release-id sequo-mvp-rc-20261108-01 --environment LOCAL_FIXTURE
```

For a physical Android loopback fixture, build the separate debug package with the device's loopback origin. The helper's Android `LOCAL_FIXTURE` command above is specific to the emulator alias.

```sh
./gradlew --offline -PsequoApiBaseUrl=http://127.0.0.1:55828 \
  -PsequoReleaseId=sequo-rider-physical-fixture -PsequoEnvironment=LOCAL_FIXTURE \
  :androidApp:assembleDebug
```

Check that `androidApp/build/outputs/apk/debug/androidApp-debug.apk` declares `dev.orestegabo.sequorider.fixture` and record its SHA-256. With the phone visible in `adb -d get-state` and the isolated API running on the Mac, `adb -d reverse tcp:55828 tcp:55828` makes the fixture origin reachable. Remove that mapping after the run. Use the `.fixture` package to keep the separate normal installation and session intact.

Build an unsigned iOS simulator artifact:

```sh
python3 scripts/build-acceptance.py --platform ios --api-base-url http://127.0.0.1:55828 --release-id sequo-mvp-rc-20261108-01 --environment LOCAL_FIXTURE
```

For an isolated simulator Keychain check, the iOS `LOCAL_FIXTURE` helper accepts `--development-signing-reference` with the approved private reference for an installed Apple Development identity. The build report identifies whether this configuration was used. Record saved-session restoration and sign-out separately from physical iPhone and Google sign-in results.

Android fixtures use the `.fixture` application ID suffix. Cleartext is enabled only in the fixture debug manifest. The iOS helper copies the shipping Info.plist and permits local HTTP in the simulator fixture copy. Use the fixture app IDs for independent installs and sessions.

## Isolated staging and Google sign-in

Use the approved isolated HTTPS API with the `staging` Spring profile and a separate PostgreSQL database. The test rider needs the enrolled `COURIER` identity on that API. Set `GOOGLE_ALLOWED_CLIENT_IDS` to the dedicated staging Web client ID and verify `sequo.auth.google.allowed-client-ids` resolves to that audience. Before registration, set the value explicitly empty to keep Google login unavailable on that server. Keep the approved provider configuration and enrollment references in the restricted staging record. [API release runbook](../sequo-api/docs/TASK28_RELEASE_RUNBOOK.md)

| Input | Staging configuration |
| --- | --- |
| `SEQUO_RIDER_STAGING_GOOGLE_WEB_CLIENT_ID` | Dedicated Web client from the staging Google project. Android uses this as its server audience. iOS uses it as `GIDServerClientID`. The Android helper forwards it to `sequoStagingGoogleWebClientId`. A direct Gradle build can provide `ORG_GRADLE_PROJECT_sequoStagingGoogleWebClientId`. |
| Android OAuth registration | `dev.orestegabo.sequorider.staging` with the certificate fingerprint of the APK actually installed. The APK helper uses the debug key, so register that key if it is the approved physical test artifact. |
| `SEQUO_RIDER_STAGING_GOOGLE_IOS_CLIENT_ID` | Native iOS client for `dev.orestegabo.sequorider.SequoRider.staging`. Supply it with the distinct Web client from the same staging Google project. The helper writes the staging `GIDClientID` and its reversed callback scheme to the acceptance plist. |

An Android staging APK without a staged audience makes Google sign-in unavailable. For iOS inspection builds, supplying neither client removes the normal Google client and callback and makes sign-in unavailable. An incomplete pair, a pair from different projects, or a pair from the normal Google project is rejected. Signed iOS staging archives require the staged pair. The build report records `googleConfiguration` without client IDs. Record actual Google exchange and the scoped Rider session during the device run.

### Android staging APK

With `RIDER_STAGING_ORIGIN` and `RIDER_STAGING_RELEASE` set to the approved origin and release ID, and the staging Web client available in the build environment, run:

```sh
python3 scripts/build-acceptance.py --platform android --environment STAGING \
  --api-base-url "$RIDER_STAGING_ORIGIN" --release-id "$RIDER_STAGING_RELEASE"
```

The helper produces a debug-signed `.staging` APK with HTTPS transport. On the reachable test phone, verify `adb -d get-state`, the APK's staging ID and signing fingerprint, and the matching build report before installation. Verify the displayed origin before Google sign-in. A routable HTTPS staging origin needs no ADB reverse mapping.

### iPhone archive and TestFlight

The Rider staging TestFlight app is `6846104258`, bundle ID `dev.orestegabo.sequorider.SequoRider.staging`. Use this app record for staging uploads and keep the normal Rider bundle `dev.orestegabo.sequorider.SequoRider` on its ordinary release target. [Staging app in App Store Connect](https://appstoreconnect.apple.com/apps/6846104258)

Set `RIDER_STAGING_BUILD_NUMBER` to a new positive build number of up to four digits. For offline iPhoneOS archive inspection, run:

```sh
python3 scripts/build-acceptance.py --platform ios-device --environment STAGING \
  --api-base-url "$RIDER_STAGING_ORIGIN" --release-id "$RIDER_STAGING_RELEASE" \
  --build-number "$RIDER_STAGING_BUILD_NUMBER" --unsigned-archive
```

This compiles the arm64 `iphoneos` Release payload in an unsigned `.xcarchive`. Inspect the bundle ID, build number, API target and report hashes. An unsigned inspection archive cannot be installed or distributed. The helper rejects `--allow-provisioning-updates` with `--unsigned-archive` and rejects duplicate archives at the same release/build path.

For a signed staging archive, provide both staging Google client IDs and the authorized Apple team ID in `SEQUO_RIDER_STAGING_APPLE_TEAM_ID`, choose a fresh release/build path and omit `--unsigned-archive`. Use `--allow-provisioning-updates` when the authorized Xcode account manages the staging signing assets. Open the resulting `.xcarchive` in Xcode Organizer and use App Store Connect distribution to upload it to the staging record. Record the uploaded build and its processing status. External testers can receive the first build after TestFlight App Review. [Apple distribution guide](https://developer.apple.com/documentation/Xcode/distributing-your-app-for-beta-testing-and-releases) · [TestFlight external testing](https://developer.apple.com/help/app-store-connect/test-a-beta-version/invite-external-testers)

The helper writes `build/acceptance/<release>/<platform>/build-target.json` unless given `--output-dir`. It records the target, app ID, source HEAD, signing mode and artifact hashes. The iPhone archive report includes its build number. The helper performs packaging and archive signing as selected. Installation, launch and TestFlight upload are separate operations.

## TestFlight with the live API

For the live API beta, use the normal `PRODUCTION` release target with `https://api.sequoservice.com`, the existing Google configuration, and the normal bundle ID `dev.orestegabo.sequorider.SequoRider`. Verify those values in the Release archive and use Xcode Organizer to distribute it to App Store Connect app `6846122345`. This is a separate upload destination from the staging app. Verify the signed build, Apple processing and export compliance before adding the build to a TestFlight group. Record the approved rider and deployed API revision before a live journey is counted as acceptance. [Rider TestFlight](https://appstoreconnect.apple.com/apps/6846122345/testflight) · [Launch checklist](docs/RIDER_LAUNCH_CHECKLIST.md)

## Verification

```sh
./gradlew --offline -PsequoApiBaseUrl=http://10.0.2.2:55828 -PsequoReleaseId=sequo-mvp-rc-20261108-01 -PsequoEnvironment=LOCAL_FIXTURE :shared:testAndroidHostTest :shared:compileKotlinIosSimulatorArm64 :androidApp:assembleDebug
```

Run the local fixture on the agreed test device or simulator. Confirm the installed app uses the `.fixture` package or bundle identifier and Account shows `LOCAL_FIXTURE` with the expected release and API server. An unavailable local server should show a readable error, and refresh should keep the actual session data separate from preview missions. For signed launch acceptance, check the installed artifact's API target and approved Google registration, then sign in as the enrolled rider on each intended phone. Confirm one paid staging mission reaches proof and appears in history after relaunch. Check wrong proof and safe retry on the same journey, and record the scoped earnings readback. [Launch checklist](docs/RIDER_LAUNCH_CHECKLIST.md)
