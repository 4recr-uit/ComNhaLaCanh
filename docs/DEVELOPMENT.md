# Hướng dẫn phát triển

Cập nhật: 06/12/2026 · Cấu hình dưới đây phản ánh repository tại thời điểm soạn.

## 1. Môi trường

| Thành phần | Cấu hình dự án |
|---|---|
| Android | min SDK 24; compile/target SDK 37 |
| Gradle Wrapper | 9.5.0 |
| Android Gradle Plugin | 9.3.3 |
| Kotlin Compose plugin | 2.2.10 |
| Compose BOM | 2026.02.01 |
| Gradle daemon JVM | Toolchain 25 trong `gradle/gradle-daemon-jvm.properties` |
| Java source/target compatibility | 11 trong module app; khác với JVM chạy Gradle |

Dùng Android Studio tương thích cấu hình hiện có, Android SDK và máy ảo/thiết bị API 24 trở lên. Không nâng dependency chỉ để loại cảnh báo có phiên bản mới. Phiên bản chuẩn lấy từ Gradle files khi tài liệu chưa cập nhật.

## 2. Khởi chạy

1. Mở thư mục chứa `settings.gradle.kts` bằng Android Studio.
2. Hoàn tất Gradle Sync; cài SDK 37 và toolchain được yêu cầu. Lần đầu cần mạng để tải dependency.
3. Kiểm tra SDK path trong `local.properties`; đây là file theo máy, không commit.
4. Tạo thiết bị trong Device Manager hoặc kết nối điện thoại có USB debugging.
5. Chọn cấu hình `app`, nhấn Run. Điểm vào hiện tại là đăng nhập mẫu.

Không cần API key, tài khoản Google hoặc backend để chạy bản UI hiện tại.

## 3. Lệnh thường dùng

Chạy tại thư mục gốc trên PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Lệnh cuối cần thiết bị được ADB nhận diện. Trên macOS/Linux dùng `./gradlew`. Kiểm tra công cụ build bằng `gradlew --version` tương ứng hệ điều hành; kiểm tra thiết bị bằng `adb devices` nếu platform-tools có trong PATH.

APK debug: `app/build/outputs/apk/debug/app-debug.apk`. Báo cáo unit test: `app/build/reports/tests/testDebugUnitTest/`. Lint: `app/build/reports/lint-results-debug.html`. Báo cáo kiểm thử thiết bị: `app/build/reports/androidTests/connected/debug/`.

Preview có sẵn trong `AuthScreen.kt` và `BrandComponentsPreview.kt`; build/sync trước khi mở Preview.

## 4. Quy ước đóng góp

- Đọc yêu cầu và thiết kế liên quan trước khi thêm màn hình.
- Dùng token theme, chuỗi tài nguyên và thành phần chung. Tránh hardcode màu/chuỗi lặp lại.
- Tách quy tắc có thể kiểm thử khỏi composable. Callback biểu thị hành động; UI không tự truy cập network.
- Đặt tên resource chữ thường và gạch dưới; giữ ảnh gốc khi tạo biến thể.
- Khi thêm font/ảnh, lưu nguồn và giấy phép tương ứng; giấy phép font phân phối cùng APK trong assets.
- Không log email, password hoặc token. Không commit SDK path, keystore, build output và secret.
- Trước commit: kiểm tra diff, chạy kiểm tra phù hợp, cập nhật tài liệu bị ảnh hưởng.
- Mô tả thay đổi bằng hành vi trước/sau, cách kiểm tra và giới hạn còn lại. Không ghi backend đã hoàn tất nếu mới có UI.

## 5. Xử lý vấn đề thường gặp

| Triệu chứng | Cách kiểm tra |
|---|---|
| Gradle không tìm thấy Java | Kiểm tra Gradle JDK/toolchain trong Android Studio và `gradle-daemon-jvm.properties`; không nhầm Java compatibility 11 với daemon 25 |
| Không tìm thấy SDK | Cài SDK được yêu cầu, sửa `local.properties` bằng đường dẫn của máy |
| Tải dependency bị chặn | Kiểm tra kết nối/proxy/quyền truy cập; không đổi version ngẫu nhiên |
| Preview chưa hiện | Chờ Sync, build app, kiểm tra font/resource được nhận diện |
| ADB offline | Chờ boot xong, kiểm tra đúng serial; ưu tiên khởi động lại thiết bị thử riêng thay vì tác động các thiết bị khác |
| Cài APK streaming treo | Có thể thử `adb -s <serial> install --no-streaming -r <apk>` sau khi dừng lệnh cài cũ |
| Lint lỗi nội bộ khi đang sửa file | Hoàn tất ghi file, chạy lại một lần; nếu lặp lại lưu lỗi để điều tra, không tắt toàn bộ Lint |

## 6. Làm việc với dữ liệu mẫu

Dùng một bộ fixture chung theo [DATA_MODEL.md](DATA_MODEL.md). Món ở thẻ và chi tiết phải cùng ID và nội dung. Bao gồm dữ liệu dài, thiếu ảnh và danh sách rỗng; không dùng dữ liệu cá nhân thật cho test. Khi thêm nguồn thật, giữ fake để Preview và test không phụ thuộc mạng.
