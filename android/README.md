# Tally — Money Calendar (Native Android Kotlin)

Ứng dụng lịch tài chính cá nhân chuyên nghiệp xây dựng bằng **Kotlin**, **Jetpack Compose**, **Material Design 3**, **MVVM + Clean Architecture**, **Hilt**, **Room**, **Coroutines/Flow**, **Retrofit**, **Navigation Compose**, tuân thủ **SOLID** và viết unit test bằng **MockK**.

## Cấu trúc thư mục
- `domain/`: Entities thuần Kotlin, Repository interfaces, UseCases (`GetMonthlySummaryUseCase`, `AddTransactionUseCase`, ...).
- `data/`: Room database (`TransactionEntity`, `BillEntity`, DAOs), Retrofit API (`MoniiApiService`), Mappers, Repository implementations (offline-first).
- `di/`: Hilt modules (`DispatcherModule`, `DatabaseModule`, `NetworkModule`, `RepositoryModule`).
- `presentation/`: Material 3 Theme, Navigation Compose, `CalendarViewModel`, `CalendarScreen`.
- `test/`: Unit tests với **MockK**, **kotlinx-coroutines-test**, và **Turbine**.

## Nguyên tắc SOLID
- **S (Single Responsibility)**: Mỗi UseCase, Mapper, DAO và Screen chỉ đảm nhận đúng 1 trách nhiệm.
- **O (Open/Closed)**: Thêm loại giao dịch hoặc bộ lọc mới không làm vỡ logic tính toán cốt lõi.
- **L (Liskov Substitution)**: Repository implementation có thể thay thế hoàn toàn bằng Mock/Fake trong test.
- **I (Interface Segregation)**: Tách riêng `TransactionRepository`, `BillRepository`, `SettingsRepository`.
- **D (Dependency Inversion)**: Domain chỉ phụ thuộc interface; Data implement và Hilt inject ở runtime.

## Chạy project
1. Mở thư mục này trong **Android Studio Ladybug (2024.2+)**.
2. Sync Gradle (Version Catalog ở `gradle/libs.versions.toml`).
3. Chạy unit test: `./gradlew testDebugUnitTest`.

## Tự động phát hành phiên bản mới (GitHub Actions)
- Mỗi lần push lên nhánh `main`, workflow `.github/workflows/android-auto-release.yml` tự động:
  1. Chạy MockK unit tests (`./gradlew testDebugUnitTest`).
  2. Tự tăng phiên bản trong `version.properties` theo Conventional Commits (`fix:` tăng patch, `feat:` tăng minor, `BREAKING CHANGE:` tăng major).
  3. Build APK (ký release nếu có secrets, hoặc debug APK nếu chưa cấu hình).
  4. Tạo Git tag `vX.Y.Z`, cập nhật `version.properties` (kèm `[skip ci]` để tránh lặp vô hạn) và phát hành **GitHub Release** đính kèm file APK + changelog.
- Bật quyền ghi trong GitHub: **Settings → Actions → General → Workflow permissions → Read and write permissions**.
- Để ký APK Release chính thức, thêm 4 secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
