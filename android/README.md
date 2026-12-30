# Tally — Money Calendar (Native Android Kotlin)

Ứng dụng lịch tài chính cá nhân xây dựng bằng **Kotlin**, **Jetpack Compose**, **Material Design 3**, **MVVM + Clean Architecture**, **Hilt**, **Room**, **Coroutines/Flow**, **CameraX**, **osmdroid**, và **Firebase Auth + Cloud Firestore**.

## Tính năng chính
- **Lịch chi tiêu nhiệt màu & Hóa đơn định kỳ** (Room offline-first + đồng bộ Cloud Firestore).
- **Tally Cam** (CameraX khung vuông chụp nhanh bữa ăn/hóa đơn, flash, zoom 1×/2×, đổi cam trước/sau, chú thích lưu thẳng lên lịch).
- **Ghi chép bằng giọng nói** (xin quyền micro runtime + tách số tiền & phân loại tiếng Việt tự động).
- **Tự động ghi chuyển khoản ngân hàng & ví điện tử** (`NotificationListenerService` nhận diện VCB, MB, Techcombank, BIDV, ACB, TPBank, VPBank, MoMo, ZaloPay... và tự xếp loại Đổ xăng, Ăn vặt, Cà phê, Mua sắm, Hóa đơn, Khác).
- **Thống kê 3 chế độ**: **Danh mục** | **Lịch nhiệt** | **Bản đồ chi tiêu** (OpenStreetMap `osmdroid`, không cần Google Maps API key, tự gom cụm theo GPS thật).
- **Tự động kiểm tra & cập nhật ngay trong app** (`AppUpdateChecker` tải thẳng `Tally-vX.Y.Z.apk` với thanh tiến độ `%` và mở trình cài đặt Android qua `FileProvider`).

## Phát hành APK Release tự động (GitHub Actions)
Workflow `.github/workflows/auto-release.yml` tự động kiểm tra biên dịch, chạy MockK unit tests, tăng phiên bản trong `version.properties`, build **`assembleRelease` (`Tally-vX.Y.Z.apk`, không còn `-debug`)** và phát hành GitHub Release.

### Cài đặt Keystore cố định (1 lần duy nhất)
Để **cập nhật đè ngay trong app giữ nguyên dữ liệu** và **Google Sign-In hoạt động ổn định vĩnh viễn**, chạy:

```bash
cd android
bash scripts/setup-signing.sh
```

Script này sẽ:
1. Tạo file `tally-release.jks` cố định (đã được `.gitignore` chặn, tuyệt đối không commit lên Git).
2. In mã **SHA-1** & **SHA-256** để bạn thêm vào **Firebase Console** (project `ai-studio-applet-webapp-4d6fa`, package `com.monii.moneycalendar`).
3. Tự động đẩy 4 GitHub Secrets nếu máy có `gh` CLI (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).

Nếu chưa cài 4 secret trên, GitHub Actions vẫn build được file Release thật (`Tally-vX.Y.Z.apk`) ký bằng khóa tạm thời, nhưng mỗi bản sẽ có SHA-1 khác nhau.

## Chạy local
1. Mở thư mục `android/` trong **Android Studio Ladybug (2024.2+)**.
2. Sync Gradle (`gradle/libs.versions.toml`).
3. Chạy unit test: `./gradlew testDebugUnitTest`.
