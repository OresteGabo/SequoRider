# Sequo Rider MVP status

Reviewed on 11 December 2026 against the Rider journey in Annex A.4 of the signed MVP and the [operating rules for Rider](../README.md).

## Verified on Android

The `androidApp` run configuration built in Android Studio. Gradle also built the debug APK and the unsigned release bundle, ran 40 Android host tests, and compiled the shared code for the iOS simulator. Xcode built the unsigned iOS simulator app. The acceptance helper passed its 10 Python tests.

The Android emulator ran a separate `LOCAL_FIXTURE` app against an isolated Sequo API and PostgreSQL database.

| Rider activity | Local evidence |
| --- | --- |
| Sign in and resume work | Signed in with a scoped rider account and restored the session on relaunch. Host tests exercise session renewal, concurrent reads, account changes and explicit retry of rejected writes. |
| Receive and accept a mission | A newly offered mission appeared while the app was open without tapping Refresh. The rider accepted it and opened its route. |
| Confirm pickup | The app blocked an empty custody note and the server recorded pickup after a note was entered. |
| Deliver to the customer | The server rejected a wrong PIN and kept custody with the rider. The correct PIN completed the delivery, which appeared in history. |
| Deposit at a relay | The rider reported an unavailable recipient. Operations rerouted the test parcel to a relay, where the rider confirmed deposit with the storage-slot code. |
| See recorded pay | The API recorded one credit for the completed independent delivery. Rider displayed server-recorded earnings. The salaried test account showed zero per-delivery pay and explained that salary is handled separately. |

## Field readiness

- Validate normal sign-in and the direct and relay journeys on an authorized staging environment with the actual rider, dispatcher and relay roles. Exercise SEQUO and relay pickup sources with the corresponding operational accounts.
- Sign the Android release with the approved distribution key and verify the installed release on an actual rider device. iOS distribution and physical-device acceptance still require the appropriate Apple signing setup.
- Foreground polling brings new missions into the inbox while the app is open. Background push delivery requires a configured provider, device registration and a phone test. The app’s account view has no server-backed rider availability or capacity controls.
- Relay codes are entered manually. Physical locker operation and relay-operator collection require an on-site test. Recorded rider earnings are available independently of provider transfers.

[Acceptance build and isolated environment instructions](../ACCEPTANCE_BUILD.md)
