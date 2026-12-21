# TODO Android · Tài khoản và đồng bộ dữ liệu

**Cập nhật 21/12/2026:** đã triển khai đồng bộ Sổ tay ở Android và backend trên working tree dựa trên `ac6c783`/`adf33b0`. Xem [tiến độ tổng thể và kiểm chứng](PROGRESS.md). Bước tiếp theo sau nghiệm thu/phát hành Sổ tay: **đồng bộ khẩu vị → Tủ lạnh → nhập dữ liệu khách có xác nhận**. Các lỗi phát hành bên dưới vẫn được giữ riêng.

**Mục tiêu đầu tiên** là để người dùng đăng ký/đăng nhập bằng email hoặc Google, khôi phục phiên sau khi mở lại ứng dụng và đăng xuất mà vẫn giữ dữ liệu khách. Backend cùng migration 000004 đã được deploy; người dùng đã xác nhận đăng ký/đăng nhập email và đăng nhập Google thành công trên Android.

[TODO backend Go](https://github.com/4recr-uit/ComNhaLaCanh_Backend/blob/main/TODO.md) mô tả các phụ thuộc BE-01 đến BE-13. Hợp đồng email/password và Google được kiểm tra từ OpenAPI/fixture dùng chung. Backend đã có handler email và session chung; Android đã nối form email vào session manager.

## P0 · Đăng ký, đăng nhập và quản lý phiên

- [x] **FE-01 · Khớp hợp đồng BE-01.** `AuthApi`/DTO/repository/error mapping khớp với register/login/refresh/logout/me và Google challenge/login. Email/password tạo tài khoản chưa xác minh email; không còn API OTP hoặc xác nhận email trong luồng này.
- [x] **FE-02 · Đăng ký và đăng nhập.** Form có họ tên, email, mật khẩu và xác nhận mật khẩu khi đăng ký; form login dùng email/mật khẩu. Có validation và khóa thao tác khi gửi; mật khẩu giữ trong memory state để thử lại sau lỗi, không nằm trong `rememberSaveable`/Bundle. Chỉ mở app đã xác thực khi server trả session thành công.
- [x] **FE-03 · Lưu phiên.** `SecureSessionStore` mã hóa phiên bằng Android Keystore, ghi tệp nguyên tử trong `noBackupFilesDir`. Một `SessionManager` ở phạm vi process được mọi Activity dùng chung; dùng access token cho `/v1/me` và API được bảo vệ.
- [x] **FE-04 · Hết phiên.** Mutex tuần tự hóa refresh/logout; `429` trước rotation giữ refresh token cũ, lưu deadline từ `Retry-After` và chờ trước lần thử tiếp theo. Mất response hoặc process chết giữa rotation vẫn không phát lại token cũ. Lỗi mạng khi kiểm tra `/v1/me` giữ phiên đã cache; logout xóa phiên local trước lời gọi server.
- [x] **FE-05 · Điều hướng và hồ sơ.** `AppRoot` khôi phục phiên, hiển thị hồ sơ `/v1/me`, đăng xuất và tạo container riêng cho guest/từng user. ViewModels bị hủy khi đổi tài khoản; dữ liệu local khách và tài khoản không trộn lẫn. Giữ migration `kitchen_v1` → `kitchen_v2` và lối vào **Khám phá trước**.
- [ ] **FE-06 · Kiểm thử tích hợp với BE-03 đến BE-06.** CI Android/backend, Docker E2E và migration 000004 đã được ghi nhận qua ở đợt trước. Báo cáo instrumentation local ngày 21/12 có 60/60 qua, trước commit cập nhật APK. Người dùng xác nhận đăng ký/đăng nhập email và đăng nhập Google thành công trên Android production. Còn xác nhận khôi phục phiên sau khi mở lại app, refresh/logout thu hồi phiên và các lỗi email trùng/sai mật khẩu trên server.

**Nghiệm thu P0** — Trên Android, tạo tài khoản thử nghiệm → xem hồ sơ → mở lại app → đăng xuất → đăng nhập lại. Khách vẫn tìm món được và dữ liệu khách không tự nhập vào tài khoản.

**Triển khai 20/12/2026:** Android PR #10 và Backend PR #5 đã merge vào `main`; Android CI và Backend CD đều thành công. Server trả health/readiness 200; Google challenge trả 200 với nonce hợp lệ và `no-store`.

## P1 · Khôi phục tài khoản và hoàn thiện provider

- [x] **FE-07 · Khôi phục mật khẩu cùng BE-07.** Android nối API quên mật khẩu và đặt mật khẩu, xử lý liên kết dùng một lần/hết hạn, giữ token khi Activity tạo lại và không đăng xuất nhầm phiên tài khoản khác. E2E local xác nhận đổi mật khẩu, link dùng lại bị từ chối, phiên cũ bị thu hồi và mật khẩu mới đăng nhập được. Release CI kiểm tra chứng thư APK khớp `assetlinks.json` của `hdatuan.dev`.
- [x] **FE-08 · Google cùng BE-08.** Credential Manager nhận nonce từ backend, gửi ID token cùng challenge để Go xác minh. Android chỉ lưu session do backend cấp; đăng nhập Google dùng chung refresh/logout với email/password.

## P2 · Đồng bộ dữ liệu cá nhân

- [ ] **FE-09 · Phân tách dữ liệu.** Đã tách vùng lưu theo user/khách, giữ migration `kitchen_v1` → `kitchen_v2`, chốt hợp đồng UUID/revision/xóa/xung đột cho Sổ tay. Còn hợp đồng khẩu vị và Tủ lạnh theo BE-09.
- [ ] **FE-10 · Chuyển dữ liệu khách.** Cho xem trước tủ lạnh, Sổ tay và khẩu vị sẽ nhập, cho phép bỏ qua. Chỉ gửi sau khi người dùng đồng ý. Giữ dữ liệu gốc khi mất mạng hoặc server chưa xác nhận.
- [ ] **FE-11 · Đồng bộ cùng BE-10 và BE-11.** Theo dõi thay đổi chờ gửi, cập nhật đúng tài khoản sau khi có mạng và xử lý xung đột từ thiết bị thứ hai. Thử gửi lại sau gián đoạn và kiểm tra không cộng đôi nguyên liệu hay nhân đôi món đã lưu.

**Sổ tay đã triển khai:** `GET/POST /v1/me/favorites`, outbox bền theo tài khoản, lưu request UUID/body trước khi gửi và chỉ bỏ sau khi ghi bền acknowledgement. Xung đột nhận snapshot mới rồi áp lại ý định theo từng món; receipt cũ không làm sống lại món đã bỏ lưu. Khôi phục dữ liệu Sổ tay tài khoản đã lưu local vào outbox lần đầu; không nhập dữ liệu khách. Chi tiết ở [PROGRESS.md](PROGRESS.md).

- [x] **FE-NB-01 · Lưu và gửi bền.** Snapshot/outbox làm nguồn dữ liệu chính, giữ nguyên request đã chuẩn bị qua process recreation và lỗi lưu acknowledgement; `kitchen_v2` là bản chiếu cho giao diện.
- [x] **FE-NB-02 · Đồng bộ an toàn theo tài khoản.** Token chỉ cấp cho đúng account; kiểm tra account/cancellation trước và sau request. Các Activity cùng account dùng chung container/outbox, lần lượt giữ quyền đồng bộ.
- [x] **FE-NB-03 · Trải nghiệm.** Trạng thái đang đồng bộ/chờ/lỗi/đã đồng bộ, số thao tác chờ và thử lại. Đồng bộ khi foreground, sau chỉnh sửa, polling 30 giây; backoff và deadline `Retry-After` bền. Không đồng bộ khi app đóng trong bản này.
- [ ] **FE-NB-04 · Phát hành production.** Nâng cấp backend/migration 000006 trước, kiểm tra tài khoản thử nghiệm trên server rồi mới phát hành Android. Chưa deploy trong lượt triển khai này.

## Cập nhật ứng dụng · Đã merge, chờ nghiệm thu nâng cấp

- [x] **UPD-01 · Cập nhật qua GitHub Release.** PR #11 đã merge ngày 21/12/2026: kiểm tra tự động/thủ công, thông tin phiên bản và thay đổi, tải APK với tiến độ/hủy, kiểm tra gói tải và chuyển sang trình cài đặt Android. Có unit test parser/client/ViewModel. Đã thay icon launcher.
- [ ] **UPD-02 · Nghiệm thu trên thiết bị.** Cài bản cũ → nhận bản mới → tải/hủy/thử lại → cấp quyền cài đặt nếu cần → nâng cấp bằng APK cùng chứng thư. Xác nhận phiên đăng nhập, Tủ lạnh, Sổ tay và khẩu vị vẫn còn sau nâng cấp; kiểm tra lỗi mạng và khi đang ở bản mới nhất. Chưa chạy ca này trong lần rà soát tiến độ.

## Lỗi cần xử lý trước khi phát hành bản tích hợp API

- [ ] **Khẩu phần khi offline.** Cache chỉ có 2 phần, đổi sang 4 phần rồi kiểm tra app dừng tải, báo thiếu dữ liệu và không gắn nhãn 4 phần cho định lượng 2 phần.
- [ ] **Khám phá.** Khi đổi truy vấn rồi gặp 503, không hiển thị kết quả và cursor cũ dưới bộ lọc mới. Hiện nút thử lại. Tách cache xem trước `pageSize=1` khỏi cache trang đầu.
- [x] **Sổ tay.** Tìm theo nguyên liệu bằng query API giới hạn trong IDs đã lưu, xử lý phân trang và hủy kết quả cũ. Lỗi mạng giữ bookmark và hiện thử lại. Có regression test cho truy vấn nguyên liệu, phản hồi cũ và offline.
- [ ] **Bếp AI.** Đối chiếu `turnId` trong phản hồi trước khi cập nhật hội thoại. Giữ test 503 → thử lại bằng mock khi máy AI tắt. Tôn trọng `Retry-After` khi gặp 429.
- [ ] **Request trùng.** Chia sẻ kết quả gợi ý của Trang chủ và Tủ lạnh khi đầu vào giống nhau. Kiểm tra lần đầu mở chi tiết không tải lại cùng công thức chỉ vì đã nhận khẩu phần mặc định.
- [x] **Kiểm thử hồi quy sau merge.** Đã sửa chờ debounce, xóa query Sổ tay và kỳ vọng tìm kiếm theo từng từ của API. Không bỏ assertion hoặc bỏ qua test.

Kết quả kiểm tra cập nhật ngày 21/12/2026:

- Unit test trên working tree mới: **116/116 qua**, không lỗi/bỏ qua; lint **0 lỗi, 30 cảnh báo**. Có kiểm thử mất response, hai thiết bị, ý định mới khi request cũ đang chờ, lỗi lưu bền, đổi tài khoản, nhiều Activity và `Retry-After`.
- Build debug, release và APK instrumentation đã thành công. Instrumentation bản cuối **64/64 qua**, không lỗi/bỏ qua trên `Recovery_Test` (API 37), gồm HTTP/PostgreSQL thật qua `adb reverse`; chi tiết ở [PROGRESS.md](PROGRESS.md).
- OpenAPI hợp lệ, **9 auth + 6 notebook examples** hợp lệ; fixture auth, notebook và auth policy khớp giữa hai repo.
- Backend đã qua `go test -race -count=1 ./...` với PostgreSQL biệt lập, vet/build và Docker E2E có Sổ tay. Không truy vấn CI/CD hoặc deploy production trong lượt này.

Chạy `./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug`. Với thiết bị hoặc máy ảo thử nghiệm, chạy thêm `./gradlew :app:connectedDebugAndroidTest`. Trên Windows dùng `.\gradlew.bat`.
