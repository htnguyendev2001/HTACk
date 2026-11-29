# AGENTS.md — HTVA Ck

## 1. Project identity and approved architecture

- Product: **HTVA Ck**, Android teacher application for viewing student submissions and grading essay answers.
- Android applicationId: `com.htanh.appck`.
- HTAVk is a separate app (`com.htanh.appvk`); never mix the two repositories or application IDs.
- Updated PO-approved topology (2026-11-29): HTVA Vk and HTVA Ck connect directly to Cloud Firestore in the same Firebase project `nike-fbbd4`.
- HTVA Vk uses Firebase Anonymous Authentication; HTVA Ck uses Firebase Authentication Email/Password for teachers.
- Teacher authorization is enforced by `HTVAData/_SYSTEM/TEACHERS/{firebaseUid}` plus Firestore Security Rules.
- No separate backend project or Cloud Functions are introduced. The previous Apps Script/Realtime Database integration is legacy and must not be used by the new runtime.
- Read README.md and docs/architecture/FIREBASE_SHARED_PROJECT_ARCHITECTURE.md before Firebase or security work.

## 2. Mandatory workflow

1. Inspect branch, repository structure, relevant source, build configuration and tests.
2. Identify behavior that is actually implemented; do not infer from product descriptions.
3. Preserve unrelated work and current Java/XML conventions.
4. For non-trivial changes, state scope, affected files, risks and validation plan before editing.
5. Implement in small, reviewable increments.
6. Run relevant Gradle checks where an execution environment is available. Never claim checks passed unless observed.

## 3. Android engineering baseline

- Native Android Java, XML layouts, Gradle Groovy DSL.
- AGP 8.1.4, Gradle 8.0.2, compileSdk 34, minSdk 21, targetSdk 32. Keep targetSdk unchanged unless separately approved.
- Java 8 compatibility.
- Do not migrate to Kotlin/Compose or upgrade build tooling opportunistically.
- Do not blindly replace `com.example.bmi`; inspect namespace, manifest package, applicationId, Java paths and generated R/BuildConfig references separately.
- Keep applicationId `com.htanh.appck`.

## 4. Security boundaries

- Both apps use Firebase Android SDK directly; never embed Firebase Admin credentials, service-account JSON/private keys, database secrets, OAuth tokens, passwords or signing credentials in Android or source control.
- HTVA Vk anonymous UID is the student authorization identity; its installation `device_id` is metadata only and must never authorize reads.
- HTVA Ck teacher access requires a Firebase Auth session and an active Teacher Registry document. A signed-in account without `role=TEACHER` and `status=ACTIVE` is denied.
- Firestore Security Rules enforce ownership and role checks. Client-side checks are UX only.
- Students can read only documents with `owner_uid == request.auth.uid`; teachers can read submissions and update only grading fields.
- Teacher Registry is provisioned by a trusted administrator in Firebase Console. Mobile clients cannot create or modify roles.
- Do not log passwords, Auth tokens or answer content. Never persist plaintext passwords.

## 5. Product behavior

- HTVA Vk student: no visible sign-in; Firebase Anonymous Auth runs silently, then the student browses learning content, submits, and reads only their own records.
- HTVA Ck teacher: sign in with Firebase Email/Password, pass the Teacher Registry check, view submitted attempts, grade essays and provide feedback.
- Teacher account provisioning is operator-managed through Firebase Authentication and the Firestore Teacher Registry. Do not add public teacher registration.
- Manual grading is the current baseline; do not claim automatic grading.
- Offline durable queue, attachments, account recovery, exam authoring UI, advanced proctoring and production operations are not implemented unless verified in source.

## 6. Firebase data and legacy Apps Script

- New application data is stored in Cloud Firestore below `HTVAData/`.
- Student-owned documents include `owner_uid` from the current Firebase Auth session and retain `device_id` only for compatibility/diagnostics.
- Teacher registry path: `HTVAData/_SYSTEM/TEACHERS/{firebaseUid}` with `role=TEACHER` and `status=ACTIVE`.
- The old `backend/apps-script/` and Realtime Database implementation are retained as legacy reference only; do not route new app traffic through them.
- Do not delete or migrate legacy Realtime Database data without a separately approved migration plan.
- Legacy records without `owner_uid` must never be automatically claimed using a device ID.
## 7. Git discipline

- Work on a dedicated feature branch.
- Do not force-push, merge, delete branches or publish releases without explicit authorization.
- Do not discard unrelated changes or commit generated build output.
- Use focused commits and report changed files, actual validation, known limitations and next steps.

## 8. Visual identity preservation

- Preserve the existing shared HTVA Ck / HTVA Vk visual identity, launcher artwork, adaptive icons and pastel brand palette already on `main`.
- New screens should use the existing `brand_*` colors and app theme.
- Do not replace branded launcher resources with Android template assets.
