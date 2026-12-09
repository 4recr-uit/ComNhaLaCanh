# Checklist phát hành và bàn giao

Cập nhật: 06/12/2026 · Bản hiện tại là UI prototype. Checklist này là quy trình đề xuất, chưa xác nhận ứng dụng sẵn sàng phát hành chính thức.

## 1. Chốt phạm vi bản phát hành

- [ ] Ghi commit, phiên bản, mục tiêu, người phụ trách và nhóm người nhận.
- [ ] Liệt kê tính năng thật, chức năng mẫu và giới hạn còn lại.
- [ ] Đối chiếu các yêu cầu thuộc phạm vi với kết quả kiểm thử.
- [ ] Với bản prototype, mô tả rõ chưa có xác thực thật; với bản sản phẩm, hoàn thiện các chức năng đã quảng bá.

## 2. Chất lượng

- [ ] Build debug, unit test, Lint và test thiết bị hoàn tất; xem báo cáo thay vì chỉ dựa vào APK tồn tại.
- [ ] Kiểm tra trực quan, TalkBack, bàn phím, font scale, min SDK và vòng đời theo TESTING.
- [ ] Không có crash, rò rỉ dữ liệu, thông báo thành công sai hoặc hành động chính không dùng được.
- [ ] Với nguồn thật, đã thử offline, timeout, hết phiên, dữ liệu bị gỡ và gửi lặp.
- [ ] Đã kiểm tra kích thước APK, khởi động và cuộn trên thiết bị mục tiêu.

## 3. Cấu hình và tài nguyên

- [ ] Chốt applicationId; hiện đang là `com.example.comnhalacanh`.
- [ ] Cập nhật versionCode/versionName theo kênh phát hành; hiện là 1 / 1.0.
- [ ] Chốt icon launcher và splash; hiện launcher vẫn là tài nguyên template, logo UI không tự thay icon hệ thống.
- [ ] Kiểm tra nguồn ảnh/công thức và giấy phép; giấy phép font có trong APK.
- [ ] Rà backup, quyền thiết bị, log và cấu hình môi trường trước khi lưu dữ liệu thật.
- [ ] Chính sách dữ liệu và liên hệ hỗ trợ phản ánh đúng bên vận hành khi phát hành công khai.

## 4. Build phát hành

Hiện chưa cấu hình release signing; release optimization đang tắt. Cần lựa chọn rõ trước bản sản phẩm, không mặc định APK debug dùng để phân phối chính thức.

```powershell
.\gradlew.bat :app:assembleRelease
.\gradlew.bat :app:bundleRelease
```

Các lệnh tạo artifact tương ứng cấu hình hiện có; không chứng minh artifact đã được ký hợp lệ. Thiết lập ký qua quy trình an toàn hoặc Android Studio, không commit khóa ký/mật khẩu. Nếu bật tối ưu hóa, chạy lại kiểm tra trên chính bản release.

- [ ] Người giữ khóa ký và phương án sao lưu được xác định.
- [ ] Đã xác minh chữ ký, package, version và cài thử artifact cuối.
- [ ] Nếu đây là bản nâng cấp, đã kiểm tra giữ dữ liệu và migration từ bản trước.
- [ ] Lưu checksum, commit và báo cáo kiểm tra cùng artifact bàn giao.

## 5. Ghi chú phiên bản

Mẫu tối thiểu:

```text
Phiên bản / build:
Commit:
Mục tiêu và đối tượng thử:
Thay đổi chính:
Các chức năng còn ở chế độ mẫu:
Kiểm tra đã thực hiện và môi trường:
Vấn đề còn biết:
Artifact / checksum:
Người phụ trách và kênh phản hồi:
```

## 6. Sau bàn giao

Theo dõi lỗi theo kênh đã chốt, ưu tiên crash và mất dữ liệu. Nếu cần hotfix, tạo bản có versionCode mới và chạy lại các kiểm tra liên quan. Không khẳng định có rollback tự động trên thiết bị; phương án phục hồi phụ thuộc kênh phân phối và migration dữ liệu.

Tham chiếu: [TESTING.md](TESTING.md), [SECURITY_AND_PRIVACY.md](SECURITY_AND_PRIVACY.md), [ROADMAP.md](ROADMAP.md).
