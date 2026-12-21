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
| Tài khoản | Đăng ký/đăng nhập email, đăng nhập Google, khôi phục phiên và đăng xuất | Android + Go auth dùng chung session; vẫn có chế độ khách `Khám phá trước` |
| Tủ lạnh | Tìm nguyên liệu từ API, thêm, sửa, xóa, chọn số người và thời gian nấu | Lưu trên thiết bị (`kitchen_v2` đã migration từ `kitchen_v1`), tìm kiếm qua `GET /v1/ingredients` |
| Gợi ý và khám phá | Phân nhóm Nấu ngay / Cần kiểm tra / Cần bổ sung; tìm kiếm, lọc và phân trang | Kết nối `POST /v1/recommendations` và `GET /v1/recipes` (cursor pagination) |
| Công thức và Sổ tay | Đổi khẩu phần, xem các bước, lưu món và khôi phục Sổ tay trên thiết bị khác | `GET /v1/recipes/{id}`; tài khoản đồng bộ qua `GET/POST /v1/me/favorites`, có outbox offline; khách lưu riêng trên thiết bị |
| Sổ tay offline | Tự tải toàn bộ nội dung và ảnh được cung cấp khi lưu món; tìm trong bản tải, xem món và đổi khẩu phần khi mất mạng | Bản tải riêng cho khách/từng tài khoản, không bị dọn cùng cache xem gần đây; có trạng thái tải, thử lại và cập nhật bản tải |
| Khẩu vị | Ưu tiên nhóm món yêu thích và lọc nguyên liệu cần tránh | Lưu trên thiết bị, gửi kèm trong `POST /v1/recommendations` và `POST /v1/chat` |
| Dinh dưỡng | Xem năng lượng và macro cho một phần hoặc cả món theo 3 trạng thái | Tính từ `GET /v1/recipes/{id}` (`complete`, `partial`, `insufficient_data`) |
| Bếp AI | Hỏi về nguyên liệu, định lượng và cách nấu theo ngữ cảnh món | Yêu cầu đăng nhập ở Android và backend; giữ món/khẩu phần sau đăng nhập, người dùng tự gửi câu hỏi; xử lý lỗi mạng/phiên/503 |
| Cập nhật ứng dụng | Kiểm tra bản mới, xem thay đổi, tải APK và mở trình cài đặt Android | Đã merge cập nhật qua GitHub Release (PR #11); còn nghiệm thu nâng cấp giữa hai bản release trên thiết bị |

**Tiến độ 21/12/2026:** đã triển khai đồng bộ Sổ tay ở Android/Go, bên cạnh khôi phục mật khẩu và cập nhật APK qua GitHub Release. Có hàng đợi bền, nhận diện thao tác gửi lại và xử lý xung đột từng món; không tự nhập Sổ tay khách. Backend cần migration **000006** trước khi phát hành Android mới; chưa deploy production trong lượt này. Xem [tiến độ, kiểm chứng và ưu tiên tiếp theo](PROGRESS.md) cùng [TODO triển khai](TODO.md).

**Bổ sung offline:** món đã lưu tự tải nguyên liệu, hướng dẫn, mẹo, dinh dưỡng, ảnh bìa và ảnh bước nấu khi app đang mở. Chờ nhãn **Sẵn sàng dùng offline** để bảo đảm đã tải đủ. Có thể đổi khẩu phần và tìm theo tên món/nguyên liệu trong nội dung đã tải. Nút **Cập nhật bản tải offline** lấy nội dung mới khi có mạng và giữ bản cũ nếu cập nhật lỗi. Backend mới cung cấp `offlineScaling` để kết quả tính trên máy khớp online; server cũ vẫn dùng được với cảnh báo chênh lệch do làm tròn. Đợt offline không cần thêm migration DB; đã commit/push, chưa nghiệm thu production trong phiên này.

**Quyền khách:** chọn **Khám phá trước** để tìm món, xem công thức/dinh dưỡng, dùng Tủ lạnh/khẩu vị và lưu/tải Sổ tay trên thiết bị. Gợi ý món mới cần server. Khách bấm Bếp AI hoặc Hỏi AI trong món sẽ thấy **Đăng nhập để dùng Bếp AI**; chọn **Để sau** để tiếp tục. Sau đăng nhập, chỉ món/khẩu phần được chuyển sang AI, không tự gửi câu hỏi hoặc nhập dữ liệu khách. Sổ tay tài khoản có đồng bộ; Tủ lạnh/khẩu vị hiện chưa đồng bộ. Bếp AI luôn cần mạng và phiên hợp lệ; tài khoản cache khi offline vẫn đọc được Sổ tay đã tải.

Với tài khoản đã đăng nhập, mở lại app khi không có mạng vẫn giữ quyền đọc Sổ tay đã tải nếu phiên chưa hết hạn hoàn toàn. Access token hết hạn không được gửi đến API; app chờ có mạng mới refresh. Đăng nhập mới và phiên hết hạn hoàn toàn vẫn cần mạng.

Để thử, chọn **Khám phá trước → Thêm nguyên liệu**. Thêm 300 g thịt ba chỉ, chọn 4 người và nhấn **Xem món gợi ý**. Ở món thịt kho trứng, backend trả về thiếu 200 g thịt ba chỉ cùng các nguyên liệu chưa nhập. Lưu món, chờ tải đủ trong Sổ tay, rồi tắt mạng: mở lại món và đổi sang 2 người để xem định lượng/dinh dưỡng tính từ bản đã tải. Gợi ý món mới và Bếp AI vẫn cần máy chủ.

Ứng dụng mặc định kết nối backend Go tại `https://api.hdatuan.dev/` qua HTTPS. Backend auth cùng migration 000004 đã được ghi nhận deploy ở đợt trước; người dùng đã xác nhận đăng ký/đăng nhập email và đăng nhập Google thành công trên Android. Bản mã nguồn hiện tại đồng bộ Sổ tay theo tài khoản khi app đang mở, tự thử lại sau lỗi và hỗ trợ **Đồng bộ ngay**. Tủ lạnh, khẩu vị và cache vẫn lưu trên thiết bị, tách riêng theo tài khoản/khách. API Sổ tay cần backend mới và migration 000006; nếu server chưa hỗ trợ, app giữ thay đổi local để gửi lại sau.

### Cấu hình đăng nhập Google

Google dùng Credential Manager lấy ID token gắn với nonce từ server; Go xác minh rồi cấp
token ứng dụng. Email/password cũng nhận cùng loại session do backend cấp. Một SessionManager
ở phạm vi process quản lý restore, refresh tuần tự và logout cho mọi Activity; SecureSessionStore
dùng Android Keystore/AtomicFile trong noBackupFilesDir. Access TTL 15 phút, phiên tối đa
30 ngày. `429` khi refresh giữ token chưa bị tiêu thụ và chờ `Retry-After`; response refresh
bị mất hoặc process chết giữa rotation vẫn yêu cầu đăng nhập lại, không phát lại token cũ.

`GOOGLE_WEB_CLIENT_ID` trong `gradle.properties` là OAuth client loại **Web application**,
được sinh thành `BuildConfig.GOOGLE_WEB_CLIENT_ID` cho cả debug và release. Khi tích hợp
Credential Manager, giá trị này được truyền vào `serverClientId`. Backend kiểm tra
audience (`aud`) bằng đúng Web Client ID đó. Client ID là thông tin công khai, không phải secret.

CI sử dụng giá trị trong repo, không cần thêm GitHub Secret. Đổi project/môi trường bằng
`-PGOOGLE_WEB_CLIENT_ID=<web-client-id>` khi build và cấu hình backend tương ứng.
Android OAuth clients trên Google Cloud đăng ký package + SHA-1 debug/release;
không dùng Android Client ID làm `serverClientId`. Không cần Client secret hoặc Firebase.

### Đăng ký và đăng nhập email/password

Màn hình auth có form đăng ký (họ tên, email, mật khẩu, nhập lại mật khẩu) và đăng nhập,
cùng lựa chọn Google và `Khám phá trước`. Mật khẩu ở state trong bộ nhớ của form để người
dùng thử lại sau lỗi; không được lưu vào Bundle. SessionManager lưu session do backend cấp
bằng Keystore.
Đăng ký email tạo tài khoản ngay. Từ màn hình đăng nhập, chọn **Quên mật khẩu?** để nhận liên kết dùng một lần có hạn 30 phút. Đặt mật khẩu mới thành công sẽ thu hồi các phiên cũ của tài khoản. Trên Android, `https://hdatuan.dev/.well-known/assetlinks.json` cần khai báo package `com.example.comnhalacanh`, relation `delegate_permission/common.handle_all_urls` và SHA-256 của chứng thư ký APK đang cài để hệ thống tự mở liên kết bằng ứng dụng.

Không tự chuyển dữ liệu khách vào tài khoản; đổi tài khoản xóa ViewModels và dùng
preferences/cache riêng. Logout offline vẫn xóa phiên local và thông báo server
chưa xác nhận thu hồi. Server cần migration 000004 và backend mới để các API email hoạt động.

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
| `data/notebook` | API Sổ tay, snapshot/outbox bền theo tài khoản, UUID/revision, xử lý gửi lại và xung đột; một bộ đồng bộ dùng chung cho các Activity cùng tài khoản |
| `data/offline` | Bản tải công thức/ảnh riêng, ghi file có phục hồi, tự tải lại theo bookmark, cập nhật an toàn và tính khẩu phần từ dữ liệu gốc |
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

Kiểm thử Android với API Sổ tay thật: chuẩn bị backend local trên cổng 18081, dùng **DB thử nghiệm riêng** đã chạy migration/seed. Chọn máy ảo thử nghiệm, thiết lập `adb -s <serial> reverse tcp:18081 tcp:18081` và biến `ANDROID_SERIAL=<serial>`, rồi chạy:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.notebookTestBaseUrl=http://127.0.0.1:18081/"
```

`NotebookBackendIntegrationTest` dùng hai vùng lưu thiết bị độc lập và hai tài khoản thử nghiệm để kiểm tra đồng bộ, offline/recreation, mất response sau commit và tách dữ liệu khách. Khi không truyền URL test, riêng ca phụ thuộc backend này được bỏ qua; lượt nghiệm thu phải truyền URL để chạy cả ca này. Unit test HTTP dùng fixture `notebook-v1.json` giống backend.

`NotebookOfflineBackendTest` cũng cần URL trên, kiểm tra tải từ Go thật rồi tạo lại storage và đổi khẩu phần bằng client không truy cập được server. `NotebookOfflineScreenTest` dùng HTTP server thử nghiệm trên máy ảo, tải/giải mã ảnh thật, tắt server rồi tìm món và đổi khẩu phần. `offline-recipes-v1.json` dùng chung với backend đối chiếu 70 trường hợp khẩu phần, gồm lượng lẻ và dữ liệu dinh dưỡng thiếu. Bản tải chỉ được tính hoàn thành khi nội dung hợp lệ và mọi ảnh được cung cấp đều tải/giải mã được; ảnh quá 10 MiB hoặc hỏng giữ trạng thái chưa hoàn tất.

`GuestAccessScreenTest` kiểm tra nhắc đăng nhập ở mọi tab/chi tiết món, hủy/thất bại/thành công khi đăng nhập, phục hồi trạng thái, cỡ chữ lớn, phiên bị thu hồi và giữ riêng dữ liệu khách. `AiAccessBackendTest` dùng cùng URL test để kiểm tra 401 của khách/token sai, token được gia hạn sau offline và thu hồi phiên giữa hai tài khoản với Go/PostgreSQL thật.

## Phân loại món và metadata nguồn

Giữ bộ lọc Món mặn / Món canh / Món rau. Backend chuẩn hóa `category`; `sourceCategory` tùy chọn được giữ qua DTO, domain, bản tải offline và `toSummary()`. Món `other` vẫn có trong Tất cả. `RecipeCategoryBackendTest` nhận riêng `categoryTestBaseUrl`, dùng backend/DB thử nghiệm và catalog mở rộng từ `scripts/build_category_test_seed.py` ở repo backend; không dùng production.
