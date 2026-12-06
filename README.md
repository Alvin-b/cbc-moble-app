# ElimuTrack Teacher (Android prototype)

This repository contains the Android teacher-facing prototype for ElimuTrack. Schemes of Work can connect to the main ElimuTrack website so authenticated teachers use the website's curriculum designs and saved scheme rows.

## Production-readiness status: not approved for a school pilot or production release

The changes in this branch are safety mitigations, not a production certification. The app remains incomplete as an operational school record system. With an authenticated teacher session and matching service grants, the app loads the website's scoped learner roster and can read/write attendance and marks online using stable server learner IDs. When a valid encrypted teacher session cannot be verified because the network is unavailable, the app may open a bounded offline session using the same cached staff ID, grants, streams and roster, provided the saved token has not expired. Attendance and marks now have an encrypted local outbox with manual retry when connected; a successful API response is not independent reconciliation or proof of an official assessment submission. Other non-Schemes work can be edited and stored encrypted on that device but has no server sync. Shared Scheme of Work retrieval, generation, saving and deletion remain online-only. Debug builds retain local sample fixtures for UI development; never use them as school data.

## Current safety boundary

- Sign-in requires the school's HTTPS website address and teacher credentials, a teacher role, and at least one assigned stream. Website service grants are enforced per workflow; a teacher whose account requires an initial password change must complete it on the website before using the app. The bearer token is stored separately as AES-GCM ciphertext protected by a non-exportable Android Keystore key; passwords are not persisted. On startup, the app validates the restored token with `GET /api/session`. Expired or revoked credentials are cleared; a transient network failure retains the encrypted session for retry. Logout clears local teacher records and the saved session before attempting server revocation; unsynchronized device-only data is deleted on logout or session revocation.
- The local app-state JSON (including legacy records migrated from earlier versions) is now AES-GCM encrypted with a device-bound Android Keystore key before it is written to Preferences DataStore. DataStore and secure-session preferences are excluded from Android cloud and device-transfer backup; auto-backup is disabled. If the device-bound key is unavailable or the encrypted state is corrupt, the app discards that local state rather than reading or restoring it as plaintext.
- Shared Scheme retrieval, generation, saving and deletion use the website API. Authenticated individual Scheme writes are not inserted optimistically into local state; a failed request is reported as not saved. The debug-only local Scheme editor is a test fixture, not a sync queue.
- Roster, attendance and marks use `GET /api/learners`, `GET /api/attendance`, `POST /api/attendance`, `GET /api/marks` and `PUT /api/marks`. Attendance/marks can be edited from a cached, authorized roster while offline. Their outbox is stored inside the encrypted app-state blob; teachers must manually retry when connected. A successful write is marked submitted, then compared with a later server read-back: a match removes the outbox item, while a missing or different value remains visible as retryable. This is application-level read-back only, not proof of KNEC submission or an official result. There is no automatic/background retry, server idempotency or concurrency token, or conflict-resolution workflow. Timetable, observations, evidence, lesson plans, records and report comments are local-only in this build and visibly described as unsynchronized. Logout or session revocation clears them and the outbox. Do not treat device-only or merely submitted records as school-authoritative data.
- Server-side tenant, teacher, stream and object-level authorization must be independently verified against the website/backend; the Android repository cannot establish that. Retention, deletion, export and incident-response behavior also need product/privacy review.

## Release blockers and required evidence

Before a school pilot or production release, complete and review at least the following:

1. Complete and test durable synchronization for teacher record types intended for a pilot. An encrypted outbox with manual retry and application-level server read-back reconciliation exists for attendance and marks, but it still needs server-supported idempotency/concurrency, a conflict-resolution workflow, clear authoritative ownership, and deliberate inclusion or exclusion of other records. Other local modules are not synchronized.
2. Verify server-side authorization and tenant isolation for every API operation, including access to and mutation of Schemes. Client-side role/service checks are not a substitute for server authorization.
3. Approve the permanent Android application ID/store identity, signing-key custody and recovery, release versioning, privacy/retention behavior, and the supported school/device matrix. Do not change the current application ID or invent signing credentials without the release owner's decision. Release signing currently depends on an external upload keystore and `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD`; no production signing material belongs in Git.
4. Enable and validate release shrinking/obfuscation only after reviewing keep rules and testing. Current release minification is disabled.
5. Establish Android SDK-backed CI and produce successful debug/release builds, unit and instrumentation tests, signed-artifact verification, and a real-device smoke-test record for login, expiry/revocation, logout, account switching, backup/restore behavior, offline/error states, and supported Android versions.
6. Complete privacy/security review and define user-visible deletion/export/retention processes. Review API transport, authorization, logging, failure handling and operational monitoring with the backend owner.

## Build and test

Open the project in Android Studio with Android SDK Platform 36 and the configured SDK extension installed, or use:

```sh
./gradlew test
./gradlew assembleDebug
```

An Android SDK installation is required. Provide `ANDROID_HOME` or configure the local SDK path in an untracked `local.properties` file. Release builds additionally require the release owner's upload-keystore configuration and secrets. Keep signing keys and passwords out of Git.
