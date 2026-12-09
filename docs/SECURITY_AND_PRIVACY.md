# Bảo vệ dữ liệu và quyền riêng tư

Cập nhật: 06/12/2026 · Hướng dẫn kỹ thuật cho dự án; không thay thế chính sách quyền riêng tư công khai. Các kiểm soát backend là yêu cầu đề xuất trước tích hợp.

## 1. Hiện trạng được đối chiếu

- Auth chỉ kiểm tra cục bộ và hiển thị dialog; chưa có token, tài khoản thật hoặc network request.
- Password/xác nhận dùng memory state; không dùng `rememberSaveable`. Tên/email có saved state để phục hồi form.
- Manifest chưa khai báo quyền Internet. Không có SDK analytics hoặc quảng cáo trong dependency hiện tại.
- `allowBackup=true`; hai file backup/data extraction còn là cấu hình mẫu. Chưa thể coi dữ liệu tương lai đã được loại khỏi backup.

## 2. Vòng đời dữ liệu

| Dữ liệu | Hiện tại | Yêu cầu khi mở rộng |
|---|---|---|
| Password | Memory; reset khi đổi mode hoặc form hợp lệ | Không ghi log, route, file, database hoặc analytics; chỉ gửi qua kênh xác thực đã chọn |
| Tên/email | Saved state của form | Thu thập theo mục đích tài khoản; quy định nơi lưu, thời hạn và xóa |
| Token | Chưa có | Quản lý bằng cơ chế an toàn phù hợp SDK/Android; loại khỏi backup, không hardcode |
| Khẩu vị | Chưa có | Cho sửa/xóa; không suy diễn tình trạng sức khỏe từ lựa chọn |
| Món đã lưu | Chưa có | Phạm vi khách/tài khoản rõ; không trộn dữ liệu giữa người dùng |
| Log/số liệu sử dụng | Chưa có hệ thống thu thập | Giới hạn dữ liệu, loại PII, định nghĩa thời hạn giữ và quyền truy cập |

## 3. Kiểm soát cần có trước backend

- Chốt nhà cung cấp danh tính; không tự xây lưu password nếu dùng dịch vụ xác thực.
- Kiểm tra quyền phía dịch vụ cho mọi dữ liệu người dùng; ID gửi từ client không đủ để cấp quyền.
- Không đóng gói secret của server hoặc tài khoản dịch vụ trong APK. API key client nếu nhà cung cấp yêu cầu phải được giới hạn đúng ứng dụng và môi trường.
- Chỉ truyền dữ liệu qua kết nối bảo mật theo cấu hình dịch vụ; không thêm cơ chế bỏ xác minh chứng chỉ để xử lý lỗi kết nối.
- OAuth phải xác minh credential theo hướng dẫn của nhà cung cấp được chọn; không tin thông tin người dùng do client tự khai là đã xác thực.
- Xử lý hết phiên, refresh thất bại, đăng xuất và chuyển tài khoản; kiểm thử dữ liệu của tài khoản trước không xuất hiện ở tài khoản sau.
- Cấu hình backup/extraction thực tế trước khi bắt đầu lưu token hoặc thông tin nhạy cảm.

## 4. Minh bạch và quyền kiểm soát

Trước khi có dữ liệu thật, cần chốt: bên vận hành, mục đích thu thập, nơi xử lý, bên thứ ba, thời hạn giữ, cách xóa tài khoản/dữ liệu và kênh liên hệ. Chỉ viết chính sách công khai khi các thông tin này có thật.

Đề xuất cho phép sử dụng phần khám phá khi chưa đăng nhập; chỉ yêu cầu quyền thiết bị khi có tính năng cần đến. Không xin camera/vị trí/danh bạ trong phạm vi hiện tại.

Sở thích ăn uống là đầu vào cá nhân hóa. Không trình bày lọc nguyên liệu như một bảo đảm an toàn y tế hoặc dị ứng.

## 5. Kiểm tra và xử lý sự cố

- Rà commit và artifact trước phát hành để loại secret, dữ liệu thử thật và log nhạy cảm.
- Nếu lộ credential, thu hồi/đổi ở nhà cung cấp trước, sau đó xử lý mã nguồn và phạm vi ảnh hưởng; chỉ xóa chuỗi khỏi commit mới là chưa đủ.
- Nếu lẫn dữ liệu tài khoản, dừng phát hành luồng liên quan, xác định tác động, sửa kiểm tra quyền và bổ sung test hồi quy.
- Người chịu trách nhiệm và kênh báo cáo cần được chỉ định trước phân phối bên ngoài; chưa tự đặt địa chỉ liên hệ giả.
