# Yêu cầu sản phẩm

> Cập nhật phạm vi triển khai: Trang chủ và điều hướng bốn tab đã có bản UI đầu. DISC-01 có danh sách mẫu; SEARCH-01 có tìm kiếm và lọc nhóm trên bốn món; SAVE-01 có lưu/bỏ lưu theo phiên; TASTE-01 có màn chỉnh theo nhóm và tóm tắt đồng bộ Trang chủ/Cá nhân. Các tiêu chí persistence, công thức đầy đủ và cá nhân hóa chưa hoàn tất. Gợi ý Trang chủ vẫn là biên tập mẫu, không xếp hạng theo khẩu vị.

Cập nhật: 06/12/2026 · Trạng thái: hiện trạng được đối chiếu; phạm vi MVP bên dưới là đề xuất.

## 1. Mục tiêu

Cơm Nhà Lá Cành hướng đến một sổ tay nấu ăn cá nhân cho bữa cơm Việt: giúp người dùng tìm món phù hợp, đọc cách nấu rõ ràng, lưu món yêu thích và điều chỉnh gợi ý theo khẩu vị.

Người dùng trọng tâm là người nấu ăn tại nhà, người cần chọn món nhanh và người muốn lưu lại công thức quen thuộc. Đây là nhóm sử dụng giả định để thiết kế, chưa phải kết quả khảo sát.

Giá trị cốt lõi: món ăn gần gũi, công thức dễ theo dõi, lựa chọn phù hợp và trải nghiệm ấm áp. Không lấy mua hàng, giao món, theo dõi calo hoặc chatbot làm luồng chính.

## 2. Phạm vi và mức ưu tiên

P0 là nền tảng của bản UI đầu tiên; P1 là trải nghiệm công thức đề xuất cho MVP; P2 là mở rộng sau khi có nội dung và lưu trữ ổn định. Các mức này biểu thị thứ tự, không phải cam kết ngày phát hành.

| Mã | Yêu cầu | Mức | Hiện trạng |
|---|---|---|---|
| UI-01 | Theme thương hiệu, font Việt, thành phần tái sử dụng | P0 | Đã có bản sáng |
| AUTH-01 | Đăng nhập email/mật khẩu | P0 | UI và kiểm tra cục bộ |
| AUTH-02 | Đăng ký tên/email/mật khẩu/xác nhận | P0 | UI và kiểm tra cục bộ |
| AUTH-03 | Quên mật khẩu qua email | P0 | UI và kiểm tra cục bộ |
| AUTH-04 | Đăng nhập Google | P2 | Có nút và thông báo xem trước |
| DISC-01 | Khám phá món ăn và bộ sưu tập biên tập | P1 | Chưa triển khai |
| SEARCH-01 | Tìm theo tên món/nguyên liệu, lọc thuộc tính có dữ liệu | P1 | Chưa triển khai |
| RECIPE-01 | Đọc chi tiết nguyên liệu, thời gian, khẩu phần và bước nấu | P1 | Chưa triển khai |
| SAVE-01 | Lưu/bỏ lưu, xem danh sách đã lưu | P1 | Chưa triển khai |
| TASTE-01 | Chọn, sửa và lưu khẩu vị | P1 | UI mẫu có nhóm lựa chọn, bản nháp và xác nhận bỏ thay đổi; chưa lưu lâu dài |
| SUGGEST-01 | Gợi ý dựa trên lựa chọn và giải thích lý do | P2 | Chưa triển khai |
| AUTH-05 | Phiên đăng nhập thật, đăng xuất và xử lý hết phiên | P2 | Chưa triển khai |

Ngoài phạm vi MVP đề xuất: thanh toán, giao hàng, mạng xã hội, nội dung do cộng đồng đăng, tư vấn dinh dưỡng, tính calo, nhận diện món bằng ảnh, chế độ nấu có đồng hồ và đồng bộ nhiều thiết bị hoàn chỉnh.

## 3. Tiêu chí chấp nhận

### Nền tảng và xác thực

- UI-01: dùng đúng token thương hiệu, đủ dấu tiếng Việt, nội dung cuộn được và nút chính tiếp cận được ở font scale 200%.
- AUTH-01: email được trim khi kiểm tra, không dài quá 254 ký tự và qua quy tắc cấu trúc hiện tại; mật khẩu không rỗng. Lỗi hiển thị ở trường tương ứng. Quy tắc cấu trúc không xác nhận email tồn tại.
- AUTH-02: tên không chỉ chứa khoảng trắng, mật khẩu ít nhất 8 ký tự và xác nhận khớp chính xác. Không trim mật khẩu. Đây là quy tắc mẫu, cần thống nhất với backend khi tích hợp.
- AUTH-03: chỉ yêu cầu email hợp lệ; thông báo hiện tại nói rõ chưa gửi email.
- AUTH-04: nút Google hiện tại không tạo phiên giả. Khi triển khai thật phải xử lý hủy chọn tài khoản và lỗi nhà cung cấp.
- AUTH-05: chỉ chuyển sang trạng thái đã xác thực sau kết quả thành công từ dịch vụ; đăng xuất xóa trạng thái phiên theo chính sách đã chốt.

### Công thức và cá nhân hóa — đề xuất

- DISC-01: mỗi thẻ có tên, ảnh hoặc placeholder, metadata từ dữ liệu thật/mẫu; bấm mở đúng món theo ID.
- SEARCH-01: hỗ trợ tiếng Việt; đề xuất tìm không phân biệt hoa thường và dấu, nhưng hiển thị nguyên văn. Xóa truy vấn trả về trạng thái ban đầu. Không kết quả khác lỗi tải. Bộ lọc phải thực sự ảnh hưởng kết quả.
- RECIPE-01: hiển thị đầy đủ tên món, số người ăn, nguyên liệu có đơn vị và các bước theo thứ tự; xử lý ID không tồn tại và ảnh thiếu.
- SAVE-01: một món xuất hiện tối đa một lần; thay đổi trạng thái đồng nhất ở danh sách và chi tiết; có trạng thái rỗng. Mục tiêu khi thêm lưu trữ: giữ danh sách sau khi mở lại app.
- TASTE-01: có thể bỏ qua hoặc bỏ chọn; chỉ lưu khi xác nhận; dữ liệu đã lưu được tải lại khi quay vào màn hình.
- SUGGEST-01: chỉ dùng tiêu đề cá nhân hóa khi có lựa chọn và quy tắc thực sự áp dụng. Với dữ liệu ít, dùng gợi ý chung. Không hiển thị điểm phù hợp giả.

## 4. Yêu cầu chất lượng

| Mã | Yêu cầu | Điều kiện kiểm tra |
|---|---|---|
| NFR-01 | Khả năng tiếp cận | Vùng chạm 48dp, chữ cần đọc đạt 4,5:1, TalkBack hiểu chức năng và trạng thái |
| NFR-02 | Thích ứng | Kiểm tra 320/360/411dp, cửa sổ rộng, bàn phím và font 100/130/200% |
| NFR-03 | Nhất quán trạng thái | Không mất truy vấn hoặc lựa chọn ngoài hành vi đã đặc tả; không lưu password vào saved state |
| NFR-04 | Dữ liệu có nguồn | Tên món, ảnh và công thức khớp; ghi nguồn và quyền sử dụng trước khi phân phối |
| NFR-05 | Phản hồi rõ ràng | Phân biệt loading, rỗng, không kết quả, lỗi và thành công; tránh gửi lặp |
| NFR-06 | Hiệu năng | Đo thời gian mở app, cuộn và tải ảnh trên thiết bị mục tiêu trước phát hành; chưa có ngân sách đo chính thức |

Định nghĩa hoàn thành: mã nguồn đáp ứng yêu cầu, kiểm thử phù hợp qua, UI được kiểm tra trực quan và tài liệu phản ánh trạng thái mới. Có UI không đồng nghĩa nghiệp vụ backend hoàn thành.

## 5. Đánh giá và quyết định còn mở

Mục tiêu đánh giá: người thử hoàn thành tìm → đọc → lưu một món; hiểu cách sửa khẩu vị; không nhầm thông báo mẫu với xác thực thật. Chưa tích hợp analytics; trước khi thu thập cần chốt sự kiện, mục đích và chính sách dữ liệu.

Cần chốt: bộ công thức đầu tiên, quyền khám phá khi chưa đăng nhập, backend, chiến lược lưu dữ liệu khách, đồng bộ và phạm vi gợi ý. Theo dõi tại [ROADMAP.md](ROADMAP.md).
