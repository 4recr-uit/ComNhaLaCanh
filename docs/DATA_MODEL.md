# Mô hình dữ liệu đề xuất

Cập nhật: 06/12/2026 · Toàn bộ thực thể nghiệp vụ dưới đây chưa được triển khai. Đây là mô hình logic cho dữ liệu mẫu và lưu trữ tương lai, không phải schema database hiện có.

Hiện trạng khẩu vị 10/12/2026: UI dùng `TastePreferences(selected: List<String>)` với ID cục bộ ổn định, chia nhóm `Spice`, `Favorites`, `Avoided`. `Spice` chọn tối đa một; hai nhóm còn lại chọn nhiều. Đây là state mẫu có Saver, chưa phải thực thể `TasteProfile` có owner/thời gian trong schema đề xuất bên dưới.

## 1. Quy ước

- ID là chuỗi ổn định, độc lập với tên hiển thị; không dùng chỉ số danh sách làm ID.
- Thời gian lưu dưới dạng UTC, chuyển múi giờ tại UI khi cần.
- Tên và mô tả giữ Unicode tiếng Việt; giá trị phục vụ tìm kiếm được chuẩn hóa riêng.
- Phân biệt không có giá trị với số 0. Chỉ lưu thuộc tính có nguồn, không bịa đánh giá hoặc thời gian.
- Enum có giá trị dự phòng khi nhận dữ liệu mới từ backend; UI không crash với trường tùy chọn thiếu.

## 2. Thực thể

| Thực thể | Trường chính | Ràng buộc |
|---|---|---|
| Recipe | `id`, `title`, `summary?`, `image?`, `totalMinutes?`, `servings`, `difficulty?`, `tags[]`, `ingredients[]`, `steps[]`, `source?` | Tên không trống; servings > 0; thời gian nếu có phải > 0 |
| RecipeIngredient | `id`, `ingredientId?`, `name`, `quantity?`, `unit?`, `note?` | Name bắt buộc; lượng dạng số thập phân nếu đo được; “vừa đủ” ở note |
| CookingStep | `id`, `order`, `instruction`, `image?` | Order duy nhất trong món, bắt đầu từ 1; nội dung không trống |
| Collection | `id`, `title`, `description?`, `cover?`, `recipeIds[]` | Thứ tự recipeIds là thứ tự biên tập; không trùng ID |
| SavedRecipe | `ownerId`, `recipeId`, `savedAt` | Khóa duy nhất ownerId + recipeId |
| TasteProfile | `ownerId`, `preferredTags[]`, `avoidedIngredientIds[]`, `spiceLevel?`, `updatedAt` | Cho phép không chọn gì; không lưu giá trị ngoài danh mục |
| UserProfile | `id`, `displayName`, `email?`, `avatar?` | Chỉ xuất hiện khi có dịch vụ tài khoản; không chứa password/token |
| ImageAsset | `location`, `alt?`, `sourceUrl?`, `license?`, `attribution?` | Phân biệt tài nguyên cục bộ và URL; lưu nguồn quyền sử dụng |

Difficulty dự kiến: `easy`, `medium`, `advanced`. SpiceLevel dự kiến: `none`, `mild`, `medium`, `hot`; đây là sở thích tự khai, chưa có thuật toán đối sánh.

```mermaid
erDiagram
    RECIPE ||--|{ RECIPE_INGREDIENT : contains
    RECIPE ||--|{ COOKING_STEP : contains
    COLLECTION }o--o{ RECIPE : groups
    OWNER ||--o{ SAVED_RECIPE : saves
    RECIPE ||--o{ SAVED_RECIPE : referenced_by
    OWNER ||--o| TASTE_PROFILE : configures
```

`OWNER` là phạm vi dữ liệu logic: khách trên thiết bị hoặc người dùng có tài khoản; không mặc định đã có bảng Owner. Cách chuyển dữ liệu khách sang tài khoản cần chốt trước đồng bộ.

## 3. Ví dụ dữ liệu mẫu

```json
{
  "id": "sample-dau-hu-ca-chua",
  "title": "Đậu hũ sốt cà chua",
  "summary": "Mẫu dữ liệu phục vụ dựng giao diện.",
  "image": null,
  "totalMinutes": 20,
  "servings": 2,
  "difficulty": "easy",
  "tags": ["mon-rau", "nhanh-gon"],
  "ingredients": [
    {"id": "i1", "ingredientId": "dau-hu", "name": "Đậu hũ", "quantity": 2, "unit": "bìa"},
    {"id": "i2", "ingredientId": "ca-chua", "name": "Cà chua", "quantity": 2, "unit": "quả"}
  ],
  "steps": [
    {"id": "s1", "order": 1, "instruction": "Sơ chế nguyên liệu theo công thức đã được biên tập."}
  ],
  "source": "sample-ui"
}
```

Ví dụ minh họa schema, chưa phải công thức hoàn chỉnh dùng để xuất bản. Bộ mẫu cần có món tên dài, thiếu ảnh, nhiều nguyên liệu, hướng dẫn dài và dữ liệu rỗng để kiểm tra bố cục.

## 4. Lưu trữ và nhất quán

Giai đoạn UI dùng dữ liệu mẫu trong memory. Khi thêm lưu trữ, đề xuất danh sách đã lưu và khẩu vị tồn tại qua lần mở app; lựa chọn công nghệ lưu còn mở.

- Bỏ lưu chỉ xóa quan hệ, không xóa công thức.
- Công thức bị gỡ phải được xử lý rõ trong Đã lưu; không tự trỏ ID sang món khác.
- Lưu một món nhiều lần không tạo bản sao.
- Không tự nhân lượng nguyên liệu khi đổi khẩu phần cho đến khi có quy tắc với số thập phân và lượng “vừa đủ”.
- Trước database đầu tiên, xác định schema version và thử migration bằng fixture. Không dùng xóa dữ liệu người dùng để thay migration trong bản phát hành.
- Khi có đồng bộ: thống nhất quyền sở hữu, version/xung đột, tombstone khi xóa và hợp nhất dữ liệu khách. Chưa mặc định dùng “ghi cuối thắng”.

## 5. Nguồn nội dung

Mỗi bộ ảnh/công thức đưa vào sản phẩm phải có nguồn, quyền sử dụng và người kiểm tra nội dung. Kiểm tra tên món khớp ảnh, đơn vị rõ, thứ tự bước đúng và không hiển thị dữ liệu mẫu như đánh giá thực.

Tham chiếu: [INTEGRATION_CONTRACTS.md](INTEGRATION_CONTRACTS.md), [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md).
