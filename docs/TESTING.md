# Kế hoạch kiểm thử và nghiệm thu

> Kiểm chứng Cá nhân/khẩu vị 10/12/2026: build debug/test APK và 19 unit test qua. Runner trực tiếp máy ảo báo `OK (15 tests)` cho `ProfileScreenTest` (6), `HomeScreenTest` (5) và `AiNavigationTest` (4); không chạy lại toàn bộ test thiết bị của dự án trong đợt này. Đã kiểm tra số món Sổ tay theo state chung, ba nhóm khẩu vị, Lưu/bỏ chọn, Back sạch/có thay đổi, xác nhận bỏ thay đổi, khôi phục bản nháp/dialog/bản đã lưu, auth quay lại đúng tab, Trang chủ dùng bản đã lưu và màn 320dp/font 200%. Lint: 0 lỗi, 6 cảnh báo có sẵn. Đã xem ảnh Cá nhân rỗng/đã chọn, màn chỉnh và cuộn ở 320dp/font 200%; thay đổi cấu hình máy ảo vẫn giữ bản nháp. Log: `build/ui-check/profile-tests-final.txt`; ảnh: `profile-overview.png`, `profile-tastes.png`, `taste-editor.png`, `taste-editor-large.png`, `taste-editor-large-choices.png`. Chưa xác nhận TalkBack thủ công, API thấp hoặc lưu trữ sau force-stop.

> Kiểm chứng hội thoại Bếp AI 10/12/2026: build debug/test APK, 16 unit test và lint qua (0 lỗi, 6 cảnh báo có sẵn). Runner máy ảo báo `OK (39 tests)` cho bộ đầy đủ ban đầu; sau bổ sung kiểm tra phản hồi đang chờ và sửa con trỏ ô nhập/điểm cuộn, chạy lại toàn bộ `AiChatScreenTest` và `AiNavigationTest` đạt `OK (10 tests)`. Tổng cộng 40 test thiết bị khác nhau đã được kiểm chứng trong đợt này, không phải một lần chạy cả 40. Bao gồm ba gợi ý nhanh, gõ tiếp sau “Tôi có ”, retry không nhân đôi câu hỏi, lưu món/mở Chi tiết, xác nhận reset, giữ bản nháp, khôi phục cả phản hồi đang chờ, màn 320dp/font 200%. Đã xem giao diện màn chào, bàn phím và phản hồi có thẻ món trên máy ảo. Ảnh/log cục bộ trong `build/ui-check`: `ai-chat-welcome.png`, `ai-chat-keyboard.png`, `ai-chat-reply.png`, `ai-chat-tests.txt`, `ai-chat-final-tests.txt`. Chưa kết nối dịch vụ AI, chưa kiểm tra TalkBack thủ công hoặc lưu lịch sử lâu dài.

> Kiểm chứng thanh điều hướng Bếp AI 09/12/2026: build debug/test APK và 11 unit test qua; runner máy ảo báo `OK (34 tests)`, gồm 4 test mới trong `AiNavigationTest`. Đã kiểm tra nút giữa từ mọi tab, đóng/Back giữ điểm đến và truy vấn, phục hồi bảng đang mở, vị trí giữa Khám phá/Sổ tay và vùng chạm tối thiểu 48dp ở chiều rộng 320dp/font 200%, ẩn thanh dưới khi đọc Chi tiết. Lint: 0 lỗi, 6 cảnh báo có sẵn. Đã xem ảnh thanh dưới và bảng giới thiệu tại `build/ui-check/ai-bottom-bar.png`, `ai-intro.png`; log `ai-navigation-tests.txt`. Chưa kết nối hoặc kiểm thử dịch vụ AI; TalkBack thủ công còn cần kiểm tra.

> Kiểm chứng Sổ tay 09/12/2026: build debug/test APK và 11 unit test qua; runner máy ảo báo `OK (30 tests)`, gồm 7 test Sổ tay mới. Đã kiểm tra tìm tên/nguyên liệu chỉ trong món đã lưu, phân biệt hai trạng thái rỗng, xóa tìm kiếm giữ danh sách, Hoàn tác món cuối/nhóm món, không trùng ID, ưu tiên thao tác lưu mới, chuyển tab/đọc chi tiết, phục hồi saved state và font 200%. Lint: 0 lỗi, 6 cảnh báo có sẵn. Đã xem trực quan màn rỗng, có món và snackbar Hoàn tác; log/ảnh ở `build/ui-check/notebook*` (không đưa vào Git). Chưa xác nhận TalkBack thủ công hoặc lưu trữ sau force-stop.

> Kiểm chứng Khám phá 09/12/2026: build debug/test APK thành công; 11 unit test qua (4 mới cho chuẩn hóa tìm kiếm, kết hợp điều kiện, ranh giới thời gian, sắp xếp và không kết quả). Toàn bộ runner báo `OK (23 tests)`; sau chỉnh inset bàn phím, chạy lại riêng Khám phá báo `OK (6 tests)`. Các UI test mới kiểm tra nguyên liệu đầy đủ, xóa từ khóa giữ category, bản nháp/đặt lại/đóng/áp dụng, rỗng và khôi phục, bỏ lưu từ Chi tiết, phục hồi state/chuyển tab và font 200%. Lint: 0 lỗi, 6 cảnh báo có sẵn về phiên bản thư viện và plural tiếng Việt. Đã xem trực quan màn Khám phá và bảng lọc; log/ảnh cục bộ trong `build/ui-check/discover*`, không đưa vào Git. Chưa kiểm tra TalkBack thủ công hoặc persistence.

> Kiểm chứng 09/12/2026: build debug và test APK thành công; 7 unit test qua; Android Lint có 0 lỗi, 6 cảnh báo (4 về phiên bản dependency và 2 gợi ý plural cho chuỗi tiếng Việt). Runner trực tiếp trên emulator báo `OK (17 tests)`. Bộ `RecipeDetailScreenTest` bổ sung 5 kiểm tra: mở từ Trang chủ/lưu chung Sổ tay; tìm đúng món và Back giữ truy vấn; phục hồi chi tiết/vị trí đọc/trạng thái lưu; chữ 200%; dữ liệu bốn món đầy đủ và số lượng nguyên liệu khớp. Đã xem ảnh đầu trang và phần cách làm trên máy ảo; ảnh cục bộ ở `build/ui-check/recipe-detail.png` và `recipe-steps.png`. Chưa xác nhận TalkBack thủ công, API thấp hoặc lưu dữ liệu sau force-stop.

> Kiểm tra mới: HomeScreenTest gồm đường vào khách, chuyển tab/lưu món, tìm kiếm không dấu, khẩu vị chỉ áp dụng khi Lưu và điều hướng ở font 200%. Bộ này kiểm tra dữ liệu mẫu trong Compose state; không chứng minh persistence hoặc backend. Kết quả bản Trang chủ: build debug, Lint và 7 unit test qua; runner thiết bị báo OK (12 tests), gồm 5 test Trang chủ mới và 7 test cũ. Đã xem ảnh Trang chủ đầu trang và danh sách khi cuộn; log cục bộ: `build/ui-check/home-test-results.txt`.

Cập nhật: 06/12/2026. Đây là kế hoạch cùng bản ghi kiểm chứng trước đó, không phải tuyên bố mọi kiểm tra đều đã chạy trong lần cập nhật tài liệu này.

## 1. Kiểm tra hiện có

| Bộ kiểm tra | Phạm vi |
|---|---|
| `AuthValidationTest` | 6 unit test: form trống, email, tên, độ dài password, xác nhận, reset chỉ cần email |
| `AuthScreenTest` | 6 UI test: đăng ký lỗi/đúng, hiện/ẩn password, font 200%, reset, đăng nhập trống và Google mẫu |
| `ExampleUnitTest` | Test mẫu phép tính; không xem là độ phủ nghiệp vụ |
| `ExampleInstrumentedTest` | Test mẫu application context |
| `AiConversationTest` | 5 unit test: giới hạn nhập/lượt, chặn gửi trùng, khớp nguyên liệu không dấu, retry và chống phản hồi cũ sau reset |
| `AiChatScreenTest` | Hội thoại mẫu, thẻ món/Chi tiết/Sổ tay, retry, xác nhận reset, giữ bản nháp và khôi phục phản hồi đang chờ |
| `AiNavigationTest` | Điểm vào từ mọi tab, trạng thái chọn, Back/khôi phục, thanh dưới ở 320dp/font 200%, ẩn thanh khi xem Chi tiết |
| `TastePreferencesTest` | 3 unit test: mức cay độc quyền, chọn nhiều/bỏ chọn, thứ tự ổn định và nhãn nguyên liệu không thích |
| `ProfileScreenTest` | 6 UI test: số món Sổ tay, lưu/xóa khẩu vị và đồng bộ Trang chủ, Back, bản nháp/khôi phục, auth và chữ lớn |
| Android Lint | Phân tích tài nguyên, API và mã Android |

Bản ghi triển khai ngày 06/12/2026: build debug và Lint qua; 7 unit test và 7 instrumentation test qua. Lần chạy thiết bị thành công dùng runner trực tiếp sau lỗi bước cài/chạy của Gradle; không khẳng định lần `connectedDebugAndroidTest` đó thành công. Log cục bộ có thể nằm ở `build/ui-check/instrumentation-results.txt`, không phải artifact được version control.

Các ảnh auth đã được xem trên máy ảo. TalkBack thủ công, API 24/25, tablet và toàn bộ vòng đời Activity chưa được chứng minh chỉ bằng các test này.

## 2. Cách chạy

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Nếu cần chẩn đoán riêng trên thiết bị thử, build test APK và dùng đúng serial:

```powershell
.\gradlew.bat :app:assembleDebugAndroidTest
adb -s <serial> install --no-streaming -r app/build/outputs/apk/debug/app-debug.apk
adb -s <serial> install --no-streaming -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s <serial> shell am instrument -w -r com.example.comnhalacanh.test/androidx.test.runner.AndroidJUnitRunner
```

`<serial>` là placeholder cần thay trước khi chạy. Không cài lại APK khi bộ instrumentation đang chạy. Kết quả runner phải có tổng test thành công, không chỉ dựa vào exit code của shell. Khi applicationId đổi, cập nhật tên runner tương ứng.

## 3. Ma trận kiểm tra thủ công

| Nhóm | Trường hợp | Kỳ vọng |
|---|---|---|
| Auth | Trường trống, email sai, password ngắn, xác nhận sai | Lỗi đúng trường, không thông báo hợp lệ |
| Auth | Gửi hợp lệ, bấm Google | Nói rõ bản mẫu, không tạo phiên giả |
| Điều hướng | Đăng ký/reset → Back, đóng dialog | Trở về đúng màn hình, reset form khi đổi chế độ |
| Vòng đời | Rotation, tái tạo Activity, mở lại app | Hành vi đúng USER_FLOWS; password không phục hồi từ saved state |
| Nhập liệu | IME Next/Done, email dài, dấu tiếng Việt | Di chuyển focus hợp lý, không cắt dấu hoặc che nút |
| Kích thước | 320/360/411dp, cửa sổ rộng khoảng 800dp | Cuộn được, chiều rộng vùng đọc hợp lý |
| Font scale | 100%, 130%, 200% | Nội dung và hành động vẫn tiếp cận được |
| Accessibility | TalkBack, thứ tự focus, nhãn nút mắt | Đọc đúng thao tác và trạng thái; không đọc ảnh trang trí dư thừa |
| Hiển thị | Theme hệ thống sáng/tối, navigation bằng nút/cử chỉ | Brand theme sáng nhất quán, system bar đọc được |
| API | Thiết bị min SDK và API hiện đại | Font, resource và API chạy không crash |

Đo tương phản trên màu thực tế, kể cả opacity và ảnh nền. Test cuộn tới nút ở 200% không thay thế việc đánh giá toàn màn hình.

## 4. Kiểm thử cần bổ sung theo yêu cầu

| Yêu cầu | Kiểm tra chính trước nghiệm thu |
|---|---|
| DISC-01, RECIPE-01 | ID thẻ/chi tiết khớp; món thiếu ảnh, ID sai, bước dài |
| SEARCH-01 | Tiếng Việt có/không dấu, nhiều bộ lọc, truy vấn nhanh, rỗng khác lỗi |
| SAVE-01 | Lưu lặp không trùng, đồng nhất các màn hình, rollback lỗi, giữ sau restart khi có persistence |
| TASTE-01 | Lưu/hủy bản nháp, bỏ chọn hết, quay lại khi chưa lưu |
| SUGGEST-01 | Không có sở thích dùng gợi ý chung; lý do gợi ý khớp quy tắc |
| AUTH-05 | Phiên thành công/thất bại/hết hạn, đăng xuất, lỗi mạng và hủy OAuth |

## 5. Ghi nhận lỗi và điều kiện hoàn thành

Mỗi lỗi ghi màn hình, bước tái hiện, kết quả mong đợi/thực tế, build/commit, API, độ rộng, font scale và log đã loại dữ liệu nhạy cảm. Đính kèm ảnh nếu giúp xác định bố cục.

Chặn nghiệm thu nếu crash, mất dữ liệu, lộ credential, thao tác chính không dùng được hoặc báo thành công sai. Lỗi hình thức không cản thao tác có thể lên backlog với mức ưu tiên rõ.

Thay đổi code cần kiểm tra đúng phạm vi: logic bằng unit test, luồng bằng UI test, bố cục bằng Preview và thiết bị. Thay đổi tài liệu chỉ cần rà nội dung, liên kết và tính nhất quán; không cần build lại APK.
