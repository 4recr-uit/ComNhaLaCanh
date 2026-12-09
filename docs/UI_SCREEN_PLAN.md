# Kế hoạch giao diện theo ảnh tham khảo

> Cập nhật 09/12/2026: SCR-01, Trang chủ SCR-02 và Chi tiết SCR-05 đã có bản UI mẫu. Thẻ món từ Trang chủ/Khám phá/Sổ tay mở chi tiết theo ID, ẩn thanh tab dưới và Back giữ ngữ cảnh. Cả bốn món có khẩu phần, nguyên liệu, cách làm, mẹo và thao tác lưu chung; liên kết section và nút “Xem cách làm” cuộn tới nội dung. Chưa có chế độ nấu từng bước hoặc lưu trữ lâu dài. Hero Trang chủ dùng logo; thẻ và chi tiết dùng khung icon vì chưa có ảnh món. Các phần chưa triển khai bên dưới tiếp tục là định hướng.

Ngày: 06/12/2026 · Trạng thái: **đề xuất để thảo luận trước khi viết UI**.

Triển khai tiếp ngày 09/12/2026: SCR-03/04 đã có tìm kiếm tên và toàn bộ nguyên liệu (hỗ trợ không dấu, nhiều từ), loại món, thời gian tối đa, chỉ món đã lưu và sắp xếp nhanh nhất trước. Bảng lọc có bản nháp, đặt lại và áp dụng kèm số kết quả; các nhãn lọc đang dùng có thể bỏ riêng. Kết quả rỗng có thao tác xóa tìm kiếm và bộ lọc. Vẫn dùng bốn món mẫu; chưa thêm lọc khẩu vị/độ khó vì bộ dữ liệu chưa có phân loại tương ứng.

Ảnh tham khảo người dùng cung cấp gồm bốn màn hình: Trang chủ, Khám phá công thức, Chi tiết công thức và Sổ tay. Tài liệu này phân tích cấu trúc và đề xuất thứ tự thiết kế; không xác nhận các chức năng trong ảnh đã được triển khai.

## 1. Kết luận định hướng

Giữ phong cách Warm Organic Minimalism đã chốt: nền kem, nâu đất, olive, ảnh món Việt và typography Be Vietnam Pro/Lora. Chuyển trọng tâm từ auth sang vòng trải nghiệm **tìm cảm hứng → tìm món → đọc công thức → lưu lại → điều chỉnh khẩu vị**.

Điều hướng cập nhật ngày 10/12/2026: **Trang chủ · Khám phá · Bếp AI · Sổ tay · Cá nhân**. Bốn tab và nút tròn Bếp AI ở giữa có trạng thái đang chọn riêng. Bếp AI mở màn hội thoại mẫu với gợi ý nhanh, nhập câu hỏi, đang trả lời, thử lại và tạo cuộc trò chuyện mới. Thẻ món mở Chi tiết và dùng chung trạng thái lưu với Sổ tay. Back trở về tab trước, giữ hội thoại/bản nháp/vị trí cuộn. Chưa kết nối dịch vụ AI hoặc sinh công thức thật.

## 2. Phân tích tham khảo

| Quan sát từ ảnh | Giá trị nên giữ | Điều chỉnh cho ứng dụng |
|---|---|---|
| Trang chủ có lời chào, ảnh bữa cơm lớn và khẩu vị | Dẫn dắt bằng cảm hứng, tạo sự gần gũi | Hero vừa đủ để nhìn thấy phần tiếp theo; khi chưa có sở thích dùng gợi ý chung |
| Khám phá có tìm kiếm, nhóm món, chip vị và danh sách ngang | Dễ tìm và so sánh món | Tách bộ lọc tìm kiếm tạm thời với hồ sơ khẩu vị đã lưu |
| Chi tiết có ảnh lớn, metadata và phần giải thích phù hợp | Đưa món ăn và cách nấu lên đầu | Chỉ hiển thị lý do khớp từ quy tắc thật; ẩn đánh giá/lượt lưu nếu chưa có dữ liệu |
| Chi tiết có tab nguyên liệu/cách làm/mẹo | Tách khối nội dung dễ quét | Bản đầu dùng liên kết cuộn tới section để đọc liền mạch; có thể nâng thành tab sau |
| Sổ tay có tab Đã lưu/Bộ sưu tập nhưng hiển thị thẻ nhóm | Tổ chức công thức theo thói quen | Đã lưu phải hiển thị món; thẻ “Món yêu thích”, “Cơm nhà hằng ngày” thuộc Bộ sưu tập |
| Thanh dưới có nút ngôi sao nổi giữa | Tạo điểm nhấn cho tính năng gợi ý | Đã bổ sung nút Bếp AI với icon tia sáng, nhãn đọc rõ và màn hội thoại mẫu riêng |
| Lá, chất liệu vải/gỗ và bóng nhẹ | Tạo chất Việt, mộc và ấm | Chất liệu nằm chủ yếu trong ảnh; trang trí UI nhẹ để giữ độ đọc và không lấn nút |

Không đưa khung điện thoại, nền bàn và status bar minh họa vào giao diện ứng dụng. Không sao chép ảnh món trong bản tham khảo làm tài nguyên sản phẩm; cần ảnh riêng có nguồn hoặc được tạo theo yêu cầu sau.

## 3. Điều hướng và ranh giới màn hình

| Điểm đến | Câu hỏi người dùng muốn giải quyết | Nội dung trọng tâm |
|---|---|---|
| Trang chủ | Hôm nay nấu gì? | Gợi ý biên tập, tóm tắt khẩu vị và bộ món theo bữa |
| Khám phá | Tôi muốn tìm món cụ thể nào? | Tìm kiếm, danh mục, bộ lọc và kết quả |
| Sổ tay | Những món tôi muốn nấu nằm ở đâu? | Món đã lưu; bộ sưu tập cá nhân ở đợt sau |
| Cá nhân | Tôi muốn thay đổi sở thích hoặc tài khoản | Lối vào khẩu vị, trạng thái khách/tài khoản và thông tin ứng dụng |

Chi tiết công thức và chỉnh khẩu vị là màn hình con. Chi tiết ẩn thanh tab dưới để dành chỗ đọc, có nút Back trở lại đúng nơi xuất phát. Tab chính giữ vị trí cuộn và trạng thái riêng khi chuyển qua lại.

```mermaid
flowchart TD
    E[Khám phá bằng khách - đề xuất] --> H[Trang chủ]
    H --> D[Khám phá]
    H --> R[Chi tiết công thức]
    D --> R
    N[Sổ tay] --> R
    R -->|Lưu hoặc bỏ lưu| N
    H --> T[Chỉnh khẩu vị]
    P[Cá nhân] --> T
    P --> A[Đăng nhập / Đăng ký]
    T -->|Lưu và trở về| P
```

Mũi tên T → P minh họa đường từ Cá nhân; nếu mở khẩu vị từ Trang chủ thì lưu/back quay lại Trang chủ. Nút lưu ở Chi tiết cập nhật Sổ tay nhưng không tự chuyển tab.

**Điểm vào thử UI đề xuất:** thêm lựa chọn “Khám phá trước” ở auth khi bắt đầu viết phần mới. Không dùng kết quả form hợp lệ như bằng chứng đăng nhập thật. Hiện tại app vẫn khởi động ở đăng nhập mẫu.

## 4. Danh sách giao diện cần thiết kế

| Mã kế hoạch | Giao diện | Mức ưu tiên | Phạm vi bản đầu |
|---|---|---|---|
| SCR-01 | Khung ứng dụng và điều hướng dưới | Đợt 1 | Bốn tab và nút Bếp AI ở giữa, active state, back và inset |
| SCR-02 | Trang chủ | Đợt 1 | Hero, tóm tắt khẩu vị, danh sách gợi ý chung |
| SCR-03 | Khám phá / kết quả tìm kiếm | Đợt 2 | Danh mục, truy vấn và danh sách món |
| SCR-04 | Sheet bộ lọc | Đợt 2 | Lựa chọn có dữ liệu, áp dụng, đặt lại |
| SCR-05 | Chi tiết công thức | Đợt 2 | Ảnh, metadata, nguyên liệu, cách làm và lưu món |
| SCR-06 | Sổ tay — Đã lưu | Đợt 3 | Danh sách món, bỏ lưu và trạng thái rỗng |
| SCR-07 | Cá nhân | Đợt 3 | Khách/tài khoản mẫu, chỉnh khẩu vị, giới thiệu app |
| SCR-08 | Chỉnh khẩu vị | Đợt 3 | Bản nháp, lưu, bỏ qua và xác nhận bỏ thay đổi |
| SCR-09 | Bộ sưu tập và chi tiết bộ sưu tập | Đợt 4 | Tạo, đổi tên, thêm/bỏ món, xóa nhóm |
| SCR-10 | Chọn món cho bữa hôm nay | Đợt 4 | Chỉ làm sau khi chốt quy tắc gợi ý |
| SCR-11 | Nấu theo từng bước | Đợt 4 | Tiến độ, bước tiếp/trước và tiếp tục phiên nấu |

Đợt 4 là mở rộng, cần xác nhận phạm vi trước khi thiết kế chi tiết. Mã SCR dùng cho kế hoạch màn hình, không thay các mã yêu cầu AUTH/DISC/RECIPE/SAVE hiện có.

## 5. Phác thảo bố cục từng màn hình

### SCR-02 — Trang chủ

Thứ tự từ trên xuống:

```text
Lời chào + avatar mặc định → Cá nhân
Hôm nay mình nấu gì?
Ảnh bữa cơm nổi bật + lời dẫn + Xem gợi ý
Khẩu vị của bạn                         Chỉnh sửa
[Ít cay] [Ít ngọt] hoặc lời mời chọn khẩu vị
Gợi ý cho bữa cơm hôm nay               Xem thêm
Thẻ món ngang: ảnh | tên | thời gian | lưu
Nhóm món theo chủ đề nếu có đủ nội dung
Thanh điều hướng bốn tab
```

- Header không có chuông nếu chưa có hệ thống thông báo.
- Hero dự kiến khoảng 220–280dp trên điện thoại thông thường, tăng theo chữ; tránh chiếm gần hết chiều cao màn hình.
- Nếu chữ đặt trên ảnh, dùng lớp phủ tối cục bộ hoặc vùng chữ đặc, kiểm tra tương phản. Không thêm gradient trang trí toàn màn hình.
- “Xem gợi ý” mở danh sách có nội dung cụ thể; “Xem thêm” mở Khám phá với phạm vi tương ứng.
- Chưa có khẩu vị: dùng “Chọn khẩu vị của bạn”; không hiển thị tag được tự chọn hộ.
- Cá nhân hóa bằng quy tắc sẽ được nối ở đợt 3; trước đó dùng lời dẫn trung tính.

### SCR-03/04 — Khám phá và bộ lọc

```text
Khám phá công thức
[Tìm món ăn, nguyên liệu…] [Bộ lọc]
[Tất cả] [Món mặn] [Món canh] [Món rau]
Bộ lọc đang áp dụng                       Xóa lọc
Số kết quả
Danh sách thẻ món ngang
Thanh điều hướng bốn tab
```

- Tìm kiếm là một phần của tab Khám phá; chưa cần tạo tab Tìm kiếm riêng.
- Danh mục món chọn một; các bộ lọc khác chọn theo schema được chốt.
- Sheet dự kiến gồm thời gian, độ khó, nhóm vị/nguyên liệu nếu fixture có thuộc tính tương ứng. Không tạo chip vị chỉ để giống ảnh.
- Sheet giữ lựa chọn nháp; Áp dụng cập nhật kết quả, đóng không áp dụng giữ bản cũ, Đặt lại xóa lựa chọn nháp.
- Các điều kiện khác nhóm kết hợp AND; lựa chọn nhiều giá trị trong cùng nhóm dùng OR, trừ khi UX được chốt khác.
- Bộ lọc tạm không tự ghi vào khẩu vị lâu dài. Có thể cung cấp thao tác “Dùng khẩu vị đã lưu” rõ ràng ở đợt cá nhân hóa.
- Có loading, rỗng do dữ liệu, không kết quả và lỗi với hành động tương ứng.

### SCR-05 — Chi tiết công thức

```text
Ảnh món lớn                         Back / Lưu
Tên món
Nhóm món · mô tả ngắn
[Thời gian] [Độ khó] [Khẩu phần]
Vì sao phù hợp? — chỉ có khi đủ dữ liệu
[Nguyên liệu] [Cách làm] [Mẹo]
Nguyên liệu + lượng + đơn vị
Các bước nấu được đánh số
Mẹo nếu có nội dung
```

- Bản đầu một ảnh; không hiển thị “1/6” khi chỉ có một ảnh.
- Dùng bookmark nhất quán cho hành động lưu ở cả thẻ và chi tiết. Chưa tách thêm khái niệm “yêu thích” riêng.
- Chưa hiển thị rating, lượt lưu hoặc nút chia sẻ khi chưa có dữ liệu/hành vi hỗ trợ.
- Các nhãn section cuộn tới vị trí tương ứng, không giấu hướng dẫn sau nhiều thao tác.
- Nếu cần CTA dưới màn hình, dùng “Xem cách làm” để cuộn đến hướng dẫn; chỉ dùng “Bắt đầu nấu” khi SCR-11 tồn tại.
- Khẩu phần bản đầu là thông tin. Chưa thêm nút +/- cho tới khi xử lý được lượng “vừa đủ”, đơn vị và làm tròn.
- Đọc công thức được kể cả chưa lưu. Back giữ truy vấn/vị trí cuộn của màn hình trước.

### SCR-06 — Sổ tay

Đã triển khai UI mẫu ngày 09/12/2026: tiêu đề “Sổ tay của tôi”, số món đã lưu, tìm theo tên/nguyên liệu, danh sách dùng thẻ chung và bỏ lưu kèm Hoàn tác. Tách trạng thái chưa lưu món với không có kết quả tìm kiếm. Tìm kiếm giữ khi đọc chi tiết/quay lại hoặc chuyển tab. Snackbar hỗ trợ chữ lớn và gộp các món vừa bỏ liên tiếp. Dữ liệu vẫn ở Compose state; chưa có bộ sưu tập hoặc persistence.

Khi làm bộ sưu tập ở đợt 4:

```text
Sổ tay của tôi                        Tạo mới
[Đã lưu] [Bộ sưu tập]
Đã lưu: từng công thức
Bộ sưu tập: ảnh bìa + tên nhóm + số món
```

- Không đặt thẻ nhóm trong tab Đã lưu như ảnh tham khảo.
- Lưới bộ sưu tập hai cột khi đủ rộng; một cột khi chữ lớn hoặc màn hình hẹp.
- Một món có thể thuộc nhiều nhóm. Xóa nhóm không xóa món trong thư viện chung; chính sách quan hệ giữa bỏ lưu và membership phải chốt trước triển khai.
- Menu ba chấm chỉ xuất hiện khi có thao tác thực tế như đổi tên/xóa.

### SCR-07/08 — Cá nhân và khẩu vị

Đã triển khai bản UI mẫu ngày 10/12/2026: thẻ khách, lối vào auth, Sổ tay kèm số món, trạng thái khẩu vị rỗng/đã chọn, giới thiệu app. Màn khẩu vị riêng có ba nhóm tùy chọn, Lưu, bỏ chọn tất cả, xác nhận rời màn khi có thay đổi; giữ bản nháp qua saved-state restoration. Chưa có cá nhân hóa món hoặc lưu trữ lâu dài.

Cá nhân gồm tên/ảnh hoặc trạng thái khách, lối vào “Khẩu vị của tôi”, thông tin ứng dụng và truy cập auth. Không hiển thị dữ liệu tài khoản giả như phiên đang hoạt động.

Màn hình khẩu vị chia nhóm nhỏ: mức ăn cay, nhóm món thích, nguyên liệu muốn tránh. Chọn mức dùng nhãn rõ; không chỉ dùng các chip “mặn/ngọt/béo” mà thiếu ý nghĩa mức độ.

Nút Lưu chỉ cập nhật khi người dùng xác nhận; Back có thay đổi chưa lưu cho chọn tiếp tục sửa hoặc bỏ thay đổi. Gợi ý trên Trang chủ dùng bản đã lưu, không dùng bản nháp.

## 6. Hệ thống thành phần cần chuẩn bị

Tái sử dụng theme, font, button, field và divider đã có. Bổ sung theo nhu cầu thực tế:

| Thành phần | Dùng ở đâu | Trạng thái cần thiết kế |
|---|---|---|
| MainBottomBar | Bốn tab chính | Đang chọn, chữ dài, font lớn |
| RecipeListItem | Trang chủ, Khám phá, Đã lưu | Lưu/chưa lưu, ảnh lỗi, tên dài |
| FeaturedMealCard | Trang chủ | Chữ trên ảnh, ảnh thiếu, CTA |
| RecipeMetadata | Thẻ và chi tiết | Thiếu thời gian/độ khó, nhiều dòng |
| CategoryChip / FilterChip | Khám phá | Chọn, bỏ chọn, nhiều chip, vùng chạm |
| TasteSummary | Trang chủ, Cá nhân | Chưa chọn, đã chọn, nội dung dài |
| SectionHeader | Các danh sách | Có/không hành động, xuống dòng |
| IngredientRow / CookingStep | Chi tiết | Dòng dài, lượng tùy chọn, đánh dấu nếu hỗ trợ |
| EmptyState / ErrorState / Skeleton | Mọi màn hình dữ liệu | Rỗng, lỗi, tải và retry |
| FilterSheet | Khám phá | Bản nháp, áp dụng, đặt lại và bàn phím |

Các card dùng bo 20–24dp và khoảng cách 8/12/16/24/32dp. Chỉ dùng Lora cho một số tiêu đề và tên món lớn ở Chi tiết; danh sách dùng Be Vietnam Pro để đọc nhanh.

## 7. Dữ liệu và tài nguyên phải chuẩn bị trước UI chi tiết

- Bộ mẫu khoảng 8–12 món với ID, tên, nhóm món, thời gian, khẩu phần, nguyên liệu, bước nấu và đường dẫn ảnh; đây là quy mô đề xuất.
- Mỗi món dùng cùng dữ liệu ở tất cả màn hình. Ví dụ nhóm nội dung: thịt kho trứng, canh rau ngót tôm, rau muống xào tỏi và món đậu hũ.
- Một ảnh bữa cơm cho hero, ảnh từng món đủ rõ để crop vuông và 4:3. Chuẩn bị nguồn và quyền sử dụng trước khi đưa vào sản phẩm.
- Không giả định các ảnh đính kèm đã có quyền dùng như ảnh món độc lập.
- Fixture cần có tên dài, món thiếu ảnh, nguyên liệu “vừa đủ”, nhiều bước và danh sách rỗng.
- Nếu lọc theo vị, bổ sung schema tag vị và quy tắc đối sánh; DATA_MODEL hiện mới có tag chung và mức cay của hồ sơ, chưa đủ cho mọi chip trong ảnh.
- Bộ sưu tập cá nhân cần owner và membership riêng; Collection hiện trong DATA_MODEL chủ yếu là nhóm biên tập. Không dùng hai khái niệm thay nhau mà không cập nhật schema.

## 8. Thứ tự thực hiện sau khi chốt kế hoạch

### Bước A — Wireframe và phạm vi, trước code

Đầu ra: sơ đồ bốn tab, wireframe xám cho Trang chủ/Khám phá/Chi tiết/Đã lưu, khung Cá nhân/Khẩu vị, cùng đường đi của mỗi CTA. Chọn 2–3 món mẫu để kiểm tra độ dài nội dung.

Kiểm tra: Trang chủ có khác vai trò Khám phá; người dùng tìm được món đã lưu; hành động lưu nhất quán; không có nút chưa có đích đến. Chốt bốn tab và cách vào bằng khách tại bước này.

### Bước B — Thiết kế chi tiết một cặp màn hình

Ưu tiên **Trang chủ + Chi tiết công thức**, kèm một thẻ món dùng chung. Cặp này xác lập chất lượng ảnh, typography, metadata, tỷ lệ card và chiều dài nội dung trước khi mở rộng toàn bộ app.

Đầu ra: bố cục có màu, trạng thái ảnh thiếu/chưa có khẩu vị và quy cách component. Chưa cần backend.

### Bước C — Khi được yêu cầu triển khai UI

1. Khung điều hướng + fixture + thành phần chung + Trang chủ.
2. Chi tiết → thao tác lưu; Khám phá → tìm kiếm/bộ lọc trên cùng fixture.
3. Sổ tay → trạng thái lưu đồng nhất; Cá nhân → chỉnh khẩu vị.
4. Kiểm tra toàn bộ luồng, chữ lớn, lỗi/rỗng và dữ liệu qua vòng đời.
5. Sau đó mới mở rộng bộ sưu tập, gợi ý chuyên biệt hoặc chế độ nấu.

Bản thử UI cần thao tác hoạt động trong memory. Persistence là mốc riêng: phải nối lưu trữ và thử mở lại app trước khi tuyên bố dữ liệu được giữ lâu dài.

## 9. Những điểm cần chốt trước khi code

| Điểm | Phương án đề xuất |
|---|---|
| Điều hướng | Bốn tab và nút Bếp AI ở giữa theo yêu cầu cập nhật; mở hội thoại mẫu, chưa kết nối AI |
| Truy cập nội dung | Cho khám phá bằng khách, auth tiếp tục là luồng riêng |
| Lưu và yêu thích | Một hành động Lưu với bookmark; chưa tách hai hệ thống |
| Tìm kiếm | Nằm trong Khám phá, không thêm tab riêng |
| Chi tiết | Nội dung cuộn theo section; chưa có cooking mode |
| Sổ tay | Món đã lưu trước; bộ sưu tập cá nhân sau |
| Nguồn ảnh | Chuẩn bị bộ ảnh riêng; chưa tạo hoặc tải ở bước lập kế hoạch |

Các phương án trên là khuyến nghị, chưa phải phê duyệt mở rộng phạm vi. Bước tiếp theo nên là **wireframe các màn hình chính**, sau đó chốt thiết kế Trang chủ + Chi tiết trước khi viết Compose.

## 10. Tiêu chí đánh giá phương án

- Phù hợp nhận diện hiện có, gợi cảm giác sổ tay nấu ăn Việt.
- Phân biệt rõ cảm hứng, tìm kiếm, món đã lưu và sở thích.
- Mọi CTA có đích đến, mọi con số và nhãn cá nhân hóa có nguồn dữ liệu.
- Có phương án khi chưa có khẩu vị, chưa lưu món, thiếu ảnh hoặc không tìm thấy kết quả.
- Nội dung vẫn đọc và thao tác được ở màn hình hẹp, font 200%, có system bar/bàn phím.
- Tài liệu dữ liệu, luồng, roadmap và mã yêu cầu được cập nhật sau khi lựa chọn điều hướng được chốt.
