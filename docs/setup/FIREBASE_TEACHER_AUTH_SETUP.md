# Firebase setup — HTVA Ck

Project: `nike-fbbd4`
Android applicationId: `com.htanh.appck`
Firebase Android App ID: `1:423905578853:android:115a3cd724eb223abf1b8c`

## One-time console setup
1. Open Firebase Console for project `nike-fbbd4`.
2. In Authentication > Sign-in method, enable Email/Password.
3. Create each teacher account in Authentication > Users. Do not enable public in-app registration.
4. Require the teacher to verify their email. The app sends a verification email after a successful sign-in if the address is not yet verified, then signs out.
5. Copy the teacher's Firebase UID and create `HTVAData/_SYSTEM/TEACHERS/{uid}` in Cloud Firestore.
6. Set `role` to `TEACHER`, `status` to `ACTIVE`, and include `email`, `displayName`, `createdAt` and `updatedAt`.
7. To revoke access, set `status` to `DISABLED` and disable the Authentication account.

## App Check
- Register the App Ck Android app in App Check for project `nike-fbbd4`.
- Configure Play Integrity and add the SHA-256 signing certificate fingerprints for the build variants used in distribution.
- Debug builds use the Firebase App Check debug provider. Register each generated debug token in Firebase Console > App Check > Apps > Manage debug tokens. Never commit debug tokens.
- Release builds use Play Integrity. Verify valid requests in App Check metrics before enabling enforcement.
- App Check does not replace Firebase Authentication or Firestore Security Rules.

## Firestore
- App Ck reads and writes Cloud Firestore directly.
- Deploy the reviewed rules from the HTAVk repository only after Emulator Suite security tests pass.
- App Ck expects teacher records at `HTVAData/_SYSTEM/TEACHERS/{uid}`.
- The teacher inbox queries collection group `LEARNING_ATTEMPTS` with `status=SUBMITTED`, then reads the associated `ANSWERS` and `ESSAY_SUBMISSIONS`.
- Grading updates only `awarded_score`, `status`, `graded_by`, `graded_at`, `teacher_feedback` and `updated_at`, and appends `GRADING_HISTORY` in the same batch.

## Legacy integration
The Apps Script URL and Realtime Database service-account configuration are not used by the new App Ck runtime. Keep the legacy Apps Script deployment and Realtime Database data intact until a separately approved migration plan is complete. Never place service-account credentials in this Android repository.

## Validation checklist
- Email/password login succeeds only for verified users.
- A signed-in account without an active Teacher Registry record is signed out.
- Active teacher can view submitted attempts and answers.
- Teacher can grade an essay only within `0..maximum_score`.
- Grading creates an immutable history record.
- Teacher cannot modify answer text or student ownership fields.
- App Check debug token is registered for local debug testing.
- Release Play Integrity is verified before enforcement.
