# ElimuTrack Teacher (Android prototype)

This repository contains the Android teacher-facing prototype for ElimuTrack. Schemes of Work can connect to the main ElimuTrack website so authenticated teachers use the website's curriculum designs and saved scheme rows.

## Current status and safety boundary

- Enter the school's HTTPS website address and the teacher's website credentials to sign in. The app requires a teacher role, the `schemes` and `kicd` services, and at least one assigned stream. After successful validation, the bearer token, normalized website address, username, and server expiry are stored as AES-GCM ciphertext protected by a non-exportable Android Keystore key. Passwords are never persisted. On startup, the app validates the restored token against `GET /api/session`; expired/revoked credentials are cleared and the teacher is returned to sign-in. A transient network failure preserves the encrypted record so it can be retried. Logout clears local storage before attempting server revocation.
- Debug builds retain a clearly labelled local test login when the website address is blank; it is for UI exploration only and is not an authenticated account.
- Shared scheme generation, curriculum retrieval, saved-row loading and deletion use the website API. Scheme edits require a network connection; this screen is not an offline queue.
- The backend client is not a full sync engine. Learner rosters, attendance, marks, observations, evidence, and reports are not synchronized as a complete, conflict-managed workflow. Local records should be treated as prototype/test data, not as the school's authoritative record.
- The local persistence currently uses Preferences DataStore and is not yet an encrypted offline evidence/outbox implementation.

The encrypted session preferences are excluded from both cloud and device-transfer backups because Keystore keys do not migrate with app data. Before a broader teacher pilot, complete Android SDK-backed build and device testing, full school/class-scoped synchronization for the other teacher services, and an append-oriented sync queue with retries and conflict handling. Do not hard-code production API keys or use the development login as identity proof.

## Build and test

Open the project in Android Studio with Android SDK Platform 36 installed, or use:

```sh
./gradlew test
./gradlew assembleDebug
```

The Gradle wrapper can download Gradle, but an Android SDK installation is required for Android tasks. Provide `ANDROID_HOME` or configure the local SDK path in an untracked `local.properties` file. Keep signing keys and passwords out of Git.
