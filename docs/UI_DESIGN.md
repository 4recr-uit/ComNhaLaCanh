# Đặc tả thiết kế giao diện — Cơm Nhà Lá Cành

Phiên bản: 1.0 · Ngày: 06/12/2026  
Nền tảng: Android · Công nghệ giao diện: Kotlin, Jetpack Compose, Material Design 3  
Trạng thái: Định hướng thương hiệu đã được cung cấp; cấu trúc màn hình bên dưới là đề xuất cho giai đoạn làm UI.

Tài liệu liên quan: [Mục lục dự án](README.md), [Yêu cầu sản phẩm](PRODUCT_REQUIREMENTS.md), [Luồng sử dụng](USER_FLOWS.md), [Kế hoạch kiểm thử](TESTING.md).

Mốc triển khai 06/12/2026: theme sáng, font cục bộ, các thành phần auth và ba màn hình xác thực mẫu đã có. Những màn hình công thức, điều hướng ba tab và tiêu chí nghiệm thu chưa được đánh dấu vẫn là mục tiêu thiết kế, không phải xác nhận tính năng đã hoàn thành.

## 1. Mục đích và phạm vi

Tài liệu này chuyển định hướng hình ảnh thành các quy tắc có thể áp dụng khi thiết kế, viết Compose và đánh giá giao diện. Đây là nguồn tham chiếu chung cho màu sắc, chữ, bố cục, thành phần, hình ảnh và trạng thái tương tác của ứng dụng.

Mục tiêu trải nghiệm: **một cuốn sổ tay nấu ăn hiện đại, ấm cúng, giúp mỗi người tìm được bữa cơm hợp khẩu vị của mình**.

Giai đoạn đầu ưu tiên giao diện sáng, dữ liệu mẫu nhất quán và các luồng tương tác có thể trải nghiệm được. Tài liệu chưa xác lập yêu cầu backend, tài khoản, thuật toán đề xuất hoặc toàn bộ phạm vi sản phẩm. Các màn hình và luồng được đề xuất có thể điều chỉnh khi chốt chức năng.

Các quyết định nền tảng:

- Dùng phong cách **Warm Organic Minimalism**, lấy cảm hứng từ bữa cơm gia đình Việt Nam.
- Dùng bảng màu thương hiệu ở mục 4, thay cho bảng màu sơ bộ từng đề xuất trong trao đổi.
- Dùng Be Vietnam Pro cho giao diện; Lora cho một số tiêu đề biên tập.
- Tùy biến Material 3 bằng màu, chữ, hình khối và hình ảnh của thương hiệu.
- Ưu tiên nội dung công thức, khám phá món ăn, lưu món và khẩu vị cá nhân.
- Chế độ tối, máy tính bảng và các chức năng mở rộng được thiết kế riêng khi đưa vào phạm vi; không coi bản sáng này là đặc tả hoàn chỉnh cho chúng.

## 2. Tính cách thương hiệu và nguyên tắc trải nghiệm

| Đặc tính | Biểu hiện trên giao diện |
|---|---|
| Ấm áp, gần gũi | Nền kem, nâu đất, lời dẫn tự nhiên, ảnh bữa cơm quen thuộc |
| Mộc mạc nhưng hiện đại | Chất liệu gỗ và gốm nằm trong ảnh; bố cục UI gọn và rõ |
| Tự nhiên, mềm mại | Góc bo vừa phải, đường cong hữu cơ dùng có chủ đích |
| Chân thực | Món ăn có thể nấu tại nhà, nguyên liệu và hướng dẫn cụ thể |
| Tinh giản, chỉn chu | Ít màu cạnh tranh, khoảng thở tốt, phân cấp chữ nhất quán |
| Hiểu khẩu vị | Cho phép chọn và sửa sở thích; diễn đạt rõ lý do gợi ý khi có dữ liệu |

Mỗi màn hình phải trả lời rõ ba câu hỏi: người dùng đang xem gì, có thể làm gì và hành động tiếp theo là gì. Mỗi vùng nội dung chỉ nên có một điểm nhấn chính.

Ưu tiên cảm giác khám phá và nấu ăn. Không dùng giỏ hàng, phí giao hàng, huy hiệu giảm giá hoặc nút đặt món làm ngôn ngữ thị giác chủ đạo. Không lấy vòng calo, biểu đồ dinh dưỡng hoặc giao diện hội thoại AI làm trung tâm trải nghiệm.

## 3. Logo và tài sản thương hiệu

Logo hiện có: [`app/src/main/res/drawable-nodpi/logo.png`](../app/src/main/res/drawable-nodpi/logo.png).

Logo thể hiện bát cơm, rau lá và làn hơi mang hình trái tim. Cam vàng tạo sự ấm áp; nâu gợi chất liệu mộc; xanh lá bổ sung cảm giác tự nhiên. Đây là cơ sở hình ảnh cho hệ thống thiết kế.

Quy tắc sử dụng:

- Giữ nguyên tỉ lệ ảnh, màu sắc và toàn bộ hình vẽ; dùng chế độ hiển thị tương đương `ContentScale.Fit`.
- Ảnh hiện có nền kem. Khi đặt trên nền khác, kiểm tra viền nền của ảnh; không giả định đây là ảnh trong suốt.
- Chừa khoảng thở quanh vùng hình vẽ tối thiểu khoảng 12% cạnh ngắn của vùng logo nhìn thấy. Đây là quy tắc tạm thời, chưa phải quy chuẩn nhận diện chính thức.
- Dùng logo ở màn hình chào hoặc phần giới thiệu; không lặp logo lớn trên mọi màn hình.
- Ở kích thước nhỏ, ưu tiên tên ứng dụng bằng chữ nếu chi tiết logo khó đọc.
- File hiện tại là tài nguyên hiển thị trong UI. Biểu tượng launcher và splash hệ thống cần bộ tài nguyên riêng, có kiểm tra vùng an toàn và khả năng bị cắt; không đổi trực tiếp mọi icon launcher sang ảnh này.
- Không tự cắt nền, vẽ lại, thêm chữ vào ảnh hoặc đổi màu logo khi chưa có yêu cầu.

Trong Compose, tài nguyên này được tham chiếu bằng `R.drawable.logo`.

## 4. Hệ thống màu

### 4.1. Bảng màu thương hiệu đã chốt

| Token đề xuất | Tên màu | HEX | Vai trò |
|---|---|---|---|
| `BrandTerracotta` | Terracotta Brown | `#A65A28` | Hành động chính, chỉ báo đang chọn, điểm nhấn thương hiệu |
| `BrandTangerine` | Warm Tangerine | `#EA902F` | Điểm nhấn phụ, minh họa, vùng nhấn nhỏ |
| `BrandOlive` | Olive Green | `#82952F` | Chi tiết thiên nhiên, minh họa, dấu hiệu lựa chọn có nhãn |
| `BrandHoney` | Golden Honey | `#F5BC65` | Nền nhãn nổi bật, mảng màu ấm nhẹ |
| `BackgroundCream` | Warm Cream | `#FAF4EC` | Nền trang, nền thẻ chính |
| `SurfaceBeige` | Soft Beige | `#EEE3D3` | Nhóm nội dung, ô tìm kiếm, nền thẻ phụ |
| `TextCocoa` | Dark Cocoa | `#3D2B20` | Tiêu đề, nội dung chính, biểu tượng cần dễ nhận biết |
| `TextMutedBrand` | Muted Brown | `#8A7867` | Màu phụ thương hiệu, có giới hạn tương phản |

Nền kem và beige chiếm phần lớn diện tích. Nâu đất định hướng thao tác; cam, olive và mật ong xuất hiện có chọn lọc. Tránh biến mỗi thẻ thành một mảng màu bão hòa khác nhau.

### 4.2. Token chức năng bổ sung

Các token sau là đề xuất triển khai, không thay thế mã màu gốc:

| Token đề xuất | HEX | Mục đích |
|---|---|---|
| `TextSecondary` | `#736150` | Nội dung phụ cỡ nhỏ, thời gian nấu, mô tả, nhãn ô nhập |
| `OutlineStrong` | `#8A7867` | Viền chức năng hoặc biểu tượng khi đủ tương phản với nền thực tế |
| `StatusError` | `#A43D32` | Báo lỗi, luôn kèm chữ hoặc biểu tượng |

Lỗi không dùng màu cam thương hiệu. Thành công có thể dùng chi tiết olive cùng nhãn Cocoa; không mặc định chữ trắng trên nền olive. Các trạng thái đều cần kiểm tra cặp màu sau khi triển khai.

### 4.3. Ánh xạ Material 3 cho bản sáng

| Vai trò Material 3 | Token / màu |
|---|---|
| `primary` / `onPrimary` | `BrandTerracotta` / `BackgroundCream` |
| `primaryContainer` / `onPrimaryContainer` | `SurfaceBeige` / `TextCocoa` |
| `secondary` / `onSecondary` | `BrandTangerine` / `TextCocoa` |
| `secondaryContainer` / `onSecondaryContainer` | `SurfaceBeige` / `TextCocoa` |
| `tertiary` / `onTertiary` | `BrandHoney` / `TextCocoa` |
| `background`, `surface` | `BackgroundCream` |
| `surfaceVariant` | `SurfaceBeige` |
| `onBackground`, `onSurface` | `TextCocoa` |
| `onSurfaceVariant` | `TextSecondary` |
| `outline` | `OutlineStrong` |
| `error` / `onError` | `StatusError` / `BackgroundCream` |
| `surfaceTint` | `BrandTerracotta`; hạn chế elevation màu để giữ nền ổn định |

Olive là token bổ sung cho thương hiệu; không bắt buộc gán vào một vai trò Material nếu cặp màu chữ không phù hợp. Các vai trò surface container và inverse chưa liệt kê phải được khai báo, kiểm tra khi thành phần tương ứng được dùng; không để màu tím mặc định lọt vào giao diện.

Mặc định tắt dynamic color để màu hình nền thiết bị không thay bảng màu thương hiệu. Trong phạm vi bản sáng đầu tiên, áp dụng theme sáng nhất quán. Nếu hỗ trợ chế độ tối sau này, cần bảng màu và đánh giá tương phản riêng.

### 4.4. Tương phản và cách dùng thực tế

Quy ước dự án: chữ cần đọc đạt tối thiểu **4,5:1**, kể cả nội dung phụ. Chỉ tiêu này dựa trên ngưỡng chữ thông thường của [WCAG 2.2 — Contrast Minimum](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum/).

Các tỉ lệ dưới đây được tính từ mã HEX, làm tròn hai chữ số, ở độ đục 100%:

| Cặp màu chữ / nền | Tỉ lệ | Kết luận cho chữ thông thường |
|---|---|---|
| Cocoa / Cream | 12,28:1 | Dùng được |
| Cocoa / Beige | 10,58:1 | Dùng được |
| Cream / Terracotta | 4,67:1 | Dùng được cho nút chính |
| Terracotta / Cream | 4,67:1 | Dùng được cho liên kết, nhãn |
| Terracotta / Beige | 4,03:1 | Không dùng cho chữ nhỏ |
| Cocoa / Tangerine | 5,45:1 | Dùng được |
| Trắng / Tangerine | 2,46:1 | Không dùng |
| Cocoa / Honey | 7,84:1 | Dùng được |
| Muted Brown / Cream | 3,87:1 | Không dùng cho nội dung phụ cỡ nhỏ |
| Muted Brown / Beige | 3,34:1 | Không dùng cho nội dung phụ cỡ nhỏ |
| Olive / Cream | 3,06:1 | Không dùng cho chữ nhỏ |
| Cocoa / Olive | 4,02:1 | Không dùng cho chữ nhỏ |

Không hạ opacity của chữ phụ để tạo độ nhẹ; dùng `TextSecondary`. Chữ trên ảnh cần nền đặc hoặc lớp phủ đã kiểm tra tương phản với ảnh thực tế. Ưu tiên đặt tiêu đề dưới ảnh để giữ độ dễ đọc.

## 5. Typography

### 5.1. Vai trò font

- **Be Vietnam Pro:** điều hướng, nút, ô nhập, tên món, thông tin công thức và toàn bộ nội dung hướng dẫn.
- **Lora:** tiêu đề chào, tiêu đề bộ sưu tập hoặc câu dẫn biên tập. Mỗi màn hình thường chỉ cần một tiêu đề Lora nổi bật.
- Không dùng Lora cho nút, nhãn nhỏ hoặc đoạn hướng dẫn nấu ăn dài.

Font được cung cấp dưới dạng tài nguyên cục bộ trong `res/font` để giao diện không phụ thuộc việc tải font khi mở ứng dụng. Bản hiện tại đã có Be Vietnam Pro và các instance tĩnh từ Lora; xem [nguồn và giấy phép](licenses/FONT_SOURCES.md). Khi bổ sung hoặc thay font, lưu giấy phép đi kèm và kiểm tra bộ ký tự tiếng Việt thực tế; không coi fallback hệ thống là bản thiết kế hoàn tất.

### 5.2. Thang chữ đề xuất

Kích thước và chiều cao dòng dùng `sp`, không dùng `dp` cho chữ.

| Kiểu | Font | Cỡ / dòng | Độ đậm | Ứng dụng |
|---|---|---|---|---|
| Editorial large | Lora | 30 / 39 | 600 | Tiêu đề màn hình chào, vùng mở đầu |
| Editorial medium | Lora | 24 / 32 | 600 | Tiêu đề bộ sưu tập |
| Screen title | Be Vietnam Pro | 24 / 32 | 600 | Tiêu đề màn hình thông thường |
| Section title | Be Vietnam Pro | 20 / 28 | 600 | Tên nhóm nội dung |
| Card title | Be Vietnam Pro | 18 / 26 | 600 | Tên món trong thẻ lớn |
| Body | Be Vietnam Pro | 16 / 24 | 400 | Mô tả, nguyên liệu, bước nấu |
| Supporting | Be Vietnam Pro | 14 / 22 | 400 | Thông tin phụ, chú thích |
| Label | Be Vietnam Pro | 14 / 20 | 600 | Nút và chip |
| Small label | Be Vietnam Pro | 12 / 18 | 500 | Nhãn điều hướng ngắn |

Giữ letter spacing gần mặc định, tránh giãn chữ tiêu đề hoặc viết hoa toàn bộ các câu dài. Không dùng chữ dưới 12sp để chứa thông tin thiết yếu.

Kiểm tra các chuỗi có dấu như “Cơm Nhà Lá Cành”, “Bữa cơm chiều”, “Đậu hũ sốt cà chua”, “Nguyên liệu” và “Khẩu vị của bạn”. Không để dấu bị cắt ở mép trên hoặc dưới.

## 6. Bố cục, khoảng cách và hình khối

### 6.1. Nhịp khoảng cách

| Token | Giá trị | Mục đích |
|---|---|---|
| `spaceXs` | 4dp | Biểu tượng và chi tiết sát nhau |
| `spaceSm` | 8dp | Khoảng cách trong nhóm nhỏ |
| `spaceMd` | 12dp | Khoảng cách giữa chip, metadata |
| `spaceLg` | 16dp | Padding thẻ, khoảng cách khối liên quan |
| `spaceXl` | 24dp | Lề nội dung chuẩn, khoảng cách nhóm |
| `space2xl` | 32dp | Tách các phần lớn |
| `space3xl` | 48dp | Khoảng thở vùng chào hoặc kết màn hình |

Màn hình điện thoại dùng lề ngang 24dp; có thể giảm còn 16dp khi chiều rộng khả dụng dưới 360dp. Danh sách giữ cùng trục lề với tiêu đề. Thanh nội dung cố định cần tính system bar inset và khoảng đệm cuối danh sách.

Với cửa sổ rộng, giới hạn chiều rộng vùng đọc công thức khoảng 680dp và căn giữa. Không kéo một dòng hướng dẫn dài hết màn hình. Lưới có thể tăng số cột theo không gian thực tế; kiểm tra độ rộng thẻ và font scale trước khi tăng cột.

### 6.2. Hình dạng và chiều sâu

- Thẻ công thức: bo 20dp; ảnh trong thẻ theo đúng biên bo của thẻ.
- Khối mở đầu hoặc bộ sưu tập lớn: bo 24dp.
- Ô nhập và nút: bo 16dp.
- Chip: dạng viên thuốc; vùng chạm vẫn tối thiểu 48dp.
- Sheet: bo hai góc trên 28dp.
- Đường cong hữu cơ chỉ dùng ở minh họa hoặc nền phụ, không làm méo vùng đọc và vùng chạm.
- Elevation thường 0–2dp; chỉ dùng bóng khi cần tách lớp. Sheet hoặc nội dung nổi có thể cao hơn, nhưng không tạo bóng đậm quanh mọi thẻ.
- Viền trang trí dùng ít và nhẹ. Viền là dấu hiệu duy nhất của ô nhập hoặc trạng thái phải đủ nhận biết.

## 7. Ảnh món ăn, minh họa và biểu tượng

### 7.1. Ảnh món ăn

Phong cách ảnh: ánh sáng tự nhiên ấm, màu thực phẩm chân thực, bố cục như một trang sách nấu ăn. Bối cảnh có thể gồm bàn gỗ, bát gốm, khăn vải và rau thơm; đạo cụ hỗ trợ món ăn thay vì lấn át món chính.

- Ảnh nổi bật dùng tỉ lệ 4:3; ảnh thẻ danh sách lớn có thể dùng 3:2; thumbnail dùng 1:1.
- Dùng crop nhất quán trong cùng loại thành phần, ưu tiên giữ trọn phần nhận diện của món.
- Không kéo giãn ảnh hoặc đặt ảnh chất lượng thấp vào khối lớn.
- Tránh màu quá bão hòa, ánh sáng lạnh, chữ quảng cáo hoặc watermark trong ảnh.
- Giữ món ăn là điểm thu hút chính; không cần trang trí nền bằng texture gỗ bên ngoài ảnh.
- Khi chưa có ảnh, dùng placeholder beige cùng biểu tượng món ăn và tên món; không để ô trống mất kích thước.
- Ảnh mẫu phải gắn đúng tên món và có nguồn, quyền sử dụng phù hợp khi đưa vào sản phẩm.

### 7.2. Minh họa và icon

Minh họa thân thiện dùng ở onboarding và trạng thái rỗng, lấy ngôn ngữ màu từ logo. Không tạo thêm mascot hoặc nhiều phong cách minh họa cạnh tranh trong giai đoạn đầu.

Icon giao diện dùng một bộ nét bo tròn nhất quán, thường 24dp trong vùng chạm 48dp. Trạng thái chọn có thể dùng icon đặc, nền nhấn và nhãn; không chỉ đổi màu. Không dùng emoji thay cho icon chức năng chính.

## 8. Hệ thống thành phần tái sử dụng

Tên thành phần dưới đây là quy ước đề xuất khi triển khai Compose.

| Thành phần | Đặc tả chính | Hành vi và trạng thái |
|---|---|---|
| `BrandPrimaryButton` | Nền Terracotta, chữ Cream, cao tối thiểu 52dp, padding ngang 24dp | Normal, pressed, focused, disabled, loading; loading giữ kích thước nút và chặn gửi lặp |
| `BrandSecondaryButton` | Nền Beige, chữ Cocoa, bo 16dp | Hành động phụ; không cạnh tranh với nút chính |
| `BrandTextButton` | Chữ Terracotta trên Cream, vùng chạm 48dp | Dùng cho “Xem tất cả”, “Bỏ qua”; trên Beige dùng Cocoa hoặc cặp màu đã kiểm tra |
| `RecipeCard` | Ảnh trên, tên món, thời gian và độ khó dưới ảnh; padding nội dung 16dp | Chạm thẻ mở chi tiết; nút lưu là thao tác riêng, không đồng thời mở thẻ |
| `RecipeListItem` | Ảnh vuông khoảng 88dp, tên món và metadata bên cạnh | Dùng cho tìm kiếm và danh sách đã lưu; tăng chiều cao theo nội dung |
| `CollectionCard` | Ảnh lớn, tiêu đề biên tập và lời dẫn ngắn bên dưới | Một vùng bấm rõ; không xếp nhiều lớp chữ lên ảnh |
| `TasteChip` | Nền Beige, chữ Cocoa; chọn có dấu tick, nhãn trạng thái và viền hoặc nền nhấn | Hỗ trợ chọn và bỏ chọn; đủ vùng chạm; xuống dòng khi cần |
| `BrandSearchField` | Nền Beige, chữ Cocoa, placeholder `TextSecondary`, bo 16dp, cao tối thiểu 56dp | Có nhãn truy cập, xóa truy vấn, bàn phím tìm kiếm; không chỉ dựa vào placeholder |
| `SectionHeader` | Tiêu đề bên trái, hành động phụ tùy chọn bên phải | Khi chữ lớn hoặc tiêu đề dài, cho phép hành động xuống dòng |
| `RecipeMetadata` | Icon nhỏ cùng nhãn như “30 phút”, “Dễ” | Dùng `TextSecondary`; không biểu đạt chỉ bằng icon |
| `IngredientRow` | Tên nguyên liệu, lượng và đơn vị; checkbox nếu hỗ trợ đánh dấu | Đọc được toàn dòng; lượng không chồng lên tên nguyên liệu |
| `CookingStep` | Số bước rõ, nội dung 16sp, ảnh minh họa tùy chọn | Chiều cao theo nội dung; không cắt nội dung bước nấu |
| `BrandBottomBar` | Nền Cream, mục đang chọn có vùng Beige và nhấn Terracotta | Icon kèm nhãn; giữ trạng thái từng tab; tính navigation bar inset |
| `FeedbackState` | Minh họa hoặc icon nhỏ, tiêu đề, mô tả, hành động phù hợp | Dùng lại cho loading, rỗng, lỗi và mất kết nối |

Quy tắc bổ sung:

- Tên món trên thẻ hiển thị tối đa hai dòng khi cỡ chữ thông thường; màn hình chi tiết hiển thị đầy đủ. Ở font scale lớn cần cho phép tăng chiều cao hoặc đổi sang thẻ danh sách.
- Nút lưu có nhãn truy cập “Lưu món…” hoặc “Bỏ lưu món…”, trạng thái phản ánh ngay sau thao tác.
- Không giảm opacity toàn bộ thành phần disabled đến mức nội dung không đọc được; disabled cần có lý do khi người dùng có thể thắc mắc.
- Loading, lỗi và thay đổi trạng thái không làm bố cục nhảy mạnh.

## 9. Kiến trúc thông tin đề xuất

Phương án ba điểm đến dưới đây là đề xuất ban đầu. Bản Trang chủ mới đã chuyển sang bốn tab **Trang chủ · Khám phá · Sổ tay · Cá nhân**, với khẩu vị trong dialog. Xem [kế hoạch màn hình](UI_SCREEN_PLAN.md) cho phương án mới. Bảng sau được giữ làm ngữ cảnh chức năng ban đầu:

| Điểm đến | Mục đích | Nội dung chính |
|---|---|---|
| Khám phá | Tìm cảm hứng nấu ăn | Lời chào, tìm kiếm, gợi ý món, bộ sưu tập |
| Đã lưu | Trở lại công thức quan tâm | Danh sách món đã lưu, tìm trong danh sách khi cần |
| Khẩu vị | Xem và chỉnh sở thích | Món yêu thích, nguyên liệu muốn tránh, mức độ ăn cay hoặc ưu tiên đã chọn |

Tìm kiếm và chi tiết công thức mở từ các điểm đến này; chưa cần thêm tab riêng. Màn hình chi tiết ưu tiên nút quay lại và thao tác lưu, có thể ẩn thanh điều hướng dưới để tăng không gian đọc.

Luồng chính để dựng bản UI đầu tiên:

1. Mở ứng dụng → giới thiệu ngắn nếu là lần đầu → chọn khẩu vị hoặc bỏ qua → Khám phá.
2. Khám phá → chạm món → Chi tiết công thức → lưu món → xem trong Đã lưu.
3. Khám phá → nhập tìm kiếm → xem kết quả hoặc trạng thái không có kết quả → mở công thức.
4. Khẩu vị → sửa lựa chọn → lưu thay đổi → phản hồi rõ ràng; dùng lựa chọn để minh họa gợi ý trong bản mẫu.

Không bắt buộc đăng nhập để xem các màn hình mẫu. Những thao tác có trong bản UI phải hoạt động nhất quán bằng dữ liệu mẫu; không đặt nút chính chỉ để trang trí.

## 10. Đặc tả các màn hình ưu tiên

### 10.1. Giới thiệu và chọn khẩu vị

Mục tiêu: giới thiệu tinh thần ứng dụng và thu thập một vài lựa chọn hữu ích, không kéo dài bước bắt đầu.

- Một trang chào ngắn với logo, tiêu đề Lora “Bữa cơm nhà, theo vị của bạn” và mô tả bằng Be Vietnam Pro.
- Nút chính “Bắt đầu”, hành động phụ “Khám phá trước”. Không cần carousel nhiều trang ở bản đầu.
- Trang khẩu vị nhóm các lựa chọn thành những câu hỏi ngắn, ví dụ món thường thích, nguyên liệu muốn tránh và mức độ ăn cay.
- Lựa chọn là tùy chọn, có thể sửa ở tab Khẩu vị. Không mặc định người dùng đã cung cấp thông tin.
- Không có lựa chọn vẫn được tiếp tục; không trình bày sở thích như bảo đảm xử lý dị ứng hoặc chế độ ăn chuyên biệt.
- Khi bỏ qua, dùng lời chào trung tính thay vì khẳng định đã biết khẩu vị.

### 10.2. Khám phá

Thứ tự nội dung đề xuất từ trên xuống:

1. Tên thương hiệu nhỏ và tiêu đề “Hôm nay mình nấu gì?”; một điểm nhấn Lora ở phần đầu.
2. Ô tìm kiếm với gợi ý “Tìm món hoặc nguyên liệu”.
3. Nhóm chip ngắn như “Nhanh gọn”, “Món rau”, “Món quen”; không dàn thành nhiều hàng chiếm hết màn hình đầu.
4. Một khối món nổi bật với ảnh lớn, tên món, thời gian và lời dẫn ngắn.
5. Nhóm “Gợi ý cho bữa cơm hôm nay”; chỉ dùng “Hợp khẩu vị của bạn” khi đã có lựa chọn làm cơ sở.
6. Bộ sưu tập như “Bữa cơm chiều ấm bụng” hoặc “Những món rau dễ nấu”.

Ưu tiên một danh sách cuộn dọc. Chỉ dùng hàng cuộn ngang khi nhóm nội dung có lý do rõ ràng và thẻ tiếp theo còn lộ để báo hiệu có thể vuốt. Không tạo cảm giác bảng điều khiển dày đặc.

### 10.3. Tìm kiếm và kết quả

- Ô nhập luôn dễ nhận biết; giữ truy vấn sau khi mở công thức và quay lại.
- Khi chưa nhập, có thể hiển thị nhóm gợi ý đơn giản; không tự bịa lịch sử tìm kiếm.
- Kết quả dạng danh sách ảnh vuông, tên món, thời gian và độ khó.
- Bộ lọc bản đầu chỉ gồm những thuộc tính thật sự có trong dữ liệu mẫu; lựa chọn bộ lọc phải tác động đến kết quả hiển thị.
- Không có kết quả: giữ truy vấn, giải thích ngắn và cho phép xóa bộ lọc hoặc đổi từ khóa.
- Lỗi tải không dùng cùng thông điệp với không có kết quả.

### 10.4. Chi tiết công thức

Thứ tự nội dung:

1. Nút quay lại, tiêu đề ngắn nếu cần và thao tác lưu; các nút trên ảnh phải có nền đủ tương phản.
2. Ảnh món lớn 4:3.
3. Tên món đầy đủ, mô tả ngắn, thời gian nấu, độ khó và số khẩu phần.
4. Nhóm nguyên liệu có lượng và đơn vị rõ ràng.
5. Các bước nấu được đánh số, dễ đọc và có khoảng cách thoáng.
6. Ghi chú hoặc mẹo nhỏ, nếu có nội dung thực tế.

Nút lưu đặt ở vị trí dễ tìm và phản ánh trạng thái đã lưu. Nếu có checkbox nguyên liệu, trạng thái cần được giữ khi cuộn hoặc xoay màn hình. Bản đầu có thể chỉ hiển thị số khẩu phần; chỉ thêm tăng/giảm khẩu phần khi có quy tắc thay đổi lượng nguyên liệu đầy đủ.

Không thêm nút “Bắt đầu nấu” nếu chưa có trải nghiệm nấu theo bước tương ứng. Không thêm thời gian, đánh giá hoặc số lượt nấu chỉ để lấp chỗ trống.

### 10.5. Đã lưu

- Tiêu đề “Món đã lưu”, danh sách món và trạng thái lưu nhất quán với màn hình chi tiết.
- Trạng thái rỗng: “Giữ lại những món bạn muốn nấu”, mô tả ngắn và nút “Khám phá món ăn”.
- Bỏ lưu cập nhật danh sách; có thể dùng snackbar “Đã bỏ lưu món” kèm “Hoàn tác”.
- Khi chưa có tính năng bộ sưu tập cá nhân, không hiển thị nút tạo thư mục hoặc số lượng thư mục giả.

### 10.6. Khẩu vị

- Tiêu đề “Khẩu vị của bạn”, mô tả ngắn về tác dụng của các lựa chọn.
- Nhóm lựa chọn dùng lại thành phần từ onboarding; hỗ trợ trạng thái chưa chọn.
- Khi có thay đổi, nút “Lưu khẩu vị” thể hiện rõ; báo “Đã cập nhật khẩu vị” sau khi lưu thành công.
- Nếu quay lại khi có chỉnh sửa chưa lưu, cho phép tiếp tục sửa hoặc bỏ thay đổi bằng một xác nhận ngắn, chỉ xuất hiện khi cần.
- Không yêu cầu thêm thông tin cá nhân không phục vụ luồng hiện tại.

## 11. Trạng thái giao diện và phản hồi

| Trạng thái | Cách thể hiện | Hành động |
|---|---|---|
| Tải lần đầu | Skeleton Beige theo cấu trúc thật, hoặc tiến trình đơn giản | Không để màn hình trắng; tránh chuyển động nhấp nháy mạnh |
| Tải thêm | Chỉ báo ở cuối danh sách, giữ nội dung đang đọc | Không thay toàn bộ danh sách bằng loading |
| Chưa có nội dung | Lời giải thích thân thiện, minh họa nhỏ | Đưa ra bước tiếp theo phù hợp |
| Không có kết quả | Nhắc lại truy vấn hoặc bộ lọc liên quan | Đổi từ khóa, xóa bộ lọc |
| Mất kết nối | Giữ nội dung đã có nếu có thể, hiển thị thông báo gọn | “Thử lại”; không giả thông báo thành công |
| Lỗi thao tác | Thông điệp gần nơi xảy ra lỗi hoặc snackbar phù hợp | Giữ dữ liệu đã nhập, cho thử lại |
| Thành công | Thay đổi trạng thái trực tiếp, thông báo ngắn khi cần | Không chặn người dùng bằng dialog chúc mừng |
| Ảnh không tải được | Giữ tỉ lệ khối ảnh, placeholder Beige và tên món | Vẫn cho đọc nội dung còn lại |

Bản UI dùng dữ liệu mẫu cần có cách xem các trạng thái rỗng, loading và lỗi khi kiểm tra, chẳng hạn qua Compose Preview. Không cần mô phỏng lỗi ngẫu nhiên trong trải nghiệm thông thường.

## 12. Nội dung và giọng điệu

Dùng tiếng Việt tự nhiên, nhẹ nhàng, rõ việc. Tên thương hiệu luôn viết “Cơm Nhà Lá Cành”. Viết hoa đầu câu; tránh toàn bộ chữ in hoa, quá nhiều dấu chấm than hoặc lời hứa khoa trương.

| Ngữ cảnh | Nội dung mẫu |
|---|---|
| Tiêu đề khám phá | “Hôm nay mình nấu gì?” |
| Lời dẫn bộ sưu tập | “Một vài món quen cho bữa cơm chiều.” |
| Tìm kiếm | “Tìm món hoặc nguyên liệu” |
| Chưa có món lưu | “Giữ lại những món bạn muốn nấu” |
| Không tìm thấy | “Chưa tìm thấy món phù hợp. Bạn thử từ khóa khác nhé.” |
| Lỗi tải | “Chưa tải được công thức. Bạn thử lại nhé.” |
| Lưu thành công | “Đã lưu món vào sổ tay” |

Thông tin công thức ưu tiên dễ hiểu: “30 phút”, “2 người ăn”, “Dễ”, đơn vị nguyên liệu nhất quán. Không hiển thị phần trăm “hợp khẩu vị” hoặc lý do cá nhân hóa nếu chưa có dữ liệu và quy tắc hỗ trợ.

## 13. Khả năng tiếp cận và thích ứng

- Vùng chạm của thành phần tương tác tối thiểu **48 × 48dp**, theo [hướng dẫn accessibility của Compose](https://developer.android.com/develop/ui/compose/accessibility/api-defaults). Icon có thể nhỏ hơn vùng chạm, nhưng vùng chạm không được chồng lên thao tác lân cận.
- Áp dụng quy tắc tương phản ở mục 4.4; thông tin không chỉ được phân biệt bằng màu.
- Có nhãn và trạng thái cho TalkBack: nút lưu, chip đã chọn, checkbox nguyên liệu và điều hướng. Ảnh trang trí không đọc lặp lại tên món ở ngay bên cạnh.
- Trật tự focus theo trình tự đọc; thẻ và nút lưu bên trong phải là các thao tác có thể phân biệt được.
- Chữ dùng `sp`, vùng chứa theo nội dung. Kiểm tra font scale ít nhất ở 100%, 130% và 200%; không cắt nút, tiêu đề hoặc hướng dẫn nấu ăn.
- Kiểm tra chiều rộng 320dp, 360dp và 411dp, cùng một cửa sổ rộng khoảng 800dp. Đây là kích thước kiểm tra, không phải danh sách thiết bị bắt buộc.
- Tôn trọng status bar, navigation bar và bàn phím; focus ô nhập không làm nút hoặc kết quả quan trọng bị che.
- Khi xoay hoặc thay đổi kích thước cửa sổ, giữ truy vấn, lựa chọn và vị trí nội dung phù hợp. Không khóa hướng chỉ để tránh xử lý bố cục.
- Chuyển động ngắn, nhẹ, thường khoảng 150–250ms cho phản hồi; không dùng hiệu ứng nảy lớn hoặc trang trí liên tục. Tôn trọng thiết lập giảm chuyển động hoặc tắt animation khi áp dụng được.

## 14. Quy ước triển khai trong dự án

Cấu trúc dưới đây là hướng tổ chức khi bắt đầu viết UI, chưa yêu cầu tạo trước toàn bộ thư mục:

```text
docs/
  UI_DESIGN.md
app/src/main/
  java/com/example/comnhalacanh/
    MainActivity.kt
    ui/
      theme/          # Color, Type, Shape và theme thương hiệu
      components/     # Nút, thẻ món, chip, header, feedback dùng lại
      screens/        # Khám phá, chi tiết, tìm kiếm, đã lưu, khẩu vị
      navigation/     # Các điểm đến và hành vi quay lại
    data/
      sample/         # Công thức và lựa chọn mẫu phục vụ dựng UI
  res/
    drawable-nodpi/
      logo.png
    font/             # Font và giấy phép khi được bổ sung
    values/
      strings.xml
```

Nguyên tắc:

- Gom màu, chữ, hình dạng và khoảng cách vào token; không rải mã HEX và kích thước tùy ý khắp màn hình.
- Khai báo chuỗi giao diện trong tài nguyên phù hợp; tránh lặp nội dung trực tiếp trong nhiều composable.
- Tách dữ liệu hiển thị và callback thao tác khỏi thành phần trình bày để dùng được trong Preview.
- Dùng cùng mô hình dữ liệu mẫu cho Khám phá, tìm kiếm, chi tiết và Đã lưu; cùng một món phải có thông tin thống nhất.
- Dữ liệu mẫu phải ghi rõ là mẫu trong mã nguồn hoặc tài liệu phát triển. Không đưa nhãn kỹ thuật lên luồng người dùng khi không giúp họ ra quyết định.
- Chỉ thêm thư viện khi có nhu cầu cụ thể; đặc tả này không yêu cầu thêm backend hoặc dịch vụ bên ngoài để bắt đầu dựng màn hình.

## 15. Thứ tự triển khai đề xuất

1. **Nền tảng thị giác:** font, màu, theme sáng, spacing, shape và Preview kiểm tra token.
2. **Thành phần:** nút, ô tìm kiếm, chip, thẻ món, metadata, điều hướng và trạng thái phản hồi.
3. **Luồng đọc công thức:** Khám phá → Chi tiết → Lưu → Đã lưu, dùng dữ liệu mẫu.
4. **Khám phá theo nhu cầu:** tìm kiếm và bộ lọc tối thiểu thực sự hoạt động trên mẫu.
5. **Khẩu vị và giới thiệu:** màn hình sở thích, lời chào phù hợp và onboarding ngắn.
6. **Hoàn thiện:** ảnh thật, kiểm tra font, tương phản, TalkBack, font scale và kích thước cửa sổ.

Sau mỗi bước, kiểm tra cả nội dung thực tế lẫn trạng thái rỗng hoặc lỗi liên quan trước khi nhân rộng mẫu bố cục.

## 16. Tiêu chí nghiệm thu giao diện giai đoạn đầu

- [ ] Nhận diện nhất quán với logo, nền kem và bảng màu đã chốt; không còn màu tím của theme mẫu.
- [ ] Be Vietnam Pro và Lora hiển thị đủ dấu tiếng Việt, đúng vai trò; giấy phép font được lưu khi thêm tài nguyên.
- [ ] Không còn màn hình “Hello Android” trong luồng chính khi bản UI được triển khai.
- [ ] Có luồng Khám phá → Chi tiết → Đã lưu hoạt động với dữ liệu mẫu thống nhất.
- [ ] Tìm kiếm, chọn chip và lưu món đều phản hồi đúng; không có nút chính vô tác dụng.
- [ ] Có thể kiểm tra các trạng thái loading, rỗng, không kết quả, lỗi và ảnh thiếu.
- [ ] Mỗi màn hình có điểm nhấn chính rõ, ảnh món ăn tốt và khoảng cách theo token.
- [ ] Không dùng chữ nhỏ Muted Brown trên nền kem, chữ trắng trên cam hoặc chữ nhỏ trên nền olive.
- [ ] Các cặp màu thực tế, gồm opacity, nền ảnh và trạng thái tương tác, đã được kiểm tra tương phản.
- [ ] Vùng chạm tối thiểu 48dp, nhãn TalkBack và trạng thái chọn có thể hiểu được.
- [ ] Không mất nội dung ở font scale 200%; không che nội dung bởi system bar, bàn phím hoặc thanh cố định.
- [ ] Không kéo giãn logo; biểu tượng launcher được xử lý thành hạng mục riêng nếu thay đổi.
- [ ] Không có gradient dày đặc, màu neon, glassmorphism, trang trí rối hoặc thẩm mỹ chatbot tương lai.
- [ ] Tổng thể gợi một cuốn sổ tay nấu ăn cá nhân, ấm cúng và chỉn chu.

## 17. Giao diện xác thực — bản triển khai đầu tiên

Luồng đăng nhập, đăng ký và quên mật khẩu được bổ sung theo ảnh tham khảo người dùng cung cấp. Đây là luồng minh họa UI, không thay đổi đề xuất cho phép khám phá công thức trước khi có tài khoản ở phần sản phẩm chính.

### Phong cách và thành phần

- Giữ logo hiện có; không dùng logo thay thế trong ảnh tham khảo.
- Logo được hiển thị trong khung tròn, chỉ che các góc nền trống; không cắt vào hình vẽ và không sửa file ảnh gốc.
- Bố cục một cột, căn giữa với chiều rộng nội dung tối đa 440dp; nền Cream, mảng Peach nhẹ và nhánh lá vector trang trí.
- Font Be Vietnam Pro cho biểu mẫu, Lora cho tên thương hiệu và tiêu đề. Instance tĩnh Lora được đổi tên nội bộ thành Com Nha Editorial theo giấy phép; xem [nguồn font](licenses/FONT_SOURCES.md).
- Riêng nhóm xác thực dùng bo 28dp cho ô nhập và nút theo ảnh tham khảo; các hình dạng cơ sở 16/20/24dp vẫn áp dụng cho những thành phần đã mô tả ở trên.
- Ô nhập có nhãn nổi, icon, trạng thái focus và lỗi; mật khẩu có nút hiện/ẩn với nhãn truy cập. Nút và form tăng chiều cao theo nội dung thay vì cắt chữ.
- Nội dung cuộn được khi mở bàn phím, trên màn hình thấp hoặc khi tăng font scale. Không đưa khung điện thoại hay status bar giả của ảnh tham khảo vào UI.

### Hành vi

| Màn hình | Trường dữ liệu | Kiểm tra cục bộ |
|---|---|---|
| Đăng nhập | Email, mật khẩu | Email đúng cấu trúc, mật khẩu không rỗng |
| Đăng ký | Tên, email, mật khẩu, nhập lại mật khẩu | Tên không trống, email đúng cấu trúc, mật khẩu ít nhất 8 ký tự và khớp xác nhận |
| Quên mật khẩu | Email | Email đúng cấu trúc |

- Chuyển qua lại giữa các màn hình bằng liên kết trong form; Back từ đăng ký hoặc quên mật khẩu trở về đăng nhập.
- Báo lỗi tại từng trường sau khi gửi; sửa trường sẽ xóa lỗi liên quan. Email được bỏ khoảng trắng hai đầu khi kiểm tra, không tự sửa mật khẩu.
- Password chỉ nằm trong memory, không ghi vào saved state, log hoặc tài nguyên; đổi luồng hoặc dựng lại Activity sẽ xóa password.
- Gửi form hợp lệ, Google và yêu cầu đặt lại mật khẩu hiển thị giải thích rõ đây là bản xem trước. Chưa thực hiện xác thực, tạo tài khoản, kết nối Google hoặc gửi email thật.
- Có Preview riêng cho ba màn hình và trường hợp chữ lớn trong `ui/auth/AuthScreen.kt`.
- Có gallery Preview cho ô nhập, lỗi, nút thường, disabled, loading và nút Google trong `ui/components/BrandComponentsPreview.kt`.

## 18. Các nội dung cần chốt trước khi mở rộng

Những điểm này không ngăn việc bắt đầu dựng giao diện bằng dữ liệu mẫu:

- Danh sách chức năng chính thức và tên cuối cùng của các tab.
- Bộ ảnh món ăn, nguồn ảnh và nội dung công thức được phép sử dụng.
- Các trọng lượng hoặc biến thể font bổ sung nếu phát sinh ngoài bộ đã đóng gói.
- Phạm vi lưu trữ sở thích và món đã lưu khi đóng ứng dụng hoặc đổi thiết bị.
- Quy tắc cá nhân hóa và nội dung giải thích gợi ý khi kết nối dữ liệu thật.
- Nhu cầu chế độ tối, giao diện tablet chuyên biệt và chế độ nấu theo bước.

Mọi thay đổi sau này cần giữ nguyên tinh thần **Warm Organic Minimalism** và cập nhật tài liệu nếu tác động đến token, điều hướng hoặc hành vi thành phần dùng chung.
