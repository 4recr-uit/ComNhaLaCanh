# Lộ trình triển khai và quyết định còn mở

> Mốc UI mới: đã bắt đầu M1 bằng Trang chủ, bốn tab và bốn fixture. Một phần thao tác M2/M3 được dựng để thử UI (tìm/lưu/chọn khẩu vị trong state); chưa có persistence, công thức đầy đủ hoặc thuật toán đề xuất. Nguồn ảnh món còn chờ bổ sung vì công cụ Fosta thiếu key.

Cập nhật: 06/12/2026. Các giai đoạn theo thứ tự phụ thuộc, chưa ấn định thời gian hoặc người phụ trách.

## 1. Các giai đoạn

| Giai đoạn | Phạm vi | Điều kiện hoàn thành | Trạng thái |
|---|---|---|---|
| M0 — Nền tảng UI | Theme, font, component, auth mẫu | Build, validation test, UI test và xem trực quan auth | Đã có bản đầu; kiểm tra thiết bị/accessibility còn cần mở rộng |
| M1 — Khám phá và đọc | Dữ liệu mẫu chung, thẻ món, Khám phá, Chi tiết | DISC-01 và RECIPE-01 hoạt động, xử lý ảnh thiếu/ID sai | Chưa bắt đầu |
| M2 — Tìm và lưu | Tìm kiếm, bộ lọc, Đã lưu, lưu trữ cục bộ | SEARCH-01, SAVE-01; dữ liệu còn sau restart | Chưa bắt đầu; phụ thuộc M1 |
| M3 — Khẩu vị | Onboarding tùy chọn, sửa sở thích, gợi ý theo quy tắc | TASTE-01, SUGGEST-01; giải thích đúng, có fallback | Chưa bắt đầu; phụ thuộc nội dung và taxonomy |
| M4 — Dịch vụ tài khoản | Backend auth, Google/reset, phiên và chính sách dữ liệu | Auth thật được kiểm thử, không còn thông báo mẫu cho luồng đã nối | Chưa chốt nhà cung cấp |
| M5 — Bản thử nghiệm | Nội dung có quyền sử dụng, thiết bị mục tiêu, release signing | Checklist phát hành đạt theo phạm vi | Chưa sẵn sàng |

M4 có thể tiến hành song song M2/M3 sau khi chốt quyền khách và hợp đồng dữ liệu. Không nối backend chỉ để thay thông báo mẫu mà thiếu xử lý lỗi, phiên và quyền dữ liệu.

## 2. Backlog gần nhất

1. Chốt quyền khám phá khi chưa đăng nhập và điểm vào ứng dụng sau auth mẫu.
2. Chuẩn bị bộ công thức mẫu nhất quán, gồm các trường hợp nội dung dài/thiếu ảnh.
3. Dựng `RecipeCard`, metadata, section header và màn hình Khám phá.
4. Dựng Chi tiết theo ID và hành vi Back giữ ngữ cảnh.
5. Bổ sung kiểm tra luồng đọc trước khi mở rộng tìm kiếm và lưu trữ.

## 3. Sổ quyết định

| Mã | Vấn đề | Đề xuất khởi điểm | Thời điểm cần chốt |
|---|---|---|---|
| D-01 | Khách hay đăng nhập bắt buộc | Cho khám phá bằng khách | Trước root navigation M1 |
| D-02 | Nguồn và quyền nội dung | Bộ nội dung biên tập có nguồn rõ | Trước thay fixture bằng nội dung sản phẩm |
| D-03 | Database và preference storage | Chọn theo quan hệ và nhu cầu persistence | Trước M2 |
| D-04 | Backend/nhà cung cấp auth | Đánh giá theo phiên, chi phí, vận hành và xóa dữ liệu | Trước M4 |
| D-05 | Dữ liệu khách khi đăng nhập | Chốt hợp nhất/giữ riêng và cách xử lý xung đột | Trước đồng bộ |
| D-06 | Quy tắc gợi ý | Bắt đầu từ quy tắc minh bạch dựa trên tag | Trước M3 |
| D-07 | Dark theme, tablet, chế độ nấu | Đưa vào giai đoạn riêng khi có nhu cầu | Sau đánh giá MVP |
| D-08 | Application ID phát hành | Chọn định danh sở hữu lâu dài | Trước phân phối chính thức |
| D-09 | Kênh phát hành và bên vận hành | Chốt người giữ khóa ký, hỗ trợ, chính sách | Trước M5 |

## 4. Rủi ro và cách giảm

- Thiếu ảnh/công thức hợp lệ: dựng UI với fixture trước; chốt quyền nội dung trước phát hành.
- UI bị hiểu là auth thật: giữ thông báo xem trước cho đến khi tích hợp hoàn chỉnh.
- Công nghệ được chọn quá sớm: chốt nhu cầu dữ liệu và hợp đồng trước khi thêm thư viện.
- Bỏ sót API thấp/chữ lớn: đưa ma trận thiết bị và accessibility vào mỗi đợt nghiệm thu.
- Tài liệu lệch code: cập nhật yêu cầu, trạng thái và test trong cùng thay đổi chức năng.

## 5. Definition of Done

Một hạng mục hoàn thành khi có mã nguồn, trạng thái lỗi/rỗng liên quan, kiểm thử phù hợp, kiểm tra trực quan nếu thay UI, nguồn tài nguyên và tài liệu cập nhật. Hạng mục còn mock hoặc phụ thuộc chưa nối phải được ghi rõ trước bàn giao.
