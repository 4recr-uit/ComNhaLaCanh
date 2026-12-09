# Nguồn và giấy phép font

Các font được tải từ kho [Google Fonts](https://github.com/google/fonts) ngày 06/12/2026, đóng gói cục bộ để ứng dụng không cần tải font lúc chạy.

- **Be Vietnam Pro:** Regular 400, Medium 500, SemiBold 600, Bold 700; file gốc từ [`ofl/bevietnampro`](https://github.com/google/fonts/tree/main/ofl/bevietnampro). Giấy phép: [BeVietnamPro-OFL.txt](BeVietnamPro-OFL.txt).
- **Lora:** file gốc `Lora[wght].ttf` từ [`ofl/lora`](https://github.com/google/fonts/tree/main/ofl/lora). Giấy phép: [Lora-OFL.txt](Lora-OFL.txt).

Hai file `editorial_medium.ttf` và `editorial_semibold.ttf` được tạo bằng fontTools từ Lora tại trục `wght=500` và `wght=600`. Dùng instance tĩnh để hỗ trợ cả Android API 24–25. Vì Lora có Reserved Font Name, các instance đã sửa được đổi tên nội bộ thành **Com Nha Editorial** (Medium/SemiBold); bản quyền và giấy phép SIL OFL gốc được giữ nguyên. Đây là thay đổi kỹ thuật về instance và tên, không phải một font thiết kế mới.

Đã kiểm tra cmap cho các ký tự có trong các chuỗi tiếng Việt của giao diện. Cần tiếp tục kiểm tra trực quan khi bổ sung nội dung mới.
