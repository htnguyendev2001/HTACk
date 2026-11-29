# HTVA Ck — Firebase Teacher App Setup

## Architecture

HTVA Ck is the teacher-only Android client. It authenticates teachers with Firebase Authentication Email/Password and reads/writes Cloud Firestore directly. It no longer calls the legacy Apps Script API from the teacher UI.

- Firebase project: `nike-fbbd4`
- Android applicationId: `com.htanh.appck`
- Android namespace / Java package: `com.example.bmi`
- Teacher registry: `HTVATeachers/{firebaseAuthUid}`
- Student submissions: collection group `ESSAY_SUBMISSIONS` below `HTVAData/{anonymousStudentUid}`

The old `backend/apps-script/Code.gs` and Realtime Database rules are intentionally retained for the migration period. They are not deleted or modified by this change.

## Firebase setup

1. In Firebase Authentication, enable Email/Password.
2. Register the Android app with package name `com.htanh.appck` in project `nike-fbbd4`.
3. Download the matching `google-services.json` and place it at `HTACk/app/google-services.json`. This file is intentionally not committed in this branch.
4. Create the teacher user in Firebase Authentication (no public sign-up is provided in the app).
5. Copy that user's Firebase UID and create `HTVATeachers/{uid}` in Firestore:

```json
{
  "email": "teacher@example.com",
  "display_name": "Teacher",
  "role": "TEACHER",
  "status": "ACTIVE"
}
```

The email above is illustrative only. Use the actual teacher account email. Registry document ID must exactly match the Firebase Auth UID.

## Teacher workflow

1. Teacher enters email and password.
2. App signs in with Firebase Authentication.
3. App verifies the matching `HTVATeachers/{uid}` document has `role == TEACHER` and `status == ACTIVE`.
4. Teacher inbox loads Firestore collection group `ESSAY_SUBMISSIONS`.
5. Pending submissions show exam/question IDs, attempt ID, answer text, and maximum score.
6. Teacher enters a score within `0..maximum_score` and optional feedback.
7. App updates only `awarded_score`, `status`, `graded_at`, `teacher_feedback`, and `graded_by`.

Firestore Security Rules remain the enforcement boundary. UI checks are not authorization.

## Important migration notes

- Do not deploy the new Firestore Rules until the App Vk UID-scoped client is deployed or both app versions are coordinated.
- Existing Apps Script / Realtime Database records remain untouched.
- App Vk's anonymous UID can be lost if app data is cleared or the app is reinstalled; the current implementation does not provide account recovery.
- Objective-question scores currently originate from the student client and are not tamper-proof. Teacher grading in this app is for essay submissions only.
- Collection-group indexes may be requested by Firestore when additional filters/orderings are added. The current unfiltered collection-group read does not define a composite query.

## Build behavior without local Firebase config

The Google Services Gradle plugin is applied only when `app/google-services.json` exists. This allows source compilation without committing the project config. The app itself displays a setup message when Firebase cannot initialize.
