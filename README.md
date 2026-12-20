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
| Tài khoản | Đăng nhập, đăng ký và khôi phục mật khẩu | Đã có giao diện, điều hướng và kiểm tra biểu mẫu (chế độ khách `Khám phá trước`) |
| Tủ lạnh | Tìm nguyên liệu từ API, thêm, sửa, xóa, chọn số người và thời gian nấu | Lưu trên thiết bị (`kitchen_v2` đã migration từ `kitchen_v1`), tìm kiếm qua `GET /v1/ingredients` |
| Gợi ý và khám phá | Phân nhóm Nấu ngay / Cần kiểm tra / Cần bổ sung; tìm kiếm, lọc và phân trang | Kết nối `POST /v1/recommendations` và `GET /v1/recipes` (cursor pagination) |
| Công thức và Sổ tay | Đổi khẩu phần theo backend, xem các bước và lưu món yêu thích | Kết nối `GET /v1/recipes/{id}`, danh sách lưu giữ trên thiết bị + cache ngoại tuyến |
| Khẩu vị | Ưu tiên nhóm món yêu thích và lọc nguyên liệu cần tránh | Lưu trên thiết bị, gửi kèm trong `POST /v1/recommendations` và `POST /v1/chat` |
| Dinh dưỡng | Xem năng lượng và macro cho một phần hoặc cả món theo 3 trạng thái | Tính từ `GET /v1/recipes/{id}` (`complete`, `partial`, `insufficient_data`) |
| Bếp AI | Hỏi về nguyên liệu, định lượng và cách nấu theo ngữ cảnh món | Đã tích hợp `POST /v1/chat` (`ChatRepository` & `ChatViewModel`); xử lý thân thiện `HTTP 503` khi máy chủ AI tạm tắt |

Để thử, chọn **Khám phá trước → Thêm nguyên liệu**. Thêm 300 g thịt ba chỉ, chọn 4 người và nhấn **Xem món gợi ý**. Ở món thịt kho trứng, backend sẽ trả về thiếu 200 g thịt ba chỉ cùng các nguyên liệu chưa nhập. Đổi xuống 2 người trong Chi tiết để gọi lại định lượng và dinh dưỡng mới từ backend.

Ứng dụng kết nối tới backend Go tại `https://api.hdatuan.dev/` qua HTTPS, đồng thời giữ tủ lạnh, khẩu vị, sổ tay và cache đọc ngoại tuyến trên thiết bị. Xác thực tài khoản và đồng bộ đám mây theo user chưa triển khai ở backend.

### Xác thực email và cách ly tài khoản — mốc 3–5 (độc lập với MockWebServer)

Đã nối `AuthViewModel`, `VerifyEmailScreen`, `KeystoreTokenStore` (AES-256-GCM trong Android Keystore, `noBackupFilesDir`), `SessionManager` (access token trong RAM, single-flight refresh, logout online/offline) và `UserStorageScope` (tách `SharedPreferences`, `kitchen_cache` và ViewModel theo từng server user ID và chế độ khách).

`AppRoot` điều hướng từ `Restoring`, `Guest`, `Authenticated`, `SessionUnavailable`. `ProfileScreen` hiển thị tên, email, trạng thái xác minh và nút đăng xuất khi đã đăng nhập, giữ nguyên lối vào **Khám phá trước**. Google và quên mật khẩu được ghi rõ chưa khả dụng. Đã vượt qua 91/91 unit test, lint 0 lỗi, build debug/release; kiểm thử xuyên suốt chờ bàn giao backend Go và hộp thư thử.

Debug và release cùng mặc định `https://api.hdatuan.dev/`. Đổi host bằng
`-PAPI_BASE_URL=https://staging.example.com/`; debug local dùng
`-PAPI_BASE_URL=http://10.0.2.2:8080/`. Kitchen và auth dùng chung URL và `ApiOrigin`
để kiểm tra địa chỉ; build type không ghi đè cấu hình. Cleartext chỉ dành cho địa chỉ
local ở debug; release yêu cầu HTTPS. Không có token hoặc secret trong BuildConfig.

Fixture contract độc lập trong `app/src/test/resources/contracts/` phải khớp bản chuẩn
ở repo backend `contracts/`. Chạy script backend `scripts/validate_auth_contract.py`
với `--android ../ComNhaLaCanh` để kiểm tra cả OpenAPI và sự đồng nhất giữa hai repo.

## Thiết kế trải nghiệm

Phong cách **Warm Organic Minimalism** thể hiện qua nền kem, nâu đất, điểm nhấn cam và xanh olive. Hình khối bo tròn, bố cục thoáng và phân cấp nội dung rõ ràng tạo cảm giác ấm cúng như một cuốn sổ tay nấu ăn.

**Be Vietnam Pro** được dùng cho nội dung giao diện, **Lora** dành cho tiêu đề biên tập. Font được đóng gói cục bộ; các biểu mẫu hỗ trợ cuộn khi mở bàn phím và khi tăng cỡ chữ.

## Kiến trúc ứng dụng

Ứng dụng gồm một module `app`, áp dụng kiến trúc **MVVM + Repository Pattern + Unidirectional Data Flow** với Jetpack Compose, `StateFlow` và manual DI qua `AppContainer`:

| Thành phần | Vai trò |
|---|---|
| `data/remote` | `ApiClient` (Retrofit + OkHttp + Kotlinx Serialization), `KitchenApi`, `ChatApi`, DTOs và `ApiErrorParser` |
| `data/local` | `KitchenLocalCache` (cache file JSON ngoại tuyến) và `SeedFallbackCatalog` (metadata tên/đơn vị bootstrap) |
| `data/mapper` | `UnitMapper`, `TasteMapper` và mapper DTO → Domain model |
| `data/repository` | `KitchenRepository`, `IngredientRepository`, `RecipeRepository`, `RecommendationRepository`, `ChatRepository` |
| `data/GuestKitchen.kt`, `LegacyKitchenMigrator.kt` | Lưu trữ khách trên máy (`kitchen_v2`) và migration an toàn từ `kitchen_v1` |
| `domain/model` | Domain models độc lập với Android Resource ID và `AppError` |
| `di/AppContainer.kt` | Manual DI cung cấp singleton repositories và HTTP client |
| `ui/*` | Compose screens + ViewModels (`HomeViewModel`, `DiscoverViewModel`, `FridgeViewModel`, `SuggestionViewModel`, `RecipeDetailViewModel`, `NotebookViewModel`, `ChatViewModel`) |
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
