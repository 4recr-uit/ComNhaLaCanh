<p align="center">
  <img src="docs/assets/logo-rounded.png" alt="Logo Cơm Nhà Lá Cành" width="160" />
</p>

<h1 align="center">Cơm Nhà Lá Cành</h1>

<p align="center">
  <strong>Sổ tay nấu ăn cá nhân, lấy cảm hứng từ bữa cơm gia đình Việt</strong><br />
  <em>Mỗi khẩu vị, một công thức riêng.</em>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&amp;logo=android&amp;logoColor=white" alt="Platform: Android" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&amp;logo=kotlin&amp;logoColor=white" alt="Language: Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=flat-square&amp;logo=jetpackcompose&amp;logoColor=white" alt="UI: Jetpack Compose" />
  <img src="https://img.shields.io/badge/Design-Material_3-A65A28?style=flat-square" alt="Design: Material 3" />
  <img src="https://img.shields.io/badge/Min_SDK-24-82952F?style=flat-square" alt="Min SDK: 24" />
  <img src="https://img.shields.io/badge/Target_SDK-37-82952F?style=flat-square" alt="Target SDK: 37" />
</p>

## Giới thiệu

**Cơm Nhà Lá Cành** là dự án ứng dụng Android hướng đến việc đồng hành cùng người dùng trong căn bếp hằng ngày: tìm món phù hợp, lưu công thức yêu thích và chuẩn bị những bữa cơm mang dấu ấn riêng.

Lấy cảm hứng từ ẩm thực gia đình Việt Nam, ứng dụng kết hợp nội dung nấu ăn gần gũi với trải nghiệm cá nhân hóa theo khẩu vị. Mục tiêu là giúp câu hỏi “Hôm nay nấu gì?” trở nên dễ trả lời hơn.

## Tính năng chính

| Tính năng | Trải nghiệm hướng đến | Trạng thái |
|---|---|---|
| Tài khoản | Đăng nhập, đăng ký và khôi phục mật khẩu | Đã có giao diện, điều hướng và kiểm tra biểu mẫu |
| Khám phá món ăn | Tìm món Việt theo tên, nguyên liệu và nhu cầu bữa ăn | Dự kiến phát triển |
| Công thức và sổ tay | Xem nguyên liệu, các bước nấu và lưu món yêu thích | Dự kiến phát triển |
| Khẩu vị cá nhân | Thiết lập sở thích để nhận gợi ý phù hợp | Dự kiến phát triển |

Phiên bản hiện tại tập trung vào nền tảng giao diện. Xác thực tài khoản, kết nối Google và gửi email chưa được tích hợp; các thao tác tương ứng chưa tạo tài khoản hoặc phiên đăng nhập thật.

## Thiết kế trải nghiệm

Phong cách **Warm Organic Minimalism** thể hiện qua nền kem, nâu đất, điểm nhấn cam và xanh olive. Hình khối bo tròn, bố cục thoáng và phân cấp nội dung rõ ràng tạo cảm giác ấm cúng như một cuốn sổ tay nấu ăn.

**Be Vietnam Pro** được dùng cho nội dung giao diện, **Lora** dành cho tiêu đề biên tập. Font được đóng gói cục bộ; các biểu mẫu hỗ trợ cuộn khi mở bàn phím và khi tăng cỡ chữ.

## Kiến trúc ứng dụng

Ứng dụng hiện gồm một module `app`, sử dụng `MainActivity` làm điểm khởi động và Jetpack Compose để xây dựng giao diện. Mã nguồn được tách theo trách nhiệm:

| Thành phần | Vai trò |
|---|---|
| `ui/auth` | Màn hình xác thực, điều hướng nội bộ và kiểm tra dữ liệu biểu mẫu |
| `ui/components` | Các thành phần tái sử dụng: nút, ô nhập, đường phân cách |
| `ui/theme` | Hệ thống màu, typography, hình dạng và khoảng cách |
| `res` và `assets` | Chuỗi giao diện, logo, icon, font và giấy phép tài nguyên |

Logic kiểm tra biểu mẫu được tách khỏi phần trình bày để kiểm thử độc lập. Các thành phần giao diện có Compose Preview phục vụ quá trình phát triển.

## Công nghệ sử dụng

| Nhóm | Công nghệ |
|---|---|
| Ngôn ngữ | Kotlin |
| Giao diện | Jetpack Compose, Material Design 3 |
| Build | Gradle Wrapper, Kotlin DSL, Version Catalog |
| Kiểm thử | JUnit 4, Compose UI Test, Android Lint |
| Nền tảng | Android 7.0+ (API 24), Compile / Target SDK 37 |

## Cài đặt và phát triển

**Môi trường:** Android Studio, Android SDK 37 và JDK 25 cho Gradle daemon.

1. Mở thư mục gốc dự án bằng Android Studio và hoàn tất Gradle Sync.
2. Cài SDK và Java toolchain theo cấu hình dự án nếu được yêu cầu.
3. Chọn module `app`, thiết bị hoặc máy ảo API 24 trở lên, sau đó nhấn **Run**.

Build bản debug, chạy unit test và kiểm tra Lint trên Windows:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Chạy kiểm thử giao diện khi có thiết bị hoặc máy ảo kết nối:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

Trên macOS hoặc Linux, dùng `./gradlew` thay cho `.\gradlew.bat`.
