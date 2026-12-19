# TODO Android · Tài khoản và đồng bộ dữ liệu

**Mục tiêu đầu tiên** là để người dùng tạo được tài khoản thật, khôi phục phiên sau khi mở lại ứng dụng và đăng xuất mà vẫn giữ dữ liệu khách. Hiện [AuthScreen](app/src/main/java/com/example/comnhalacanh/ui/auth/AuthScreen.kt) chỉ kiểm tra biểu mẫu và hiển thị bản xem trước.

[TODO backend Go](https://github.com/4recr-uit/ComNhaLaCanh_Backend/blob/feat/auth/TODO.md) mô tả các phụ thuộc BE-01 đến BE-13. Hợp đồng 7 API email đã chốt trong OpenAPI và fixture dùng chung; handler chưa mở. Mốc 1–2 đã có DTO, UI state, policy, repository và MockWebServer. Tiếp tục kiểm thử với backend ở mốc 3–4.

## P0 · Đăng ký, đăng nhập và quản lý phiên

- [x] **FE-01 · Khớp hợp đồng BE-01.** Đã có AuthApi/DTO/AuthRepository/error mapping cho register/verify-email/resend-verification/login/refresh/logout/me. Validation và fixture thống nhất với Go; xác minh xong trở về đăng nhập.
- [ ] **FE-02 · Đăng ký và đăng nhập.** Tạo `AuthViewModel` và nối biểu mẫu hiện có. Khóa gửi lặp khi chờ, giữ tên và email khi lỗi, không lưu mật khẩu vào Bundle hay log. Chỉ chuyển màn hình sau khi server xác nhận. Bổ sung màn mã email 6 chữ số, gửi lại và countdown theo deadline.
- [ ] **FE-03 · Lưu phiên.** Dùng khóa do Android Keystore quản lý để bảo vệ thông tin phiên cần lưu. Loại dữ liệu phiên khỏi backup và tách khỏi `GuestKitchen`. Gắn Bearer cho request cần xác thực tới đúng backend.
- [ ] **FE-04 · Hết phiên.** Khi nhiều request nhận 401, chỉ làm mới phiên một lần. Chặn vòng lặp refresh và không tự động gửi lại câu chat. Khi token bị thu hồi, xóa phiên và mở đăng nhập. Khi mất mạng, giữ dữ liệu trên máy và cho phép thử lại.
- [ ] **FE-05 · Điều hướng và hồ sơ.** Tích hợp vào AppContainer hiện có, giữ migration kitchen_v1 → kitchen_v2 và tách kitchen_cache theo guest/user. Khôi phục phiên ở `AppRoot`, thay thẻ khách trong `ProfileScreen` bằng thông tin từ `/v1/me` khi đăng nhập. Thêm đăng xuất, hủy request cũ và tách cache giữa tài khoản. Giữ lối vào **Khám phá trước**.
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
- [x] **Sổ tay.** Tìm theo nguyên liệu bằng query API giới hạn trong IDs đã lưu, xử lý phân trang và hủy kết quả cũ. Lỗi mạng giữ bookmark và hiện thử lại. Có regression test cho truy vấn nguyên liệu, phản hồi cũ và offline.
- [ ] **Bếp AI.** Đối chiếu `turnId` trong phản hồi trước khi cập nhật hội thoại. Giữ test 503 → thử lại bằng mock khi máy AI tắt. Tôn trọng `Retry-After` khi gặp 429.
- [ ] **Request trùng.** Chia sẻ kết quả gợi ý của Trang chủ và Tủ lạnh khi đầu vào giống nhau. Kiểm tra lần đầu mở chi tiết không tải lại cùng công thức chỉ vì đã nhận khẩu phần mặc định.
- [x] **Kiểm thử hồi quy sau merge.** Đã sửa chờ debounce, xóa query Sổ tay và kỳ vọng tìm kiếm theo từng từ của API. Không bỏ assertion hoặc bỏ qua test.

Kết quả kiểm tra sau sửa:
- 74/74 unit test; build debug/release thành công; lint 0 lỗi, 22 cảnh báo (phiên bản dependency/tooling và resource chưa dùng).
- Lượt UI đầy đủ chạy 52 ca, còn 4 lỗi trước bản sửa cuối. Sau sửa, chạy lại toàn bộ ba lớp DiscoverScreenTest/NotebookScreenTest/RecipeDetailScreenTest: 18/18 qua. Chưa chạy lại toàn bộ 52 ca trên bản cuối.
- Đã kiểm tra API_BASE_URL ở cả debug/release: mặc định HTTPS, override Gradle property có hiệu lực và được khôi phục sau kiểm tra.

Chạy `./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug`. Với thiết bị hoặc máy ảo thử nghiệm, chạy thêm `./gradlew :app:connectedDebugAndroidTest`. Trên Windows dùng `.\gradlew.bat`.
