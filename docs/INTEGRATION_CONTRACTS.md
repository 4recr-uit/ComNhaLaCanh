# Hợp đồng tích hợp đề xuất

Cập nhật: 06/12/2026 · Chưa có backend, base URL, endpoint hoặc SDK xác thực được chọn. Tài liệu định nghĩa hành vi ở ranh giới ứng dụng; tên operation không phải tên API đã tồn tại.

## 1. Ranh giới nghiệp vụ

| Operation đề xuất | Đầu vào | Kết quả | Yêu cầu liên quan |
|---|---|---|---|
| `signIn` | email, password | Phiên xác thực hoặc lỗi | AUTH-01, AUTH-05 |
| `register` | tên, email, password | Tài khoản/phiên hoặc bước xác minh tùy nhà cung cấp | AUTH-02 |
| `requestPasswordReset` | email | Xác nhận tiếp nhận chung | AUTH-03 |
| `signInWithGoogle` | Credential do nhà cung cấp cấp | Phiên xác thực hoặc hủy/lỗi | AUTH-04 |
| `signOut` | Phiên hiện tại | Trạng thái đã đăng xuất | AUTH-05 |
| `listRecipes` | truy vấn?, bộ lọc?, cursor?, pageSize | Danh sách tóm tắt, nextCursor? | DISC-01, SEARCH-01 |
| `getRecipe` | recipeId | Công thức đầy đủ hoặc không tìm thấy | RECIPE-01 |
| `listSavedRecipes` | Phạm vi người dùng từ phiên | Các món đã lưu | SAVE-01 |
| `setRecipeSaved` | recipeId, saved: boolean | Trạng thái lưu chính thức | SAVE-01 |
| `getTasteProfile` | Phạm vi người dùng từ phiên | Khẩu vị hoặc bản trống | TASTE-01 |
| `updateTasteProfile` | Bản lựa chọn hợp lệ, version nếu dùng | Bản đã lưu | TASTE-01 |

Không gửi password xác nhận lên dịch vụ nếu backend không cần; đây là kiểm tra UI. Không nhận `ownerId` tùy ý từ UI làm bằng chứng quyền truy cập.

## 2. Kết quả và lỗi thống nhất

Hợp đồng nội bộ đề xuất có hai dạng: `Success<T>` và `Failure(code, fieldErrors?, retryable, requestId?)`. Không buộc backend phải trả đúng cấu trúc này; adapter chịu trách nhiệm ánh xạ.

| Mã logic | Hành vi UI |
|---|---|
| `INVALID_INPUT` | Gắn lỗi vào trường được nhận diện; giữ dữ liệu không nhạy cảm |
| `UNAUTHENTICATED` | Phục hồi phiên nếu có cơ chế; yêu cầu đăng nhập lại khi cần |
| `FORBIDDEN` | Giải thích không có quyền thực hiện; không tự lặp yêu cầu |
| `NOT_FOUND` | Trạng thái món không còn khả dụng |
| `CONFLICT` | Tải bản mới, cho người dùng xử lý nếu có thay đổi chưa lưu |
| `RATE_LIMITED` | Tạm chặn gửi lặp, dùng thời gian chờ do dịch vụ cung cấp nếu có |
| `NETWORK_UNAVAILABLE` / `TIMEOUT` | Giữ nội dung, cho thử lại |
| `SERVICE_UNAVAILABLE` / `UNKNOWN` | Thông điệp chung, tránh lộ stack trace hoặc nội dung server |

Thông báo tài khoản và reset password phải thống nhất với chính sách nhà cung cấp, tránh xác nhận email nào đã đăng ký. Nội dung kỹ thuật chỉ dùng cho chẩn đoán đã loại dữ liệu nhạy cảm.

## 3. Bất đồng bộ, phân trang và gửi lặp

- Tìm kiếm chỉ nhận kết quả của truy vấn mới nhất; hủy tác vụ cũ hoặc so request key.
- Danh sách phân trang cần quy tắc sắp xếp ổn định, cursor và loại trùng theo ID; không trộn trang của hai bộ lọc.
- Không kết quả là thành công có danh sách rỗng; lỗi tải không được chuyển thành danh sách rỗng.
- `setRecipeSaved(id, true/false)` là thao tác đặt trạng thái mong muốn, tránh API toggle khiến retry đảo ngược dữ liệu.
- Không tự retry đăng ký hoặc gửi email vô hạn; thống nhất idempotency với dịch vụ trước khi retry thao tác ghi.
- Timeout, số lần retry và pageSize cần chốt khi có backend; không coi giá trị giả định là SLA.

## 4. Lộ trình nối nguồn thật

1. Chốt nhà cung cấp, quyền khách, phiên và cách xác minh email.
2. Viết contract test với fake cho success, invalid input, timeout, hủy và hết phiên.
3. Tạo adapter trong tầng dữ liệu; UI chỉ làm việc với model và state nội bộ.
4. Nối từng luồng với môi trường thử nghiệm, kiểm tra không tạo tài khoản hoặc gửi email ngoài ý muốn trong test tự động.
5. Chỉ bỏ thông báo xem trước của thao tác đã được tích hợp và kiểm thử đầy đủ.
6. Cập nhật tài liệu endpoint thực tế sau khi backend được chốt; mô tả auth, request/response, versioning và lỗi.

Không đưa secret vào APK, README, fixture hoặc file cấu hình commit. Các bước bảo vệ phiên nằm trong [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
