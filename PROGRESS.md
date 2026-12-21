# Tiến độ và ưu tiên sản phẩm

**Cập nhật: 21/12/2026.** Đã triển khai đồng bộ Sổ tay trên working tree Android/backend dựa trên `ac6c783`/`adf33b0`; dataset giữ nguyên `50c0467`. Chưa commit, deploy hoặc nghiệm thu production trong lượt này. Các kết quả bên dưới phân biệt kiểm thử local với trạng thái phát hành.

## Trạng thái hiện tại

| Hạng mục | Đã có | Còn lại |
|---|---|---|
| Tìm món từ Tủ lạnh | Thêm/sửa/xóa nguyên liệu, số người, thời gian; gợi ý Nấu ngay / Cần kiểm tra / Cần bổ sung qua API | Sửa các lỗi offline và request trùng trong TODO |
| Khám phá | Tìm kiếm, bộ lọc và cursor pagination qua API | Không giữ kết quả/cursor của truy vấn cũ khi truy vấn mới lỗi; tách cache theo kích thước trang |
| Công thức, dinh dưỡng, Sổ tay | Định lượng, dinh dưỡng, tìm trong món đã lưu; Sổ tay tài khoản đồng bộ qua API, có outbox offline và xử lý gửi lại/xung đột | Nghiệm thu lỗi khẩu phần offline riêng; deploy backend/migration 000006 để bật đồng bộ trên production |
| Khẩu vị | Lưu cục bộ; dùng trong gợi ý và Bếp AI | Chưa khôi phục từ server khi đổi thiết bị |
| Tài khoản | Email/password và Google dùng chung session; khôi phục phiên, hồ sơ, đăng xuất; vùng dữ liệu riêng cho khách/từng tài khoản | Đăng ký/đăng nhập email và Google đã được người dùng xác nhận trước đây; checklist production về restore/refresh/logout và lỗi đăng nhập vẫn mở ở FE-06 |
| Quên mật khẩu | Android App Link, API forgot/reset, hàng đợi gửi email Resend, migration 000005 và kiểm thử | Chưa xác minh lại luồng gửi thư → mở liên kết → đổi mật khẩu trên production trong lần rà soát này |
| Cập nhật ứng dụng | Android PR #11 đã merge: kiểm tra GitHub Release, xem thay đổi, tải APK, tiến độ/hủy tải và mở trình cài đặt; thay icon launcher | Chưa nghiệm thu cài nâng cấp qua hai bản release trên thiết bị trong lần rà soát này |
| Bếp AI | Đã nối API, ngữ cảnh công thức/Tủ lạnh/khẩu vị và xử lý lỗi 503 | Cần kiểm tra `reply.turnId`, thời gian chờ 429 và Qwen thật khi máy AI bật |
| Đồng bộ cá nhân | Sổ tay: API, migration 000006, receipt theo user, outbox bền, trạng thái/thử lại; các Activity cùng tài khoản chia sẻ bộ đồng bộ | Khẩu vị, Tủ lạnh và nhập dữ liệu khách chưa đồng bộ; không có worker khi app đóng |

Chi tiết công việc: [TODO Android](TODO.md), [TODO backend](https://github.com/4recr-uit/ComNhaLaCanh_Backend/blob/main/TODO.md).

## Tính năng đã triển khai: Sổ tay đồng bộ

**Sổ tay theo tài khoản đã được triển khai ở Android và Go.** Có thể thêm/bỏ lưu offline, giữ hàng đợi qua lần mở lại app và lấy danh sách từ tài khoản trên vùng lưu thiết bị khác. Bước phát hành còn lại là nâng cấp backend/migration 000006 và nghiệm thu server. Sau đó ưu tiên đồng bộ khẩu vị, rồi Tủ lạnh và nhập dữ liệu khách có xác nhận.

Mỗi ý định thêm/bỏ lưu có UUID và revision. Server áp dụng thao tác và lưu receipt trong cùng transaction. Request gửi lại trả snapshot hiện tại, không áp dụng lần nữa. Revision cũ trả 409/current; Android áp lại ý định chưa gửi theo từng món, giữ ý định mới hơn nếu người dùng sửa trong lúc chờ. Với cùng món trên hai thiết bị, ý định được server chấp nhận sau cùng quyết định trạng thái. Không dùng đồng hồ thiết bị và không ghi đè danh sách bằng snapshot cũ.

| Thứ tự | Công việc | Lý do |
|---|---|---|
| 0 | Đóng lỗi khẩu phần offline, Khám phá/cache và lỗi phản hồi Bếp AI; hoàn tất nghiệm thu tài khoản/cập nhật APK | Điều kiện phát hành để dữ liệu và trạng thái hiển thị đáng tin cậy |
| 1 | Phát hành Sổ tay đã triển khai; tiếp đến đồng bộ khẩu vị → Tủ lạnh → nhập dữ liệu khách | Hợp đồng Sổ tay đã là cơ sở cho đồng bộ, nhưng cần thiết kế xung đột riêng cho thiết lập và định lượng |
| 2 | Danh sách đi chợ từ nguyên liệu còn thiếu | Nối bước chọn món với chuẩn bị bữa ăn; tận dụng kết quả so khớp nguyên liệu đã có |
| 3 | Thực đơn nhiều ngày | Làm sau khi dữ liệu cá nhân và danh sách đi chợ ổn định; cần xử lý nhiều món/khẩu phần cùng lúc |
| Theo điều kiện | Hoàn thiện Bếp AI với Qwen thật | Cần máy AI hoạt động; tiếp tục kiểm thử hợp đồng/lỗi bằng mock trong lúc chờ |

### Phạm vi bản đầu: Sổ tay đồng bộ

1. **Hợp đồng đã chốt.** `GET/POST /v1/me/favorites`; snapshot đầy đủ và revision, thao tác xóa bằng `saved=false`. Client thay snapshot rồi overlay outbox nên không cần tombstone/cursor riêng. OpenAPI và 6 fixture dùng chung đã được kiểm tra cả Go/Android.
2. **Backend đã triển khai.** Migration `000006_notebook_sync`, lưu theo user của session và khóa ghi theo user. Tối đa 5000 món đang lưu, giữ cả ID không còn trong catalog. Receipt được giữ suốt vòng đời tài khoản và phải nằm trong backup cùng Sổ tay.
3. **Android đã triển khai.** Snapshot/outbox là nguồn chính, `kitchen_v2` là bản chiếu UI. Ghi bền UUID/body trước khi gửi và snapshot/acknowledgement trước khi bỏ thao tác chờ. Sổ tay local cũ của chính tài khoản được đưa vào outbox ở lần khởi tạo đầu tiên.
4. **Vòng đời đã xử lý.** Chỉ xin token cho đúng account; kiểm tra account/cancellation trước và sau request. Các Activity cùng account dùng chung container/outbox và chuyển quyền đồng bộ khi Activity cũ dừng. Guest tiếp tục lưu riêng.
5. **Trải nghiệm đã có.** Trạng thái đồng bộ, số thay đổi chờ, lỗi/thử lại; đồng bộ khi vào foreground, sau chỉnh sửa và polling 30 giây. Lỗi dùng backoff, `Retry-After` được giữ qua lần mở lại app. Bản này không đồng bộ khi app đóng.

**Các tình huống đã có kiểm thử:**

- Lưu/bỏ lưu trên thiết bị A; thiết bị B đăng nhập cùng tài khoản nhận được trạng thái sau khi đồng bộ.
- Thêm và bỏ lưu khi offline, đóng/mở lại app, có mạng trở lại: thao tác được giữ và gửi đúng một lần về mặt kết quả.
- Server đã ghi nhưng response bị mất: thử lại không tạo bản ghi trùng hoặc phục hồi bookmark đã xóa.
- Hai thiết bị sửa cùng một món: thực hiện đúng quy tắc xung đột đã chốt, không âm thầm ghi đè snapshot cũ.
- Logout hoặc chuyển A → B trong lúc request đang chạy: dữ liệu/hàng đợi của A không xuất hiện ở B hoặc khách.
- Lỗi mạng/server không xóa danh sách đã lưu; công thức đã xóa khỏi catalog không bị hiểu nhầm là người dùng đã bỏ lưu.
- Guest vẫn dùng được luồng hiện có và giữ Sổ tay riêng; không chuyển dữ liệu khách trong bản đầu này.

Kiểm thử Android E2E dùng hai vùng lưu thiết bị độc lập và hai tài khoản trên cùng máy ảo, gọi Go/PostgreSQL local thật. Offline và mất response sau commit được mô phỏng ở lớp mạng; khôi phục bằng cách tạo lại storage/repository từ dữ liệu bền. Đồng thời có test Go cho request cạnh tranh thật và test coroutine cho response muộn khi đổi tài khoản.

### Các bước tiếp theo trong cùng tính năng

- **Khẩu vị:** đồng bộ thiết lập và nguyên liệu cần tránh; giữ chỉnh sửa offline, báo xung đột theo hợp đồng thay vì tự ghi đè bằng snapshot cũ.
- **Tủ lạnh:** giữ ID nguyên liệu, đơn vị, trạng thái và phân biệt lượng chưa biết với số 0. Thử lại không cộng đôi lượng; có thao tác xóa và kiểm thử hai thiết bị.
- **Nhập dữ liệu khách FE-10/BE-11:** xem trước Sổ tay, khẩu vị, Tủ lạnh sẽ nhập; cho bỏ qua. Chỉ gửi khi người dùng xác nhận, giữ dữ liệu gốc và các mục chưa được server xác nhận để tiếp tục khi lỗi mạng.

## Nội dung món ăn cần cải thiện cùng lộ trình

Backend có `data/seed.json` gồm **9 công thức, 23 nguyên liệu**; đây là số trong file seed của repo, chưa phải số bản ghi production. Dataset có pipeline chuẩn hóa/kiểm định riêng, nhưng chưa thấy luồng chuyển dữ liệu đó vào catalog hiện tại được nghiệm thu.

Trước khi mở rộng số món, cần đối chiếu schema và ánh xạ ID nguyên liệu/công thức, đơn vị, khẩu phần, dữ liệu thiếu, nguồn và quyền sử dụng nội dung. Nhập thử tập nhỏ vào DB thử nghiệm; kiểm tra tìm kiếm, gợi ý, định lượng và nhập lại không nhân đôi. Không thay seed hoặc nhập thẳng toàn bộ dataset vào production trong bước cập nhật tiến độ.

## Kết quả kiểm chứng bản đồng bộ

- Android: **116/116 unit test qua**, lint **0 lỗi, 30 cảnh báo**; build debug, release và APK instrumentation thành công. D8 đã cảnh báo tương thích Kotlin metadata trong lượt build release đầu; build cuối vẫn thành công, chưa nâng phiên bản tooling trong phạm vi này.
- Instrumentation bản cuối: **64/64 qua**, không lỗi/không bỏ qua, trên `Recovery_Test` (API 37), chọn bằng `ANDROID_SERIAL=emulator-5556`. Bao gồm 4 ca Sổ tay mới và luồng Android → Go → PostgreSQL thật qua `adb reverse`/`127.0.0.1:18081`; lệnh Gradle hoàn tất thành công trong 4 phút 50 giây.
- Backend: `go test -race -count=1 ./...`, `go vet ./...`, `go build ./cmd/...` qua. `TEST_DATABASE_URL` trỏ đến PostgreSQL 16 Docker biệt lập, các test DB/migration không bị bỏ qua.
- Docker E2E PowerShell qua với image mới: migration 1–6 và chạy lại idempotent, import, API nấu ăn/chat, auth và Sổ tay qua hai phiên, gửi lại sau bỏ lưu, restart/cleanup. Script Linux tương ứng đã được thêm ca Sổ tay và kiểm tra cú pháp shell.
- OpenAPI hợp lệ; **9 auth + 6 notebook examples** hợp lệ và các fixture Android/backend khớp qua `scripts/validate_auth_contract.py --android ../ComNhaLaCanh`.
- Lượt instrumentation đầu có 62/63 qua; ca backend thật không kết nối được qua `10.0.2.2`. Sau khi chuyển sang `adb reverse`/`127.0.0.1` và bổ sung ca vòng đời Activity, lượt cuối 64/64 đã qua. Máy ảo Pixel còn lại từ chối cài debug do versionCode cao hơn; không xóa dữ liệu máy đó.
- Chưa truy vấn CI/CD hoặc deploy production. Phải deploy backend và migration 000006 trước khi phát hành Android; các lỗi phát hành và nghiệm thu auth/APK cũ trong TODO vẫn mở.
