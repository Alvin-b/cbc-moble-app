# ElimuTrack Teacher Android — Production-Readiness Status

**Decision: Not ready for an operational school pilot or production release.** The changes below reduce immediate privacy and record-integrity risks; they do not complete the Android product or certify its backend.

## Mitigations applied in this work

- Preferences DataStore app state is serialized and AES-GCM encrypted using a non-exportable Android Keystore key before persistence. Existing plaintext state is migrated on read; if migration, decryption or key access fails, the unsafe/unreadable state is discarded rather than retained in cleartext. The old duplicate `backendToken` field was removed from this state store; the session token remains in the separate encrypted session store.
- DataStore files and secure-session preferences are excluded from legacy and Android 12+ backup/transfer rules; platform auto-backup is disabled.
- Logout, session expiry and successful account installation clear account-scoped learner/teacher records, preventing one account's local state from carrying into another.
- Sample learner rosters are exposed to app screens only in debug builds. Release defaults no longer seed attendance, marks, Schemes or timetable examples.
- Non-Schemes workflows are usable offline for a valid cached teacher account and are persisted in encrypted device-bound app state. Attendance and marks use the cached authorized roster/grants; a failed online write remains cached and is explicitly reported as device-only. Timetable, observations, evidence, plans, records and report comments remain local-only. No server synchronization is implied.
- Authenticated individual Scheme writes no longer insert an optimistic local row. Failure now reports that the write was not saved. Bulk and delete local fallbacks remain debug-only; online shared Scheme operations stay connected to the website API.
- The login disclosure now matches encrypted session restoration, online session verification, expiry/revocation and sign-out behavior.
- Teacher sign-in now validates the teacher role and assigned streams, enforces the website's `mustChangeLogin` flag by requiring credential change on the website, and records per-service grants rather than requiring every teacher to hold the Schemes/KICD grants.
- Where the website API supports it, the app loads its scoped learner roster from `GET /api/learners` and uses server learner IDs for roster-dependent Android state. Attendance and marks load from the website and save online through the existing upsert APIs (`POST /api/attendance`, `PUT /api/marks`). Failed writes are retained in encrypted local state and are not described as server saves. Cached local entries are preserved across refresh to avoid silent loss; however there is no outbox, automatic retry or conflict resolution.
- Attendance/marks screens use the teacher's server roster; debug-only local fixtures remain available when no server session is active. Subject and score validation follows the server contract, and records returned outside the assigned streams are ignored client-side in addition to server-side scope enforcement.

## Remaining release blockers

1. **Synchronization is still incomplete.** Offline local editing is now available for non-Schemes workflows, but there is no offline outbox, durable retry state, conflict resolution or complete operational reconciliation. Attendance/marks drafts may conflict with server changes. Timetable, observations, evidence, lesson plans, records of work and report comments remain device-only, are not sent to the website and are deleted on logout/revocation. The observations endpoint is insert-only and has no idempotency key; mobile submission is not enabled.
2. **Backend authorization not verified.** Confirm tenant isolation, teacher/stream/object-level read/write checks server-side for every API endpoint, including Scheme access and deletion. Client-side service/role checks are not sufficient.
3. **Privacy operations incomplete.** Define retention, deletion, export, access review and incident-response processes, including the impact of logout and local state clearing. Obtain privacy/security review for student data.
4. **Release identity and signing require owner decisions.** Current Gradle values are application ID `com.aistudio.elimutrack.kmpzq`, version code `1`, version name `1.0`, min SDK `24`, target SDK `36`. Confirm the permanent Play/store identity and version plan before release. Release signing depends on an external upload keystore and `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD`; no keystore is present in this checkout. Do not replace the signing key or application ID casually.
5. **Release hardening remains incomplete.** R8/minification is disabled. Review keep rules and test a minified artifact before enabling it. Establish Android CI with the exact Android SDK Platform 36 extension required by this project.
6. **No successful Android verification evidence.** A successful SDK-backed build, unit/instrumentation suite, signed artifact check and real-device smoke test are still required for session restore/expiry/revocation, logout/account switching, backup behavior, offline/error handling and the supported Android matrix. Recent offline changes are uncompiled and untested because this environment has no Android SDK configured.

## Validation performed in this environment

- `git diff --check`: passed.
- Android manifest, legacy backup rules and data-extraction XML: parsed successfully.
- `./gradlew test assembleDebug --stacktrace`: **could not run**. Gradle stopped during project configuration because no Android SDK location is available (`ANDROID_HOME` and `ANDROID_SDK_ROOT` are unset, and there is no `local.properties`). This is not a passing test or build. The new API parsing and view-model paths remain uncompiled and need SDK-backed tests.
- Release build/signing: **not verified**; no upload keystore or signing secrets are present.

Until the blockers above are closed and evidence is reviewed, keep this repository labeled and distributed as a prototype. Do not use it to collect or maintain authoritative school learner records.
