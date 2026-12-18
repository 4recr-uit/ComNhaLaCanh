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
| Tủ lạnh | Thêm, sửa, xóa nguyên liệu, chọn số người và thời gian nấu | Lưu trên thiết bị |
| Gợi ý và khám phá | Phân biệt món nấu ngay, cần kiểm tra lượng hoặc cần bổ sung | Đối sánh cục bộ trên bốn món mẫu |
| Công thức và Sổ tay | Đổi khẩu phần, xem nguyên liệu và cách nấu, lưu món yêu thích | Hoạt động cục bộ |
| Khẩu vị | Ưu tiên nhóm món yêu thích và lọc nguyên liệu cần tránh | Lưu trên thiết bị |
| Dinh dưỡng | Xem năng lượng và macro cho một phần hoặc cả món | Số liệu minh họa |
| Bếp AI | Hỏi về nguyên liệu cần chuẩn bị, mẹo và các bước nấu | Phản hồi mẫu theo ngữ cảnh, chưa kết nối Qwen |

Để thử, chọn **Khám phá trước → Thêm nguyên liệu**. Thêm 300 g thịt ba chỉ, chọn 4 người và nhấn **Xem món gợi ý**. Ở món thịt kho trứng, bếp sẽ báo thiếu 200 g thịt cùng các nguyên liệu chưa nhập. Đổi xuống 2 người trong Chi tiết để xem định lượng mới.

Ứng dụng chạy ngoại tuyến. Xác thực, API Go và model Qwen chưa được tích hợp.

### Nền tảng xác thực email — mốc 1 và 2

Đã có `data/auth` (DTO, policy, AuthApi, AuthRepository/RemoteAuthRepository),
`data/network` (Retrofit/OkHttp, Moshi, lỗi có cấu trúc) và `AuthUiState` cho luồng email.
Validation đăng ký dùng mật khẩu 15–128 Unicode code point, thống nhất với Go.
HTTP client không log credential, tự retry POST hoặc đi theo redirect.

Các lớp này được kiểm thử bằng MockWebServer; **chưa nối nút đăng ký/đăng nhập với server**.
Giao diện vẫn ghi rõ bản xem trước. Màn xác minh email, ViewModel, TokenStore,
SessionManager và điều hướng tài khoản thuộc các mốc sau.

Debug dùng `http://10.0.2.2:8080/`; cleartext chỉ được phép trên các địa chỉ local
trong cấu hình debug. Release yêu cầu HTTPS và chưa cấu hình host; khởi tạo API client
khi URL còn trống sẽ bị từ chối. Không có token hoặc secret trong BuildConfig.

Fixture contract độc lập trong `app/src/test/resources/contracts/` phải khớp bản chuẩn
ở repo backend `contracts/`. Chạy script backend `scripts/validate_auth_contract.py`
với `--android ../ComNhaLaCanh` để kiểm tra cả OpenAPI và sự đồng nhất giữa hai repo.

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
| `data/GuestKitchen.kt` | Dữ liệu khách trên máy, lưu bằng SharedPreferences |
| `ui/fridge` | Nhập nguyên liệu, đổi đơn vị, đối sánh khẩu phần và xếp hạng bốn món mẫu |
| `ui/home`, `ui/discover`, `ui/notebook`, `ui/profile` | Trang chủ và các tab chức năng |
| `ui/recipe`, `ui/ai` | Công thức, bảng dinh dưỡng và hỏi đáp minh họa |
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
