# Tiến độ và ưu tiên sản phẩm

**Cập nhật: 21/12/2026.** Sổ tay đồng bộ và offline đã commit/push lên `feat/sync`: Android đến `4835b41`, backend đến `ab5cc2f`. Quyền khách và Bếp AI theo tài khoản được đóng gói trên `feat/access-policy` ở cả hai repo; chưa tạo PR, merge hoặc deploy cho đợt quyền khách. Dataset giữ nguyên. Kết quả local được phân biệt với trạng thái phát hành production.

## Trạng thái hiện tại

| Hạng mục | Đã có | Còn lại |
|---|---|---|
| Tìm món từ Tủ lạnh | Thêm/sửa/xóa nguyên liệu, số người, thời gian; gợi ý Nấu ngay / Cần kiểm tra / Cần bổ sung qua API | Sửa các lỗi offline và request trùng trong TODO |
| Khám phá | Tìm kiếm, bộ lọc và cursor pagination qua API | Không giữ kết quả/cursor của truy vấn cũ khi truy vấn mới lỗi; tách cache theo kích thước trang |
| Công thức, dinh dưỡng, Sổ tay | Đồng bộ bookmark; tự tải đầy đủ công thức/ảnh, tìm nội dung đã tải và đổi khẩu phần offline, giữ lượng chưa biết và trạng thái dinh dưỡng | Phát hành backend có metadata `offlineScaling` và Android mới; chế độ đồng bộ vẫn cần migration 000006 nếu server chưa có |
| Khẩu vị | Lưu cục bộ; dùng trong gợi ý và Bếp AI | Chưa khôi phục từ server khi đổi thiết bị |
| Tài khoản | Email/password và Google dùng chung session; khôi phục phiên, hồ sơ, đăng xuất; vùng dữ liệu riêng cho khách/từng tài khoản | Đăng ký/đăng nhập email và Google đã được người dùng xác nhận trước đây; checklist production về restore/refresh/logout và lỗi đăng nhập vẫn mở ở FE-06 |
| Quên mật khẩu | Android App Link, API forgot/reset, hàng đợi gửi email Resend, migration 000005 và kiểm thử | Chưa xác minh lại luồng gửi thư → mở liên kết → đổi mật khẩu trên production trong lần rà soát này |
| Cập nhật ứng dụng | Android PR #11 đã merge: kiểm tra GitHub Release, xem thay đổi, tải APK, tiến độ/hủy tải và mở trình cài đặt; thay icon launcher | Chưa nghiệm thu cài nâng cấp qua hai bản release trên thiết bị trong lần rà soát này |
| Bếp AI | Yêu cầu đăng nhập ở UI/repository/backend; giữ ngữ cảnh món/khẩu phần qua đăng nhập, không tự gửi câu hỏi; xử lý phiên và lỗi 503 | Phát hành phối hợp Android/backend; còn `reply.turnId`, thời gian chờ chat 429 và Qwen thật khi máy AI bật |
| Đồng bộ cá nhân | Sổ tay: API, migration 000006, receipt theo user, outbox bền, trạng thái/thử lại; các Activity cùng tài khoản chia sẻ bộ đồng bộ | Khẩu vị, Tủ lạnh và nhập dữ liệu khách chưa đồng bộ; không có worker khi app đóng |

Chi tiết công việc: [TODO Android](TODO.md), [TODO backend](https://github.com/4recr-uit/ComNhaLaCanh_Backend/blob/main/TODO.md).

## Tính năng đã triển khai: Sổ tay đồng bộ

**Sổ tay theo tài khoản đã được triển khai ở Android và Go.** Có thể thêm/bỏ lưu offline, giữ hàng đợi qua lần mở lại app và lấy danh sách từ tài khoản trên vùng lưu thiết bị khác. Bước phát hành còn lại là nâng cấp backend/migration 000006 và nghiệm thu server. Quyền khách/Bếp AI là đợt bổ sung hiện tại; sau phát hành ưu tiên đồng bộ khẩu vị, rồi Tủ lạnh và nhập dữ liệu khách có xác nhận.

Mỗi ý định thêm/bỏ lưu có UUID và revision. Server áp dụng thao tác và lưu receipt trong cùng transaction. Request gửi lại trả snapshot hiện tại, không áp dụng lần nữa. Revision cũ trả 409/current; Android áp lại ý định chưa gửi theo từng món, giữ ý định mới hơn nếu người dùng sửa trong lúc chờ. Với cùng món trên hai thiết bị, ý định được server chấp nhận sau cùng quyết định trạng thái. Không dùng đồng hồ thiết bị và không ghi đè danh sách bằng snapshot cũ.

| Thứ tự | Công việc | Lý do |
|---|---|---|
| 0 | Nghiệm thu và phát hành quyền khách/Bếp AI; còn Khám phá/cache và lỗi phản hồi AI, nghiệm thu tài khoản/cập nhật APK | Chốt quyền sử dụng trước khi mở rộng đồng bộ; giữ dữ liệu và trạng thái hiển thị đáng tin cậy |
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

## Đợt hoàn thiện Sổ tay offline

- **Tải tự động:** theo saved IDs của khách/từng tài khoản, gồm cả ID nhận từ đồng bộ. Tải toàn bộ nguyên liệu, hướng dẫn, mẹo, nguồn, trạng thái/dữ liệu dinh dưỡng, ảnh bìa và ảnh bước nấu được API cung cấp. Hàng đợi được khôi phục từ bookmark và file bền khi mở lại app.
- **Bản tải được bảo vệ:** nằm trong `notebook_offline` của đúng vùng cache tài khoản/khách; không bị dọn theo giới hạn 40 biến thể chi tiết hoặc 300 summary của cache xem gần đây. Danh sách Sổ tay đọc summary từ bản tải nên không phụ thuộc cache summary còn tồn tại.
- **Hoàn tất có kiểm chứng:** chỉ báo sẵn sàng khi nội dung hợp lệ và mọi ảnh có thể giải mã trên thiết bị. Ảnh tối đa 10 MiB; ảnh hỏng, không hỗ trợ, thiếu ảnh hoặc hết dung lượng giữ trạng thái chưa đầy đủ. Nội dung văn bản đã tải vẫn giữ để đọc và thử lại phần thiếu.
- **Khẩu phần offline:** sửa nhánh trả nhầm cache khẩu phần khác gây chờ vô hạn. Android tính từ `offlineScaling` nguyên bản, không cộng dồn từ kết quả đã làm tròn. Giữ lượng chưa biết và trạng thái `complete`/`partial`/`insufficient_data`; dữ liệu cũ thiếu basis có cảnh báo sai số do làm tròn. Nhãn phần dữ liệu đang hiển thị tách khỏi số phần người dùng đang yêu cầu.
- **Tìm kiếm:** khi các món có bản tải, tìm trực tiếp theo tên món/summary/tên nguyên liệu, không phân biệt dấu và hoa thường, không gọi server. Các tên/alias không nằm trong nội dung đã tải không được bổ sung bằng suy đoán.
- **Lỗi mạng và vòng đời:** dừng batch sau lỗi mạng chung, thử lại định kỳ và luân phiên để một nguồn lỗi không chặn món khác; tôn trọng `Retry-After` dạng giây trong phiên tải. Hủy theo vòng đời/tài khoản và kiểm tra bookmark trước khi ghi kết quả muộn. Không có worker tải khi app đóng.
- **Khôi phục tài khoản offline:** giữ tài khoản cache khi access token hết hạn nhưng phiên chưa hết hạn hoàn toàn và chưa có Internet đã xác nhận. Không gửi refresh lúc offline, không trả access token đã hết hạn cho API; nối lại mạng mới refresh. Phiên hết hạn hoàn toàn hoặc refresh dang dở vẫn bị xử lý như cũ. Android thêm quyền thông thường `ACCESS_NETWORK_STATE`, không có hộp thoại xin quyền.
- **Cập nhật an toàn:** nút Cập nhật bản tải offline lấy công thức mới. Với món đã tải đủ, giữ manifest cũ cho tới khi toàn bộ ảnh mới được ghi xong; lỗi giữ bản cũ dùng được. Bỏ lưu dọn file sau khoảng Hoàn tác, giữ vùng tải tài khoản khác.
- **Backend:** GET recipe thêm metadata tùy chọn `offlineScaling` (version, baseServings, lượng gốc theo ID dòng và dinh dưỡng một phần chưa làm tròn). Chuẩn hóa phép tính dinh dưỡng từ cùng một basis trước khi nhân khẩu phần và làm tròn đầu ra. Không thêm migration, không thay hợp đồng đồng bộ bookmark.

**Giới hạn còn lại:** phải chờ nhãn sẵn sàng trước khi trông cậy vào toàn bộ ảnh offline. Dữ liệu đã tải là snapshot, dùng nút cập nhật khi muốn bản mới. Gợi ý món mới và Bếp AI vẫn cần server. Đợt này không triển khai đồng bộ khẩu vị, Tủ lạnh hoặc nhập dữ liệu khách.

## Nội dung món ăn cần cải thiện cùng lộ trình

Backend có `data/seed.json` gồm **9 công thức, 23 nguyên liệu**; đây là số trong file seed của repo, chưa phải số bản ghi production. Dataset có pipeline chuẩn hóa/kiểm định riêng, nhưng chưa thấy luồng chuyển dữ liệu đó vào catalog hiện tại được nghiệm thu.

Trước khi mở rộng số món, cần đối chiếu schema và ánh xạ ID nguyên liệu/công thức, đơn vị, khẩu phần, dữ liệu thiếu, nguồn và quyền sử dụng nội dung. Nhập thử tập nhỏ vào DB thử nghiệm; kiểm tra tìm kiếm, gợi ý, định lượng và nhập lại không nhân đôi. Không thay seed hoặc nhập thẳng toàn bộ dataset vào production trong bước cập nhật tiến độ.

## Kết quả kiểm chứng đợt offline

- Android: **142/142 unit test qua**, không lỗi/bỏ qua; lint **0 lỗi, 30 cảnh báo**; build debug/release thành công. Có test đối chiếu 70 trường hợp, cache bị dọn, ảnh/file lỗi, khôi phục backup, lỗi ghi, Hoàn tác, retry/fairness, cập nhật bị ngắt, đổi tài khoản, giữ đối chiếu Tủ lạnh online và khôi phục phiên khi offline.
- Instrumentation bản cuối: **68/68 qua**, không lỗi/bỏ qua, trên `Recovery_Test` (API 37). Gồm 4 ca offline mới: Go thật → tạo lại storage → tính khẩu phần không server; tải/giải mã ảnh thật → tắt HTTP server → tìm nguyên liệu và xem/đổi phần; ảnh hỏng; nhãn dữ liệu khi đang đổi phần. Lượt cuối sau bảo vệ phiên offline hoàn tất thành công trong 5 phút 29 giây, dùng `adb reverse`/`127.0.0.1:18081`.
- Backend: `go test -race -count=1 ./...`, `go vet ./...`, `go build ./cmd/...` qua. `TEST_DATABASE_URL` trỏ đến PostgreSQL 16 Docker biệt lập, các test DB/migration không bị bỏ qua.
- Docker E2E PowerShell qua với image mới: migration 1–6/idempotency, import, API nấu ăn/chat, auth, Sổ tay và metadata gốc cho offline; restart/cleanup. Smoke test Linux thêm kiểm tra metadata và đã kiểm tra cú pháp shell.
- OpenAPI hợp lệ; **9 auth + 6 notebook + 70 offline cases** hợp lệ, fixture Android/backend khớp qua `scripts/validate_auth_contract.py --android ../ComNhaLaCanh`. Fixture offline gồm 9 món seed và 1 món số lẻ, mỗi món 7 mức khẩu phần.
- Đợt offline đã commit/push: Android `2a957ec` → `4835b41` (5 commit), backend `5de6bfe` → `ab5cc2f` (3 commit), đã có trong lịch sử nhánh đích qua các merge trước đợt quyền khách. Chưa nghiệm thu production trong lượt này. Backend mới cần được phát hành để bản tải có basis chính xác; không có migration mới. Các lỗi phát hành/nghiệm thu auth/APK cũ trong TODO vẫn mở.

## Quyền khách và Bếp AI theo tài khoản

| Chức năng | Khách | Tài khoản |
|---|---|---|
| Khám phá, tìm/lọc món, công thức và dinh dưỡng | Được dùng; nội dung mới cần mạng | Được dùng |
| Tủ lạnh, khẩu vị và gợi ý món thông thường | Lưu trên thiết bị; gợi ý mới cần server | Hiện vẫn lưu trên thiết bị |
| Sổ tay và bản tải offline | Lưu riêng trên thiết bị | Bookmark có đồng bộ, bản tải riêng trên thiết bị |
| Đồng bộ Sổ tay, hồ sơ tài khoản | Cần đăng nhập | Được dùng với phiên hợp lệ |
| Bếp AI / Hỏi AI từ công thức | Hiện nhắc đăng nhập, không gửi nội dung chat | Cần phiên hợp lệ, mạng và dịch vụ AI khả dụng |

- **Android:** chính sách `FeatureAccessPolicy`; nhắc đăng nhập ở thanh điều hướng và chi tiết món; kiểm tra lại khi gửi/thử lại. Hủy giữ màn hiện tại. Đăng nhập thành công trở lại AI với món/khẩu phần, chờ người dùng tự gửi. Hủy màn đăng nhập xóa ý định mở AI để lần đăng nhập sau không tự mở lại.
- **Ranh giới dữ liệu:** chỉ chuyển ngữ cảnh công thức công khai qua đăng nhập. Không chuyển Tủ lạnh, khẩu vị, Sổ tay, bản nháp tự nhập hoặc lịch sử chat của khách/tài khoản cũ. ViewModel bị hủy khi đổi tài khoản; phản hồi muộn hoặc đã hủy không được cập nhật vào phiên mới.
- **Request:** lấy token của đúng tài khoản cho từng lần gửi, không gắn token vào API công khai; không tự phát lại câu hỏi, không theo redirect và không cache chat. `401/403` của token đang dùng xóa phiên tương ứng; lỗi 401 muộn của token cũ không xóa phiên mới và cho thử lại bằng thao tác của người dùng.
- **Phiên và offline:** tài khoản cache với access token hết hạn khi offline báo cần mạng, không bị coi là khách. Khi có mạng mới gia hạn phiên; tôn trọng thời gian chờ refresh 429. Bếp AI không có chế độ trả lời offline.
- **Backend:** `POST /v1/chat` xác thực session trước khi đọc body/gọi AI; khách/token sai/hết hạn/thu hồi nhận 401, dịch vụ auth không sẵn sàng không cho dùng ẩn danh. Giữ API catalog/recommendations công khai. OpenAPI 1.6.0, không có migration mới.
- **Phát hành:** Android cũ không gửi Bearer token sẽ nhận 401 sau khi backend bật chính sách này. Cần phát hành Android hỗ trợ token và điều phối thời điểm áp dụng backend; MemoryStore không có auth nên không dùng AI, dù `CHAT_MODE=local`. Chưa deploy hoặc nghiệm thu production trong lượt này.

### Kết quả kiểm chứng quyền khách

- **Android bản cuối:** 155/155 unit test, 76/76 instrumentation qua, không lỗi hoặc bỏ qua. Lint 0 lỗi/30 cảnh báo; build debug/release thành công. Lượt đầy đủ cuối hoàn tất trong **5 phút 28 giây** trên `Recovery_Test`, API 37 (`emulator-5556`). Báo cáo XML xác nhận đủ 76 ca, gồm 7 ca UI quyền khách và 1 ca AI/Go/PostgreSQL thật mới.
- **Tình huống mới:** khách mở AI từ mọi tab/chi tiết món; đóng hộp thoại; cỡ chữ lớn với nút tối thiểu 48dp; đăng nhập thất bại/thử lại; hủy đăng nhập rồi đăng nhập từ Hồ sơ; phục hồi ý định mở AI qua tái tạo màn hình; giữ đúng món/khẩu phần mà không tự gửi hoặc nhập dữ liệu khách; thu hồi phiên và xóa lịch sử cũ; offline → refresh thật; hai tài khoản độc lập. Các test form auth dùng thao tác chờ bàn phím đóng trước khi bấm submit, giữ nguyên assertion.
- **HTTP/client:** unit test xác nhận khách không phát HTTP, Bearer được lấy lại cho mỗi request và không xuất hiện trên API công khai; 401/403 không tự gửi lại câu hỏi; redirect không chuyển token/nội dung; đổi tài khoản/hủy trong lúc chờ token hoặc response không nhận kết quả cũ; 401 muộn không xóa phiên mới; offline không thành nhắc đăng nhập, refresh 429 không bị phát lại.
- **Backend:** 133 ca `go test -race -count=1 ./...` qua với PostgreSQL 16 biệt lập, không có test bị bỏ qua; `go vet ./...`, `go build ./cmd/...` qua. Có kiểm tra auth trước parse/inference, auth lỗi/không cấu hình, token hết hạn → refresh, logout, tài khoản bị khóa và độc lập hai user.
- **Hợp đồng/vận hành thử nghiệm:** OpenAPI 1.6.0 và 9 auth + 6 notebook + 70 offline fixture cases hợp lệ, bản Android/backend khớp; validator kiểm tra thêm chat có Bearer và catalog/recommendations vẫn công khai. Docker E2E PowerShell qua với image Linux: khách 401 → tài khoản dùng AI → logout không còn dùng AI, cùng các ca auth/Sổ tay/migration/import/restart. Smoke shell chạy thật qua cả nhánh guest và có token; kiểm tra cú pháp hai script shell qua.
- **Tích hợp nhánh đích:** `feat/access-policy` trên origin đã có Android `736c9dc` (nội dung mã giống bản đã kiểm chứng) và backend `7018140` với thay đổi chat/catalog mới. Giữ nguyên các thay đổi này; thêm Bearer thử nghiệm cho ca catalog có sẵn. Chạy lại backend với PostgreSQL riêng: **141 ca Go race test qua**, 1 ca tùy chọn `TestRun014Chat` bỏ qua do chưa cấu hình corpus/gateway lớn; các ca auth/DB đều chạy. Vet/build và hợp đồng API tiếp tục qua.
- **Giới hạn nghiệm thu:** inference kiểm thử bằng local grounded và mock lỗi Qwen; Qwen thật và production vẫn theo checklist cũ. Không thêm migration, không sửa dataset. Quyền khách được đóng gói trên `feat/access-policy`; chưa tạo PR, merge hoặc deploy trong lượt này.
- **Dọn kiểm thử:** đã dừng API local, dọn container PostgreSQL biệt lập và mapping `adb reverse` sau khi hoàn tất.

Lệnh kiểm chứng Android đầy đủ (API thử nghiệm/DB riêng đã sẵn sàng, `adb reverse tcp:18081 tcp:18081`):

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.notebookTestBaseUrl=http://127.0.0.1:18081/"
```
