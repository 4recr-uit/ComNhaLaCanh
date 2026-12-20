# TODO Android · Tài khoản và đồng bộ dữ liệu

**Mục tiêu đầu tiên** là để người dùng tạo được tài khoản thật, khôi phục phiên sau khi mở lại ứng dụng và đăng xuất mà vẫn giữ dữ liệu khách. Hiện [AuthScreen](app/src/main/java/com/example/comnhalacanh/ui/auth/AuthScreen.kt) chỉ kiểm tra biểu mẫu và hiển thị bản xem trước.

[TODO backend Go](https://github.com/4recr-uit/ComNhaLaCanh_Backend/blob/feat/auth/TODO.md) mô tả các phụ thuộc BE-01 đến BE-13. Hợp đồng 7 API email đã chốt trong OpenAPI và fixture dùng chung; handler chưa mở. Mốc 1–2 đã có DTO, UI state, policy, repository và MockWebServer. Tiếp tục kiểm thử với backend ở mốc 3–4.

## P0 · Đăng ký, đăng nhập và quản lý phiên

- [x] **FE-01 · Khớp hợp đồng BE-01.** Đã có AuthApi/DTO/AuthRepository/error mapping cho register/verify-email/resend-verification/login/refresh/logout/me. Validation và fixture thống nhất với Go; xác minh xong trở về đăng nhập.
- [x] **FE-02 · Đăng ký và đăng nhập.** Đã tạo `AuthViewModel` và `VerifyEmailScreen`, nối biểu mẫu hiện có, khóa gửi lặp khi chờ, giữ tên và email khi lỗi, không lưu mật khẩu/OTP vào Bundle hay log. Đã thêm countdown theo deadline, gửi lại mã, giữ số 0 đầu và bỏ thông báo preview.
- [x] **FE-03 · Lưu phiên.** Đã thêm `KeystoreTokenStore` (AES-256-GCM trong Android Keystore, ghi nguyên tử vào `noBackupFilesDir`, loại khỏi `backup_rules.xml` và `data_extraction_rules.xml`), access token chỉ giữ trong RAM và `BearerOriginInterceptor` kiểm tra origin.
- [x] **FE-04 · Hết phiên.** `SessionManager` thực hiện single-flight refresh khi gặp 401 đồng thời, không tự retry POST/chat, đánh dấu phiên không chắc chắn khi mất response refresh, tách 401/403/mất mạng và hỗ trợ logout offline/online.
- [x] **FE-05 · Điều hướng và hồ sơ.** Tích hợp vào `AppContainer`, giữ migration `kitchen_v1` → `kitchen_v2`, tách `SharedPreferences`, `kitchen_cache` và ViewModel theo `UserStorageScope`. `AppRoot` xử lý `Restoring`/`Guest`/`Authenticated`/`SessionUnavailable`; `ProfileScreen` hiện tên, email, xác minh và đăng xuất; giữ lối vào **Khám phá trước**.
- [ ] **FE-06 · Kiểm thử cùng BE-03 đến BE-06.** Đã cập nhật `AuthScreenTest` và qua 91/91 unit test (kèm MockWebServer), build debug/release, lint 0 lỗi. Còn chờ chạy `connectedDebugAndroidTest` trên emulator thử nghiệm và kiểm thử xuyên suốt với backend Go + hộp thư thử.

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

Kết quả kiểm tra trên nhánh `feat/email-auth-android`:
- 91/91 unit test (pass=91, fail=0, skip=0); build debug/release thành công; lint 0 lỗi, 28 cảnh báo; `compileDebugAndroidTestKotlin` qua.
- Chưa chạy `connectedDebugAndroidTest` (chỉ có thiết bị thật `CPH2591`, không có emulator thử nghiệm) và chưa chạy kiểm thử xuyên suốt với backend Go thật.

Chạy `./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug`. Với thiết bị hoặc máy ảo thử nghiệm, chạy thêm `./gradlew :app:connectedDebugAndroidTest`. Trên Windows dùng `.\gradlew.bat`.
