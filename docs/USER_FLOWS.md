# Luồng sử dụng và trạng thái màn hình

Cập nhật: 06/12/2026. Liên kết yêu cầu: [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md).

## 1. Luồng hiện có

```mermaid
flowchart TD
    A[Mở ứng dụng] --> L[Đăng nhập]
    L --> R[Đăng ký]
    L --> F[Quên mật khẩu]
    R -->|Back hoặc Về đăng nhập| L
    F -->|Back hoặc Về đăng nhập| L
    L --> V{Kiểm tra biểu mẫu}
    R --> V
    F --> V
    V -->|Chưa hợp lệ| E[Lỗi tại từng trường]
    V -->|Hợp lệ| P[Thông báo bản xem trước]
    L -->|Google| G[Thông báo chưa kết nối Google]
    R -->|Google| G
```

Đã có lối “Khám phá trước” từ đăng nhập đến Trang chủ theo chế độ khách; không tạo phiên xác thực thật. Từ Cá nhân có thể quay lại đăng nhập, rồi Back/Khám phá trước để trở về phần chính. Back ở đăng nhập được giao cho hành vi Activity của Android.

| Sự kiện | Hành vi hiện tại |
|---|---|
| Gửi biểu mẫu | Xóa focus, kiểm tra toàn bộ trường áp dụng cho màn hình |
| Dữ liệu sai | Hiện lỗi tại trường, không mở thông báo hợp lệ |
| Sửa trường | Xóa lỗi của trường; sửa password cũng xóa lỗi xác nhận |
| Form hợp lệ | Mở dialog xem trước và xóa password/xác nhận trong memory |
| Google | Mở thông báo chưa kết nối; không gọi OAuth |
| Hiện/ẩn password | Đổi cách hiển thị, không đổi giá trị |
| Chuyển chế độ | Dựng lại form; tên, email, password và lỗi được reset |
| Tái tạo Activity | Chế độ, tên/email dùng saved state; password/xác nhận và lỗi không được lưu |
| Đóng dialog | Trở lại form hiện tại; không tạo phiên đăng nhập |

## 2. Điều hướng công thức — đề xuất

Bản UI hiện có bốn tab: **Trang chủ**, **Khám phá**, **Sổ tay**, **Cá nhân**. Back từ tab phụ trở về Trang chủ. Khẩu vị mở bằng màn riêng từ Trang chủ hoặc Cá nhân, ẩn thanh điều hướng dưới; Lưu mới áp dụng bản nháp. Món được lưu đồng nhất giữa tab trong trạng thái phiên.

Nút **Bếp AI** nằm giữa Khám phá và Sổ tay, mở màn trợ lý và có trạng thái đang chọn riêng. Nút quay lại hoặc Back hệ thống trở về tab trước; chọn tab khác chuyển trực tiếp sang tab đó. Hội thoại, bản nháp và vị trí cuộn được giữ khi chuyển màn và qua saved-state restoration. Chi tiết mở từ thẻ món vẫn ẩn thanh dưới; Back trở về hội thoại. Khi bàn phím mở ở Bếp AI, thanh dưới tạm ẩn để dành chỗ nhập.

Bản UI ngày 10/12/2026 dùng phản hồi cục bộ có nhãn **Chế độ minh họa · Chưa kết nối AI**:

| Tương tác | Kết quả |
|---|---|
| Hôm nay nấu gì? | Gửi câu hỏi mẫu, trả gợi ý thịt kho trứng và canh rau ngót tôm |
| Nấu từ nguyên liệu có sẵn | Điền “Tôi có ”, mở ô nhập; từ khóa nguyên liệu khớp các món mẫu |
| Hỏi mẹo nấu ăn | Gửi câu hỏi và hiện mẹo rau muống xào cùng thẻ công thức |
| Gửi | Bỏ khoảng trắng đầu/cuối, tối đa 500 ký tự; chặn rỗng và gửi đồng thời |
| Đang trả lời | Hiện trạng thái chuẩn bị mẫu; hoàn tất sau 800ms |
| Câu hỏi ngoài bộ mẫu | Giải thích giới hạn; Thử lại thay phản hồi bằng gợi ý bữa cơm có sẵn, không nhân đôi câu hỏi |
| Thẻ món | Mở Chi tiết hoặc lưu/bỏ lưu theo ID chung với Sổ tay |
| Cuộc trò chuyện mới | Hỏi xác nhận, xóa hội thoại và bản nháp; giữ món đã lưu |
| Đủ 20 lượt | Thay ô nhập bằng lời nhắc bắt đầu cuộc trò chuyện mới |

Không gửi nội dung nhập lên mạng, không suy luận khẩu vị và không sinh công thức mới. Khớp nguyên liệu chỉ là ví dụ từ khóa, không khẳng định người dùng đã có đủ nguyên liệu. Saved state không thay thế lưu trữ lâu dài.

Cập nhật 09/12/2026: bấm món ở Trang chủ, Khám phá hoặc Sổ tay mở màn Chi tiết, ẩn thanh tab dưới. Back trên thanh trên cùng hoặc Back hệ thống trở lại đúng tab, truy vấn và vị trí cuộn. Nút lưu chỉ cập nhật trạng thái chung, không chuyển tab; bỏ lưu trong chi tiết vẫn cho phép đọc tiếp đến khi Back. Các nút Nguyên liệu/Cách làm/Mẹo hay và CTA “Xem cách làm” cuộn trong cùng trang. ID món đang mở và vị trí đọc dùng saved state; đây không phải lưu trữ lâu dài. Onboarding trong sơ đồ sau vẫn là đề xuất.

```mermaid
flowchart LR
    W[Giới thiệu lần đầu] --> T[Chọn khẩu vị hoặc bỏ qua]
    T --> H[Khám phá]
    H --> S[Tìm kiếm]
    H --> D[Chi tiết công thức]
    S --> D
    D --> B[Đã lưu]
    H --> P[Khẩu vị]
    P --> H
```

Đề xuất cho phép khách khám phá; việc chuyển từ điểm vào đăng nhập hiện tại sang luồng này cần quyết định sản phẩm. Khi triển khai, dùng một root route quyết định onboarding, khách hoặc phiên hiện có, tránh chuỗi màn hình đăng nhập lặp.

## 3. Quy tắc từng luồng đề xuất

### Khám phá → chi tiết (DISC-01, RECIPE-01)

- Bấm thẻ mở món theo `recipeId`; bấm nút lưu không đồng thời mở thẻ.
- Back từ chi tiết giữ vị trí cuộn và bộ lọc của nơi xuất phát.
- ID không tồn tại: thông báo món không còn khả dụng, nút quay lại; không hiển thị một món khác thay thế.
- Ảnh lỗi: giữ khung ảnh và tên món, vẫn đọc được công thức.

### Tìm kiếm (SEARCH-01)

Hiện có trên dữ liệu mẫu (09/12/2026): tìm tên và nguyên liệu, không phân biệt dấu/chữ hoa; mọi từ khóa phải khớp, không yêu cầu cùng thứ tự. Loại món, thời gian tối đa và trạng thái đã lưu kết hợp AND. Sắp xếp mặc định giữ thứ tự biên tập; “Nhanh nhất trước” tăng dần thời gian, giữ thứ tự cũ khi bằng nhau. Đếm kết quả theo đúng điều kiện đang dùng.

Bảng lọc giữ bản nháp: Đóng, Back hoặc vuốt xuống bỏ thay đổi; Đặt lại chỉ xóa bản nháp; Xem kết quả mới áp dụng. Từ khóa hiện tại vẫn tham gia số kết quả xem trước. Xóa từ khóa giữ bộ lọc; bỏ từng nhãn chỉ xóa điều kiện đó; hành động ở trạng thái rỗng xóa cả tìm kiếm, bộ lọc và sắp xếp. Lựa chọn được giữ qua chuyển tab, đọc chi tiết và saved-state restoration; không ghi thành khẩu vị cá nhân. Nguồn mẫu cục bộ không giả lập loading/lỗi mạng. Các quy tắc dưới đây dành cho khi nối nguồn thật:

- Trống → gợi ý chung; đang tải → tiến trình; thành công → danh sách; không có món → thông điệp rỗng; lỗi → thử lại.
- Khi thay truy vấn nhanh, chỉ kết quả truy vấn mới nhất được hiển thị.
- Bộ lọc có nhãn đã chọn và thao tác xóa; giữ truy vấn sau khi mở công thức rồi quay lại.
- Không tự tạo lịch sử cá nhân. Nếu thêm lịch sử, phải có chính sách lưu và xóa.

### Lưu món (SAVE-01)

Sổ tay hiện có (09/12/2026): tìm tên và nguyên liệu trong tập món đã lưu, hỗ trợ không dấu/nhiều từ như Khám phá; truy vấn riêng, không dùng bộ lọc Khám phá. Chưa lưu món hiện lời mời khám phá; không có kết quả tìm kiếm hiện nút xóa truy vấn để xem lại toàn bộ sổ tay. Nút khám phá ở trạng thái chưa lưu mở Khám phá với bộ lọc/từ khóa mặc định.

Bỏ lưu tại Sổ tay cập nhật ngay và mở snackbar có Hoàn tác/Đóng. Các lần bỏ tiếp trước khi thông báo kết thúc gộp thành một nhóm; Hoàn tác khôi phục cả nhóm, giữ thứ tự biên tập và không nhân đôi món. Hết thời gian hoặc Đóng giữ kết quả bỏ lưu. Thông báo dùng thời lượng Long theo Material và điều chỉnh của hệ thống accessibility. Chuyển tab hoặc đọc Chi tiết vẫn có thể Hoàn tác; lưu/bỏ lưu mới trên cùng món ở màn khác được ưu tiên hơn thao tác cũ. Truy vấn và ID chờ Hoàn tác được phục hồi qua saved state (thời gian thông báo bắt đầu lại); không cam kết giữ sau đóng app. Bỏ lưu từ Trang chủ/Khám phá/Chi tiết vẫn là nút toggle trực tiếp, chưa mở thông báo Hoàn tác mới.

- Lưu tạo quan hệ theo ID, bấm lại bỏ lưu; trạng thái đồng nhất ở mọi màn hình.
- Đề xuất cập nhật UI ngay, hoàn tác nếu ghi thất bại và thông báo rõ.
- Hoàn tác ở tab Đã lưu đã có trong bản UI mẫu theo quy tắc trên; khi nối persistence cần giữ cùng hành vi và xử lý lỗi ghi.
- Công thức đã bị gỡ: giữ thông báo phù hợp hoặc cho bỏ lưu; không làm hỏng toàn bộ danh sách.

### Khẩu vị (TASTE-01, SUGGEST-01)

Cập nhật UI 10/12/2026: màn Cá nhân có thẻ khách, truy cập đăng nhập/đăng ký, Sổ tay kèm số món lưu thực tế, tóm tắt khẩu vị và giới thiệu ứng dụng. Không hiển thị tên/email hoặc phiên tài khoản giả. Back từ auth trở lại đúng tab và giữ dữ liệu mẫu.

Màn chỉnh khẩu vị chia ba nhóm: mức cay (chọn một), món/vị yêu thích (chọn nhiều), nguyên liệu không thích (chọn nhiều). Mọi nhóm đều tùy chọn. Bỏ chọn tất cả chỉ xóa bản nháp; Lưu cập nhật đồng thời tóm tắt Trang chủ/Cá nhân rồi trở về nơi mở. Nút Lưu chỉ bật khi có khác biệt với bản đã lưu. Back khi chưa sửa thoát ngay; khi đã sửa hiện xác nhận Bỏ thay đổi hoặc Tiếp tục chỉnh. Bản nháp, trạng thái xác nhận và vị trí cuộn dùng saved state. Các lựa chọn chưa lọc công thức hoặc thay đổi phản hồi Bếp AI, chưa lưu lâu dài.


- Mở màn hình lấy bản đã lưu; thay đổi chỉ cập nhật bản nháp.
- Lưu thành công mới thay bản chính và cập nhật gợi ý.
- Back có thay đổi chưa lưu: tiếp tục sửa hoặc bỏ thay đổi. Back không có thay đổi: rời màn hình ngay.
- Có thể để trống toàn bộ. Nguyên liệu muốn tránh là sở thích, không phải cam kết an toàn dị ứng.

## 4. Ngoại lệ dùng chung

| Tình huống | Hành vi yêu cầu khi tính năng tương ứng được triển khai |
|---|---|
| Mất mạng | Giữ nội dung sẵn có; cho thử lại; không báo thành công giả |
| Phiên hết hạn | Chỉ yêu cầu đăng nhập cho thao tác cần phiên; giữ dữ liệu không nhạy cảm khi có thể |
| Xoay màn hình | Khôi phục truy vấn, lựa chọn và vị trí cần thiết; xóa password như chính sách auth hiện tại |
| Gửi nhiều lần | Một tác vụ đang chạy cho mỗi thao tác; khóa gửi đến khi có kết quả |
| Chữ lớn hoặc bàn phím mở | Nội dung cuộn được, lỗi và nút vẫn tiếp cận được |

Tên route đề xuất: `discover`, `search`, `recipe/{recipeId}`, `saved`, `taste`. Chỉ truyền ID và tham số cần thiết, không truyền password/token qua route.
