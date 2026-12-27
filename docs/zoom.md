# Kiểm tra trên realme GT 8 Pro

## Những gì Camera2 cho phép

Bản 0.10.0 đọc giới hạn của từng camera khi mở. Bảng dưới đây tóm tắt các thông số phần cứng trên một RMX5200 nội địa chạy Android 17. Mã số camera có thể thay đổi theo firmware. APK không ép chọn theo các mã này.

| Camera | Tiêu cự vật lý | Lấy nét do Camera2 công bố |
| --- | ---: | --- |
| Chính | 5,00 mm | AF, tối đa 6,67 diop |
| Siêu rộng | 2,31 mm | Nét cố định, có một vùng đo sáng |
| Tele | 15,38 mm | AF, tối đa 4 diop |
| Trước | 3,23 mm | Nét cố định, có một vùng đo sáng |

Camera sau tổng hợp cho phép zoom từ 0,67× đến 20×. Camera trước cho phép từ 1× đến 10×. JPEG thường tối đa của camera sau trong báo cáo là 4096 × 3072. Tệp này xác nhận camera chính hoạt động ở 1×. Chưa có quan sát trực tiếp máy chuyển ống ở mức thấp nhất hoặc 3×. Các mức zoom trong giao diện camera hãng có thể khác.

Camera sau liệt kê Đêm và Xóa phông, camera trước có Đêm. Ở đúng chế độ, chạm sáu chấm rồi xem thẻ Ảnh. Nếu thiết bị cho phép, dòng **Chụp đêm từ ROM** hoặc **Xóa phông từ ROM** cho bật và tắt tiện ích. Khi tiện ích ROM hoạt động, app ẩn zoom và xử lý JPEG riêng. Chọn chế độ Chân dung thông thường chỉ bật các thiết lập chân dung khả dụng và bảo vệ kết cấu da. Độ mờ hậu cảnh phụ thuộc quang học hoặc tiện ích Xóa phông.

## Kiểm tra độ phản hồi

1. Mở Ảnh, chọn camera sau. Thử chạm mốc siêu rộng, 1× và 3× trong điều kiện đủ sáng. Ở mỗi mốc giữ máy khoảng hai giây. Nếu có tên ống kính trong vòng zoom, so với góc nhìn thực tế.
2. Giữ hàng tiêu cự, kéo lên và xuống, sau đó rê theo cung và chụm hai ngón. Thử bấm chụp ngay lúc thả tay. Chuyển Ảnh → RICOH GR → Ảnh, bấm chụp lần hai trong lúc lưu. Xác nhận tệp vừa chụp và tiêu cự bằng ảnh thu nhỏ.
3. Thử lại với màu yêu thích, rồi ở nơi ít sáng. Trong cùng lần mở ứng dụng, vào **Sáu chấm → Cài đặt → Chung → Xuất báo cáo Camera2** một lần. Xem thông tin thiết bị và tên tệp trước khi chia sẻ.

Báo cáo bổ sung hai trường. `observedLenses` giữ mẫu gần nhất của mỗi cặp camera đang mở và camera vật lý quan sát được. Nếu ROM không báo ID ở một mức zoom, báo cáo có thể không có mục tương ứng. `previewTiming` ghi số khoảng thời gian giữa các lần TextureView cập nhật, trung bình, khoảng dài nhất và số khoảng từ 100 ms. Dữ liệu gộp trong vòng đời màn hình máy ảnh. Ngắt chuỗi khi đóng phiên hoặc có khung trong lúc bận. Các chỉ số này có thể phản ánh tốc độ phơi sáng, độ trễ Camera2 và tải giao diện. Chúng không đo riêng tốc độ màn hình, cũng không xác định nguyên nhân gây giật.

## Thay đổi kỹ thuật

- `ZoomRail` giữ đối tượng nút và gộp các sự kiện kéo. Trong lúc kéo, khoảng chờ sau mỗi lần gửi lệnh thường là 33 ms. Lúc nhả tay hoặc chụp, ưu tiên gửi giá trị cuối. Không dùng thời gian chờ này để giới hạn số khung hình camera.
- Giữ phiên JPEG đang dùng nếu chế độ mới tương thích và lệnh cập nhật được Camera2 chấp nhận. Tạo lại phiên khi đổi loại đầu ra, đổi camera, dùng tiện ích ROM hoặc cần khôi phục sau lỗi.
- `FilmPreview` dựng dữ liệu bảng màu trên luồng nền. Khi vuốt nhanh, chỉ cập nhật lựa chọn mới nhất. Dữ liệu chụp vẫn gắn với lựa chọn lúc nhấn nút.
- Sau khi tách dữ liệu JPEG khỏi ImageReader, bộ xử lý có thể chạy trong nền với một luồng ghi, tối đa hai ảnh tính cả ảnh đang xử lý. Giới hạn cho mỗi ảnh nén là 16 MiB và yêu cầu khoảng trống bộ nhớ ước tính ít nhất 96 MiB sau khi sao chép. Đường lưu an toàn vẫn giữ ảnh gốc khi không đủ điều kiện xử lý.
- Ảnh chụp giao diện web dùng ảnh mẫu cắt kỹ thuật số. Kiểm thử tự động dùng Robolectric và Chromium. Chưa đo độ trễ trên máy thật.
