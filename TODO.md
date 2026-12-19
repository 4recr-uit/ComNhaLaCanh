# TODO Android · Tài khoản và đồng bộ dữ liệu

**Mục tiêu đầu tiên** là để người dùng tạo được tài khoản thật, khôi phục phiên sau khi mở lại ứng dụng và đăng xuất mà vẫn giữ dữ liệu khách. Hiện [AuthScreen](app/src/main/java/com/example/comnhalacanh/ui/auth/AuthScreen.kt) chỉ kiểm tra biểu mẫu và hiển thị bản xem trước.

[TODO backend Go](https://github.com/4recr-uit/ComNhaLaCanh_Backend/blob/docs/authentication-todo/TODO.md) mô tả các phụ thuộc BE-01 đến BE-13. Các API tài khoản đang ở giai đoạn đề xuất. Dùng MockWebServer trong lúc chờ hợp đồng và kiểm tra lại với backend thử nghiệm trước khi đánh dấu hoàn thành.

## P0 · Đăng ký, đăng nhập và quản lý phiên

- [ ] **FE-01 · Khớp hợp đồng BE-01.** Khai báo `AuthApi`, DTO và `AuthRepository` cho `POST /v1/auth/register`, `POST /v1/auth/login`, `POST /v1/auth/refresh`, `POST /v1/auth/logout` và `GET /v1/me`. Ánh xạ lỗi theo trường, thông tin đăng nhập sai, email trùng và phiên hết hạn.
- [ ] **FE-02 · Đăng ký và đăng nhập.** Tạo `AuthViewModel` và nối biểu mẫu hiện có. Khóa gửi lặp khi chờ, giữ tên và email khi lỗi, không lưu mật khẩu vào Bundle hay log. Chỉ chuyển màn hình sau khi server xác nhận. Xử lý đúng yêu cầu xác minh email nếu BE-01 chọn luồng này.
- [ ] **FE-03 · Lưu phiên.** Dùng khóa do Android Keystore quản lý để bảo vệ thông tin phiên cần lưu. Loại dữ liệu phiên khỏi backup và tách khỏi `GuestKitchen`. Gắn Bearer cho request cần xác thực tới đúng backend.
- [ ] **FE-04 · Hết phiên.** Khi nhiều request nhận 401, chỉ làm mới phiên một lần. Chặn vòng lặp refresh và không tự động gửi lại câu chat. Khi token bị thu hồi, xóa phiên và mở đăng nhập. Khi mất mạng, giữ dữ liệu trên máy và cho phép thử lại.
- [ ] **FE-05 · Điều hướng và hồ sơ.** Khôi phục phiên ở `AppRoot`, thay thẻ khách trong `ProfileScreen` bằng thông tin từ `/v1/me` khi đăng nhập. Thêm đăng xuất, hủy request cũ và tách cache giữa tài khoản. Giữ lối vào **Khám phá trước**.
- [ ] **FE-06 · Kiểm thử cùng BE-03 đến BE-06.** Cập nhật các test hiện đang mong đợi thông báo xem trước. Thử đăng ký, email trùng, sai mật khẩu, mở lại app, refresh đồng thời, mất mạng, đăng xuất và chuyển A → B. Xác nhận B không thấy tủ lạnh, hội thoại hay Sổ tay của A.

**Nghiệm thu P0** — Trên Android, tạo tài khoản thử nghiệm → xem hồ sơ → mở lại app → đăng xuất → đăng nhập lại. Khách vẫn tìm món được và dữ liệu khách không tự nhập vào tài khoản.

## P1 · Khôi phục tài khoản và đăng nhập Google

- [ ] **FE-07 · Khôi phục mật khẩu cùng BE-07.** Nối màn hình quên mật khẩu, hiển thị thông báo chung, mở liên kết đặt lại và xử lý mã hết hạn hoặc đã dùng. Kiểm tra đăng nhập lại bằng mật khẩu mới.
- [ ] **FE-08 · Google cùng BE-08.** Dùng Credential Manager, gửi ID token tới backend và xử lý hủy, lỗi xác minh hoặc yêu cầu liên kết tài khoản. Chỉ lưu phiên do backend cấp.

## P2 · Đồng bộ dữ liệu cá nhân

- [ ] **FE-09 · Phân tách dữ liệu.** Giữ đường nâng cấp `kitchen_v1` → `kitchen_v2`. Tách vùng lưu theo ID người dùng và chế độ khách. Chốt quy tắc xử lý xung đột theo BE-09.
- [ ] **FE-10 · Chuyển dữ liệu khách.** Cho xem trước tủ lạnh, Sổ tay và khẩu vị sẽ nhập, cho phép bỏ qua. Chỉ gửi sau khi người dùng đồng ý. Giữ dữ liệu gốc khi mất mạng hoặc server chưa xác nhận.
- [ ] **FE-11 · Đồng bộ cùng BE-10 và BE-11.** Theo dõi thay đổi chờ gửi, cập nhật đúng tài khoản sau khi có mạng và xử lý xung đột từ thiết bị thứ hai. Thử gửi lại sau gián đoạn và kiểm tra không cộng đôi nguyên liệu hay nhân đôi món đã lưu.

## Lỗi cần xử lý trước khi phát hành bản tích hợp API

- [ ] **Khẩu phần khi offline.** Cache chỉ có 2 phần, đổi sang 4 phần rồi kiểm tra app dừng tải, báo thiếu dữ liệu và không gắn nhãn 4 phần cho định lượng 2 phần.
- [ ] **Khám phá.** Khi đổi truy vấn rồi gặp 503, không hiển thị kết quả và cursor cũ dưới bộ lọc mới. Hiện nút thử lại. Tách cache xem trước `pageSize=1` khỏi cache trang đầu.
- [ ] **Sổ tay.** Hỗ trợ tìm món đã lưu theo nguyên liệu. Với thịt kho trứng và canh rau ngót đã lưu, tìm `nuoc dua` phải trả về đúng món thịt kho.
- [ ] **Bếp AI.** Đối chiếu `turnId` trong phản hồi trước khi cập nhật hội thoại. Giữ test 503 → thử lại bằng mock khi máy AI tắt. Tôn trọng `Retry-After` khi gặp 429.
- [ ] **Request trùng.** Chia sẻ kết quả gợi ý của Trang chủ và Tủ lạnh khi đầu vào giống nhau. Kiểm tra lần đầu mở chi tiết không tải lại cùng công thức chỉ vì đã nhận khẩu phần mặc định.
- [ ] **Kiểm thử giao diện.** Chạy lại 5 ca chưa qua ở bảng dưới. Phân biệt lỗi nghiệp vụ với việc test chưa đợi kết quả sau debounce. Giữ các kiểm tra nội dung mong đợi.

| Lớp kiểm thử | Ca cần xác minh |
|---|---|
| `DiscoverScreenTest` | `sheetOnlyAppliesConfirmedDraftAndResetCanBeCancelled` |
| `DiscoverScreenTest` | `searchesFullIngredientsAndClearingQueryKeepsCategory` |
| `FridgeScreenTest` | `addEditDeleteAndSuggestWithTimeFilter` |
| `NotebookScreenTest` | `searchOnlyMatchesSavedRecipesAndClearDoesNotRemoveBookmarks` |
| `RecipeDetailScreenTest` | `discoveryOpensMatchingRecipeAndSystemBackKeepsQuery` |

Chạy `./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug`. Với thiết bị hoặc máy ảo thử nghiệm, chạy thêm `./gradlew :app:connectedDebugAndroidTest`. Trên Windows dùng `.\gradlew.bat`.
