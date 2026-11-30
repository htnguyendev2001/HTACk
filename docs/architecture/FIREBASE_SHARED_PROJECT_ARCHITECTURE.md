# HTVA Ck — Shared Firebase Project Architecture

Status: PO-approved shared Firebase design; UID-scoped student data integration in progress.

## Approved topology

```
HTVA Vk (anonymous student session) ─┐
                                    ├── Firebase project nike-fbbd4
HTVA Ck (teacher email/password) ───┘       ├── Firebase Authentication
                                            └── Cloud Firestore / HTVAData
```

There is no separate backend project and no Cloud Functions. Both Android applications use Firebase Android SDK directly. The old Apps Script + Realtime Database integration remains in the repository as a legacy reference but is not used by the new App Ck runtime.

## Authentication

### Student app (HTVA Vk)
- Firebase Anonymous Authentication is enabled silently; there is no visible login form.
- `request.auth.uid` is the student's authorization identity.
- The existing installation `device_id` remains metadata for compatibility only.
- Anonymous UID may change after clearing app data or reinstalling. Legacy records must not be assigned to a new UID using device ID alone.

### Teacher app (HTVA Ck)
- Firebase Authentication Email/Password (`firebase-auth:22.3.1` to retain minSdk 21 compatibility).
- No public teacher registration.
- After sign-in, the app loads `HTVAData/_SYSTEM/TEACHERS/{uid}` and requires `role=TEACHER` and `status=ACTIVE`.
- Password reset uses Firebase Auth email flow.
- A disabled or unregistered user is signed out and cannot open the inbox.
- Firestore disk persistence is disabled in App Ck so teacher submission data is not retained in the local offline cache after access is revoked; the teacher inbox requires network access.

## Firestore data

New student records are stored under the authenticated anonymous UID. Device ID is retained as metadata only. Previously created Device ID-keyed documents remain untouched; records with a trusted matching `owner_uid` remain discoverable by the student's owner-filtered history query, while records without `owner_uid` remain teacher-readable only.

```
HTVAData/
  {anonymousUid}/
    LEARNING_ATTEMPTS/{attemptId}
      owner_uid
      device_id
      status
      ...
      ANSWERS/{questionId}
        owner_uid
        ...
    ESSAY_ATTEMPTS/{attemptId}
    ESSAY_SUBMISSIONS/{attemptId}_{questionId}
      owner_uid
      answer_text
      maximum_score
      awarded_score
      status
      graded_by
      graded_at
      teacher_feedback
      GRADING_HISTORY/{historyId}
  _SYSTEM/
    TEACHERS/{firebaseUid}
```

All new student records carry the authenticated `owner_uid`. Firestore Rules compare it with `request.auth.uid`. Teacher reads are allowed only for an active teacher registry entry. Teacher writes are restricted to grading fields; student answer fields and ownership metadata are immutable to teachers.

## Teacher inbox and grading

App Ck queries submitted `LEARNING_ATTEMPTS` with a collection-group query. The parent document ID is the student UID for new records; the `device_id` field remains available for operational display. For each attempt it reads `ANSWERS` and the matching `ESSAY_SUBMISSIONS`. Essay grading writes:
- `awarded_score`
- `status = GRADED`
- `graded_by` (current Firebase UID)
- `graded_at` (server timestamp)
- `teacher_feedback`
- `updated_at`

The same atomic batch appends an immutable document to `GRADING_HISTORY`. The teacher app never writes `answer_text`, `owner_uid` or `device_id`.

## Teacher provisioning

An authorized administrator:
1. Creates a teacher in Firebase Authentication > Users using Email/Password.
2. Copies the Firebase UID.
3. Creates `HTVAData/_SYSTEM/TEACHERS/{uid}` with `email`, `displayName`, `role = TEACHER`, `status = ACTIVE`, `createdAt` and `updatedAt`.

To revoke access, set registry status to `DISABLED` and disable the Firebase Auth user. Mobile clients cannot edit this registry.

## Security and deployment
- Deploy the reviewed `firestore.rules` from HTAVk only after Firebase Emulator Suite tests pass.
- App Check is a defense-in-depth control, not authentication or role authorization. The current App Ck build does not yet install App Check; this is a follow-up before production enforcement.
- Do not put service-account credentials or Firebase Admin keys in Android.
- Do not deploy new Firestore rules until both app flows have been tested.
- Do not delete or migrate legacy Realtime Database data as part of this change.

## Legacy data

The old Apps Script/Realtime Database records and current Firestore records are separate data stores. No automatic migration is performed. Legacy Firestore documents without `owner_uid` remain unreadable to students but can be reviewed and essay-graded by active teachers. A safe student ownership migration requires independent proof; device ID alone is not sufficient.

## Android build compatibility\n\nFirebase Auth pulls AndroidX Credentials, which requires compileSdk 34. HTVA Ck therefore uses AGP 8.1.4, Gradle 8.0.2 and compileSdk 34. targetSdk remains 32 to avoid unrelated runtime behavior changes.\n\n## Current implementation scope
- HTAVk: Firebase Auth dependency, anonymous UID acquisition for writes, `owner_uid` on new records, and owner/teacher Firestore rules.
- HTACk: Firebase project configuration, Firebase Auth/Firestore dependencies, teacher Email/Password sign-in, Teacher Registry check, submitted-attempt inbox and essay grading.
- Still required: Firebase Emulator rules tests, App Check on HTACk, student cloud history/detail UI, integration test on the shared Firebase project, and production console setup.

## Trust limitations

The question prompt snapshot, question score map and automatic MCQ score originate from the student app's Google Sheets cache and client calculation. They are displayed to help the teacher review a submission, but Firestore cannot prove these values came from an untampered client. Rules protect student-to-student data isolation and teacher-only grading writes; they do not provide anti-cheat guarantees. Do not treat client-calculated MCQ scores as authoritative for high-stakes exams without a trusted grading source.
