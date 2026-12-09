# Kiến trúc ứng dụng

> Cập nhật triển khai: MainActivity gọi AppRoot. AppRoot giữ luồng auth/khách và SaveableStateHolder cho phần chính. MainScreen quản lý bốn tab, saved IDs, khẩu vị và các list state bằng Compose state; HomeData chứa bốn món mẫu. Chưa bổ sung ViewModel, database hoặc navigation library. Password vẫn thuộc auth memory state. Dữ liệu món lưu/khẩu vị có thể được phục hồi qua saved state nhưng không có cam kết giữ sau đóng app, force-stop hoặc đồng bộ.

Cập nhật: 06/12/2026. Phần hiện có được đối chiếu mã nguồn; hướng mở rộng chưa triển khai.

## 1. Hiện trạng

Một module Android `app`, một `MainActivity`, UI bằng Kotlin và Compose. Chưa có ViewModel, repository, cơ sở dữ liệu, DI framework hoặc Navigation Compose trong dependency hiện tại. Không mô tả dự án là đã áp dụng MVVM/Clean Architecture.

```mermaid
flowchart TD
    A[MainActivity] --> T[ComNhaLaCanhTheme]
    T --> R[AuthRoute]
    R --> S[AuthScreen theo AuthMode]
    S --> C[BrandComponents]
    S --> V[validateAuthForm]
    T --> D[Color · Type · Dimensions]
```

| Vị trí | Trách nhiệm |
|---|---|
| `MainActivity.kt` | Edge-to-edge, system bar và điểm vào Compose |
| `ui/auth/AuthScreen.kt` | Chọn màn hình, form state, dialog và Preview |
| `ui/auth/AuthValidation.kt` | Kiểm tra dữ liệu thuần Kotlin, không gọi network |
| `ui/home/MainScreen.kt` | Bốn tab, trạng thái lưu chung, ID món đang mở và điều hướng chi tiết bằng Compose state |
| `ui/home/MainBottomBar.kt` | Bốn tab và nút Bếp AI ở giữa; nhận selected tab và callback từ MainScreen |
| `ui/ai/AiChatScreen.kt` | Màn hội thoại, gợi ý nhanh, ô nhập, phản hồi mẫu và thẻ món dùng chung |
| `ui/ai/AiConversation.kt` | State hội thoại có Saver, vòng đời gửi/thử lại/reset và bộ phản hồi cục bộ theo từ khóa |
| `ui/discover/DiscoverScreen.kt` | Danh sách kết quả, tìm kiếm và bottom sheet có bản nháp; callback cập nhật state ở MainScreen |
| `ui/discover/RecipeSearch.kt` | Chuẩn hóa và tìm nhiều từ, kết hợp loại món/thời gian/đã lưu, sắp xếp ổn định theo thời gian |
| `ui/components/RecipeRow.kt` | Thẻ món chung cho Trang chủ, Khám phá, Sổ tay và Bếp AI |
| `ui/profile/ProfileScreen.kt` | Thẻ khách, Sổ tay với số lượng từ saved IDs, tóm tắt khẩu vị và thông tin app |
| `ui/profile/TasteEditorScreen.kt` | Màn chỉnh có bản nháp, xác nhận bỏ thay đổi, Lưu và Preview chữ lớn |
| `ui/profile/TastePreferences.kt` | Danh mục ID ổn định, nhóm lựa chọn, quy tắc mức cay độc quyền, thứ tự chuẩn và Saver |
| `ui/notebook/NotebookScreen.kt` | Tìm trong món đã lưu, tổng số món, danh sách và hai trạng thái rỗng; nhận callback từ MainScreen |
| `ui/recipe/RecipeDetailScreen.kt` | Nội dung chi tiết cuộn theo section, callback lưu/quay lại và Preview chữ lớn |
| `ui/recipe/RecipeDetails.kt`, `res/values/recipes.xml` | Khẩu phần, nguyên liệu, lượng, bước nấu và mẹo của bốn món mẫu; dùng cùng ID với HomeData |
| `ui/components` | Nút, ô nhập, divider và gallery Preview |
| `ui/theme` | Token màu/chữ/khoảng cách, shapes và theme sáng |
| `res/values` | Chuỗi tiếng Việt và theme cửa sổ Android |
| `res/font`, `assets/licenses` | Font cục bộ và giấy phép đóng gói |

State: `AuthRoute` giữ chế độ bằng `rememberSaveable`; form giữ tên/email bằng saved state, password bằng `remember`. `key(mode)` reset form khi đổi màn hình. Dialog hợp lệ là phản hồi mẫu, không phải kết quả từ tầng dữ liệu.

Sổ tay giữ truy vấn và danh sách ID chờ Hoàn tác tại `MainScreen` bằng `rememberSaveable`. `SnackbarHostState` chỉ quản lý thông báo; saved IDs vẫn là nguồn chung cho mọi màn. Bỏ lưu liên tiếp gộp thành một nhóm; Hoàn tác hợp nhất ID không trùng vào trạng thái hiện tại, không ghi đè cả bản sao danh sách cũ. Thao tác lưu/bỏ lưu mới trên cùng ID ở màn khác loại ID đó khỏi nhóm Hoàn tác. Host dùng chung với Chi tiết để thông báo vẫn tiếp cận được khi điều hướng. Chưa có lưu trữ lâu dài.

Bếp AI (10/12/2026) có state tại `MainScreen`, tồn tại khi chuyển tab hoặc mở Chi tiết. `rememberAiConversation` hoàn tất phản hồi mẫu sau 800ms bằng coroutine; không gọi API. `AiConversation.Saver` giữ bản nháp, các lượt và ID kế tiếp qua saved-state restoration, giới hạn 20 lượt × 500 ký tự. Reset không tái sử dụng ID để tránh phản hồi cũ gắn vào lượt mới. `SaveableStateHolder` giữ trạng thái màn chat và sự kiện đã cuộn; `LazyListState` giữ vị trí cuộn. Không có lịch sử lưu xuống database hoặc đồng bộ tài khoản.

Khẩu vị (10/12/2026) dùng `TastePreferences` thay danh sách resource ID. Bản đã lưu và cờ mở màn chỉnh ở `MainScreen` dùng `rememberSaveable`; bản nháp/confirm-discard ở `TasteEditorScreen` dùng Saver riêng. Các lựa chọn được chuẩn hóa theo thứ tự danh mục để chọn lại cùng giá trị không tạo thay đổi giả. `ProfileScreen` nhận state/callback, không quản lý nguồn tài khoản hoặc số món riêng. Snackbar Hoàn tác Sổ tay vẫn tiếp cận được ở màn chỉnh. Không thêm dependency, database hay thuật toán gợi ý.

## 2. Hướng mở rộng đề xuất

Khi có tải dữ liệu, lưu trữ và tác vụ bất đồng bộ, thêm ViewModel theo tính năng và repository theo nghiệp vụ. Chỉ thêm use case riêng nếu quy tắc dùng lại hoặc đủ phức tạp; chưa cần chia nhiều module.

```mermaid
flowchart LR
    U[Compose screen] -->|Action| V[Feature ViewModel]
    V -->|UiState| U
    V --> R[Repository interface]
    R --> L[Local source]
    R --> N[Remote source khi có backend]
```

- Screen nhận state và callback; thành phần trình bày không tự gọi API.
- ViewModel quản lý loading/error và lifecycle của tác vụ; không giữ Activity hoặc đối tượng View.
- Repository cung cấp một nguồn trạng thái thống nhất cho lưu món, khẩu vị và công thức.
- Adapter chuyển DTO sang model nội bộ; không rải schema backend vào UI.
- Fake repository dùng cùng hợp đồng với nguồn thật để dựng UI và kiểm thử.
- Lựa chọn Room/DataStore, thư viện HTTP, DI và navigation là quyết định tiếp theo, không phải dependency bắt buộc của bản hiện tại.

Cấu trúc dự kiến khi cần:

```text
ui/
  auth/ discover/ recipe/ saved/ taste/
  components/ theme/ navigation/
data/
  model/ repository/ local/ remote/ sample/
```

## 3. Quy tắc trạng thái

UiState cần biểu diễn rõ nội dung đang hiển thị, trạng thái tải và lỗi có thể thử lại. Tránh dùng nhiều boolean tạo tổ hợp mâu thuẫn như vừa loading toàn màn hình vừa empty success.

- Tìm kiếm hủy hoặc bỏ qua kết quả truy vấn cũ.
- Lưu món dùng một nguồn observable chung, tránh mỗi thẻ giữ một bản sao độc lập.
- Đổi khẩu vị dùng bản nháp và bản đã lưu tách biệt.
- Điều hướng/snackbar không phát lại sau rotation nếu tác vụ đã được xử lý.
- Dữ liệu nhạy cảm không đi qua saved state, URL hoặc log.

## 4. Quyết định đã áp dụng

| Quyết định | Lý do | Giới hạn |
|---|---|---|
| UI trước, backend sau | Chốt trải nghiệm sớm | Auth hiện tại chỉ là mẫu |
| Theme sáng cố định | Giữ nhận diện thương hiệu | Chưa có dark theme |
| Font cục bộ | Đủ dấu tiếng Việt khi offline | Tăng kích thước tài nguyên |
| Lora instance tĩnh | Tương thích min SDK hiện tại | Tên nội bộ được đổi theo giấy phép |
| Kiểm tra form thuần Kotlin | Kiểm thử độc lập UI | Không xác thực danh tính hay tồn tại email |
| Thành phần dùng chung | Giữ cách hiển thị và tương tác thống nhất | Cần tránh API composable quá nhiều tham số khi mở rộng |

## 5. Quy trình thay đổi kiến trúc

Ghi vấn đề, các lựa chọn, quyết định và hệ quả trong PR hoặc tài liệu này. Chốt hợp đồng dữ liệu trước khi nối backend; bổ sung kiểm thử cho đường thành công và lỗi. Không nâng toàn bộ thư viện hoặc chia module chỉ để khớp sơ đồ đề xuất.

Tham chiếu: [DATA_MODEL.md](DATA_MODEL.md), [INTEGRATION_CONTRACTS.md](INTEGRATION_CONTRACTS.md), [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
