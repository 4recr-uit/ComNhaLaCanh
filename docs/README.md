# Tài liệu dự án Cơm Nhà Lá Cành

> Mốc triển khai mới: Trang chủ và thanh điều hướng bốn tab đã có. Từ đăng nhập chọn “Khám phá trước” để vào; tab phụ hỗ trợ tìm món mẫu, lưu trong trạng thái phiên và chọn khẩu vị. Chưa có ảnh món thật, công thức đầy đủ hay lưu trữ bền vững. Xem [UI_SCREEN_PLAN.md](UI_SCREEN_PLAN.md) để biết giới hạn bản đầu.

Cập nhật: 06/12/2026. Bộ tài liệu phục vụ thiết kế, triển khai, kiểm thử và bàn giao ứng dụng Android.

## Mục lục

| Tài liệu | Nội dung | Khi sử dụng |
|---|---|---|
| [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) | Mục tiêu, phạm vi, yêu cầu và tiêu chí chấp nhận | Chốt chức năng, lên backlog |
| [USER_FLOWS.md](USER_FLOWS.md) | Luồng sử dụng, điều hướng, trạng thái và ngoại lệ | Thiết kế màn hình, xử lý tương tác |
| [UI_DESIGN.md](UI_DESIGN.md) | Nhận diện, màu, chữ, bố cục và thành phần UI | Xây dựng và đánh giá giao diện |
| [UI_SCREEN_PLAN.md](UI_SCREEN_PLAN.md) | Phân tích ảnh tham khảo, phương án bốn tab và thứ tự thiết kế màn hình | Thảo luận và chốt kế hoạch trước khi viết UI |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Cấu trúc hiện tại và hướng mở rộng | Tổ chức mã nguồn, thêm tính năng |
| [DATA_MODEL.md](DATA_MODEL.md) | Thực thể, quan hệ và quy tắc dữ liệu đề xuất | Dựng dữ liệu mẫu, thiết kế lưu trữ |
| [INTEGRATION_CONTRACTS.md](INTEGRATION_CONTRACTS.md) | Hợp đồng nghiệp vụ và hành vi tích hợp đề xuất | Chuẩn bị kết nối backend |
| [DEVELOPMENT.md](DEVELOPMENT.md) | Môi trường, chạy dự án, quy ước và xử lý lỗi | Bắt đầu phát triển |
| [TESTING.md](TESTING.md) | Chiến lược, ma trận kiểm tra và nghiệm thu | Kiểm thử, rà soát thay đổi |
| [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md) | Vòng đời dữ liệu, xác thực và quyền riêng tư | Trước khi lưu hoặc truyền dữ liệu thật |
| [ROADMAP.md](ROADMAP.md) | Các giai đoạn, phụ thuộc và quyết định còn mở | Lập kế hoạch triển khai |
| [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md) | Điều kiện phát hành, build và bàn giao | Chuẩn bị bản thử nghiệm hoặc phát hành |
| [licenses/FONT_SOURCES.md](licenses/FONT_SOURCES.md) | Nguồn font, biến thể và giấy phép | Quản lý tài nguyên |

## Cách đọc trạng thái

- **Hiện có:** đã đối chiếu được với mã nguồn trong lần cập nhật này.
- **Đề xuất:** đặc tả cho bước tiếp theo, chưa phải chức năng được triển khai hay quyết định backend đã chốt.
- **Cần chốt:** cần quyết định sản phẩm hoặc kỹ thuật trước khi thực hiện phần liên quan.

Nền tảng hiện có: theme sáng, font cục bộ, auth mẫu và Trang chủ. Ứng dụng khởi động tại đăng nhập; có lối vào khách. Gửi biểu mẫu hợp lệ vẫn chỉ mở thông báo xem trước. Chưa có xác thực thật, cơ sở dữ liệu công thức, đồng bộ, dịch vụ đề xuất hay kết nối mạng trong app.

## Nguồn tham chiếu và bảo trì

Mã nguồn là bằng chứng về hành vi hiện có; yêu cầu trong tài liệu mô tả đích cần đạt. Khi hai phần khác nhau, ghi rõ chênh lệch và cập nhật tài liệu trong cùng thay đổi triển khai.

- Thay đổi phạm vi: cập nhật yêu cầu, luồng và roadmap.
- Thay đổi thiết kế: cập nhật UI_DESIGN và token tương ứng.
- Thay đổi dữ liệu hoặc tích hợp: cập nhật mô hình, hợp đồng và kiểm thử.
- Thay đổi build hoặc phát hành: cập nhật hướng dẫn môi trường và checklist.

Các tài liệu dùng chung mã yêu cầu để truy vết. Không ghi trạng thái hoàn thành chỉ vì có đặc tả hoặc màn hình mẫu. Phiên bản thư viện tra cứu tại `gradle/libs.versions.toml`; không coi bản ghi trong tài liệu là yêu cầu nâng cấp.
