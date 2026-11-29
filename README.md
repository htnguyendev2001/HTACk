# HTVA Ck

HTVA Ck là ứng dụng Android dành riêng cho giáo viên để xem bài nộp của học sinh và chấm câu hỏi tự luận. HTVA Vk là ứng dụng riêng dành cho học sinh.

- **Android application ID:** `com.htanh.appck`
- **Nền tảng:** Native Android Java + XML
- **Firebase project dùng chung:** `nike-fbbd4`
- **Authentication:** Firebase Email/Password dành cho giáo viên
- **Database:** Cloud Firestore
- **Authorization:** Teacher Registry + Firestore Security Rules

## Kiến trúc hiện hành

```
HTVA Vk (Anonymous Auth) ─┐
                         ├── Firebase project nike-fbbd4
HTVA Ck (Teacher Auth) ──┘       ├── Firebase Authentication
                                 └── Cloud Firestore / HTVAData
```

App Ck kết nối trực tiếp Firebase SDK. Không có Backend project riêng và không dùng Cloud Functions. Mã Apps Script + Realtime Database cũ được giữ lại làm tài liệu/tham chiếu legacy; không được dùng cho luồng runtime mới.

## Đăng nhập và phân quyền giáo viên

- Giáo viên đăng nhập bằng Email/Password.
- Không có đăng ký giáo viên tự do trong ứng dụng.
- Email phải được xác minh.
- Sau đăng nhập, app kiểm tra `HTVAData/_SYSTEM/TEACHERS/{firebaseUid}`.
- Chỉ tài khoản có `role = TEACHER` và `status = ACTIVE` mới được mở danh sách bài nộp.
- Quản trị viên tạo tài khoản trong Firebase Authentication và tạo Teacher Registry document bằng Firebase Console.

Xem hướng dẫn [Firebase Teacher Auth Setup](docs/setup/FIREBASE_TEACHER_AUTH_SETUP.md).

## Chức năng hiện tại trên feature branch

- Đăng nhập/đăng xuất giáo viên.
- Gửi email đặt lại mật khẩu và xác minh email.
- Tải các lượt làm bài có `status = SUBMITTED` bằng collection-group query.
- Xem metadata lượt làm bài và câu trả lời.
- Xem bài tự luận chờ chấm.
- Ghi điểm trong khoảng `0..maximum_score`, nhận xét, UID giáo viên và server timestamp.
- Ghi lịch sử chấm bất biến dưới `GRADING_HISTORY`.

## Firestore data

Dữ liệu mới nằm dưới `HTVAData/`. Student documents được HTVA Vk tạo với `owner_uid` là Firebase Anonymous UID và `device_id` chỉ là metadata. App Ck đọc dữ liệu giáo viên theo Security Rules; không được chỉnh sửa câu trả lời hoặc owner UID.

Kiến trúc chi tiết: [Shared Firebase Project Architecture](docs/architecture/FIREBASE_SHARED_PROJECT_ARCHITECTURE.md).

## Build

```bash
./gradlew :app:assembleDebug
./gradlew :app:test
```

Gradle wrapper hiện dùng 8.0.2, AGP 8.1.4, JDK 17, compileSdk 34, minSdk 21 và targetSdk 32. `targetSdk` được giữ ở 32 để không thay đổi runtime behavior ngoài phạm vi Firebase Auth. Giữ applicationId `com.htanh.appck`; namespace/source package hiện là `com.example.bmi`.

## Thiết lập Firebase bắt buộc

1. Enable Email/Password provider trong Firebase Authentication.
2. Tạo teacher Auth user và xác minh email.
3. Tạo Teacher Registry document tương ứng với UID.
4. Đăng ký App Check cho App Ck, thiết lập debug token và Play Integrity.
5. Chỉ deploy Firestore Security Rules sau khi kiểm thử bằng Firebase Emulator Suite.

Không commit service-account key, Firebase Admin credential, mật khẩu, debug App Check token hoặc signing key.

## Legacy data

Realtime Database data và Cloud Firestore data là hai nơi lưu trữ riêng. Không có migration tự động trong thay đổi này. Không xóa Apps Script deployment hoặc Realtime Database data cho đến khi có kế hoạch migration riêng được phê duyệt.

Không tuyên bố build/test thành công nếu chưa chạy và quan sát kết quả thực tế.
