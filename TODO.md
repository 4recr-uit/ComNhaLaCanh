# TODO Android · Tài khoản và đồng bộ dữ liệu

**Cập nhật 21/12/2026:** Sổ tay đồng bộ/offline đã commit và push lên `feat/sync` (Android `4835b41`, backend `ab5cc2f`). Quyền khách và bắt buộc đăng nhập khi dùng Bếp AI ở Android/backend được đóng gói trên `feat/access-policy`; chưa tạo PR, merge hoặc deploy trong lượt này. Xem [tiến độ và kiểm chứng](PROGRESS.md).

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

## Quyền khách · Bếp AI theo tài khoản

- [x] **FE-ACCESS-01 · Chính sách quyền.** Khách giữ Khám phá, công thức, Tủ lạnh/khẩu vị, gợi ý thường và Sổ tay/offline cục bộ. AI, đồng bộ Sổ tay và hồ sơ tài khoản yêu cầu đăng nhập.
- [x] **FE-ACCESS-02 · Nhắc đăng nhập.** Mọi lối vào AI hiện cùng hộp thoại; hủy giữ màn/món. Đăng nhập thành công quay lại món/khẩu phần; không tự gửi câu hỏi hoặc nhập dữ liệu khách. Hủy đăng nhập hủy cả ý định mở AI; ý định công khai được giữ qua phục hồi màn hình.
- [x] **FE-ACCESS-03 · API và phiên.** Lấy token đúng account ở mỗi request, không theo redirect/cache/phát lại chat; kiểm tra account/cancellation trước và sau request. Offline với phiên cache báo lỗi mạng, token bị thu hồi yêu cầu đăng nhập lại, 401 muộn không xóa phiên mới.
- [x] **FE-ACCESS-04 · Kiểm chứng cuối.** 155/155 unit và 76/76 instrumentation qua, không lỗi/bỏ qua; có API/PostgreSQL biệt lập thật. Lint 0 lỗi/30 cảnh báo, build debug/release qua. Lượt hồi quy cuối hoàn tất trong 5 phút 28 giây. Giữ các assertion form auth và ổn định thao tác submit bằng chờ bàn phím đóng. Chi tiết ở PROGRESS.
- [ ] **FE-ACCESS-05 · Phát hành phối hợp.** Android cũ không có Bearer chat sẽ nhận 401 từ backend mới. Phát hành Android hỗ trợ token và điều phối backend, nghiệm thu khách/đăng nhập/AI trên production. Không có migration mới.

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

## Sổ tay offline · Đã triển khai

- [x] **OFF-01 · Tải theo bookmark.** Khách và từng tài khoản có vùng tải riêng; tự tải khi lưu hoặc nhận bookmark từ đồng bộ. Hàng đợi khôi phục từ saved IDs và file đã ghi; tiếp tục phần ảnh còn thiếu khi mở app/có mạng. Có trạng thái tải đủ/chưa đủ, lỗi, thử lại.
- [x] **OFF-02 · Giữ đầy đủ nội dung.** Lưu nguyên liệu, bước nấu, mẹo, nguồn, dinh dưỡng, ảnh bìa và ảnh bước nấu được cung cấp. Bản tải không bị giới hạn 40 biến thể của cache xem gần đây. File ghi hoàn chỉnh mới được sử dụng; phục hồi backup nếu thay thế JSON bị ngắt.
- [x] **OFF-03 · Ảnh và cập nhật.** Kiểm tra kiểu/giới hạn 10 MiB/giải mã ảnh trên Android. Không báo sẵn sàng nếu thiếu ảnh. Cập nhật bản tải giữ manifest cũ cho tới khi ảnh mới đầy đủ; lỗi giữ bản cũ. Bỏ lưu dọn file sau khoảng Hoàn tác, không xóa nhầm vùng tài khoản khác.
- [x] **OFF-04 · Khẩu phần.** Tính từ `offlineScaling` gốc, giữ nguyên lượng chưa biết và trạng thái dinh dưỡng. Legacy/server cũ vẫn tính từ bản đã tải với cảnh báo làm tròn. Không trả nhầm biến thể khẩu phần, không chờ vô hạn, không gắn lượng cũ vào nhãn mới; đã bỏ request chi tiết trùng khi nhận khẩu phần mặc định.
- [x] **OFF-05 · Tìm trong bản tải.** Tìm tên món/nguyên liệu đã tải, không phân biệt hoa thường/dấu; danh sách tải và nội dung đọc được ngay sau khi tạo lại repository, không cần gọi server.
- [x] **OFF-06 · Mở lại tài khoản khi mất mạng.** Không refresh hoặc kiểm tra hồ sơ khi thiết bị chưa có Internet đã xác nhận; giữ tài khoản cache để xem Sổ tay nếu phiên chưa hết hạn hoàn toàn. Không cấp access token hết hạn cho API; refresh dang dở/phiên hết hạn hoàn toàn vẫn bị xóa như trước. Có unit test offline → kết nối lại → refresh một lần.
- [ ] **OFF-07 · Phát hành.** Cập nhật backend có `offlineScaling` trước để đổi khẩu phần chính xác như online; không cần migration DB mới. Chưa phát hành APK hoặc nghiệm thu production trong lượt này. Việc tải chỉ chạy khi ứng dụng đang mở.

## Lỗi cần xử lý trước khi phát hành bản tích hợp API

- [x] **Khẩu phần khi offline.** Đã sửa bằng tính từ bản tải/dữ liệu gốc; kiểm thử 2 → 4, đổi nhanh nhiều lần, nguồn trả sai khẩu phần, lượng chưa biết và dinh dưỡng thiếu. Loader kết thúc và nhãn dữ liệu đang hiển thị luôn khớp khẩu phần thực tế.
- [ ] **Khám phá.** Khi đổi truy vấn rồi gặp 503, không hiển thị kết quả và cursor cũ dưới bộ lọc mới. Hiện nút thử lại. Tách cache xem trước `pageSize=1` khỏi cache trang đầu.
- [x] **Sổ tay.** Tìm theo nguyên liệu bằng query API giới hạn trong IDs đã lưu, xử lý phân trang và hủy kết quả cũ. Lỗi mạng giữ bookmark và hiện thử lại. Có regression test cho truy vấn nguyên liệu, phản hồi cũ và offline.
- [ ] **Bếp AI.** Đối chiếu `turnId` trong phản hồi trước khi cập nhật hội thoại. Giữ test 503 → thử lại bằng mock khi máy AI tắt. Tôn trọng `Retry-After` khi gặp 429.
- [ ] **Request trùng.** Còn chia sẻ kết quả gợi ý Trang chủ/Tủ lạnh khi đầu vào giống nhau. Đã sửa request chi tiết trùng khi nhận khẩu phần mặc định và có regression test.
- [x] **Kiểm thử hồi quy sau merge.** Đã sửa chờ debounce, xóa query Sổ tay và kỳ vọng tìm kiếm theo từng từ của API. Không bỏ assertion hoặc bỏ qua test.

Kết quả kiểm tra cập nhật ngày 21/12/2026:

- Unit test đợt offline: **142/142 qua**, không lỗi/bỏ qua; lint **0 lỗi, 30 cảnh báo**. Gồm 70 trường hợp đối chiếu Go/Android trong một test và các ca ảnh, file lỗi, retry, cập nhật, Hoàn tác, khôi phục, đổi tài khoản, đối chiếu Tủ lạnh online và phiên tài khoản khi offline.
- Build debug/release đã thành công; **68/68 instrumentation qua**, không lỗi/bỏ qua trên `Recovery_Test` (API 37), gồm 4 ca offline mới và backend/PostgreSQL thật. Lượt cuối chạy lại sau bảo vệ phiên offline đã hoàn tất thành công; chi tiết ở [PROGRESS.md](PROGRESS.md).
- OpenAPI hợp lệ; **9 auth + 6 notebook + 70 offline cases** hợp lệ, fixture và auth policy khớp giữa hai repo.
- Backend đã qua `go test -race -count=1 ./...` với PostgreSQL biệt lập, vet/build và Docker E2E có Sổ tay. Không truy vấn CI/CD hoặc deploy production trong lượt này.

Chạy `./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug`. Với thiết bị hoặc máy ảo thử nghiệm, chạy thêm `./gradlew :app:connectedDebugAndroidTest`. Trên Windows dùng `.\gradlew.bat`.
