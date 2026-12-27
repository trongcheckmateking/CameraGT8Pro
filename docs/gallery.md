# Nét GT Lab 0.12.0 · Chụp và xem ảnh

## Từ lúc bấm chụp đến lúc lưu

Một lần bấm chụp được chấp nhận sẽ có vị trí riêng trong dải ảnh. Bấm nút thu nhỏ ở chế độ thường, khi mở bảng màu hay trong XPan đều mở vị trí mới nhất. Thời gian hẹn giờ, lấy nét và phơi sáng vẫn phụ thuộc thiết lập và máy.

| Trạng thái | Nội dung trình xem |
| --- | --- |
| Đang chụp | Đang đợi Camera2 trả ảnh. App giữ đúng vị trí vừa tạo. |
| Đang xử lý ảnh | Khi đủ bộ nhớ, app giải mã cạnh dài tối đa 960 px từ chính JPEG vừa nhận, áp dụng hướng EXIF và cắt đúng tỉ lệ vuông hoặc XPan. Màu, chi tiết và khung có thể thay đổi sau xử lý. |
| Đã lưu | Trình xem tải tệp qua MediaStore. Nút chia sẻ và mở bằng dùng URI của ảnh đang chọn. Nếu đang vuốt xem ảnh khác, app giữ nguyên lựa chọn. |
| Lỗi | Nếu ảnh không lưu được, app hiện lỗi tại vị trí của lần chụp đó. Nếu ứng dụng khác xóa tệp sau khi lưu, việc mở có thể thất bại. |

Khi chỉ có DNG, JPEG lớn hoặc ít bộ nhớ, app có thể phải chờ tệp lưu xong. Với DNG, Android cần hỗ trợ đọc ảnh thu nhỏ. Có thể dùng **Mở bằng** để mở DNG với trình đọc RAW. Video có ảnh đại diện và nút phát dùng trình phát trên máy.

## Dải ảnh và bộ nhớ

- Khi mở ứng dụng, Nét GT tìm tối đa 60 mục chính gần đây do chính ứng dụng ghi vào `DCIM/NetGT`. Bản JPEG dự phòng có đuôi `_GOC.jpg` vẫn nằm trong thư mục và được bỏ qua khi khôi phục dải ảnh. Giới hạn này không xóa tệp.
- Trang đang xem được giải mã tối đa 2400 px cạnh dài, giảm xuống 1360 px khi bộ nhớ khả dụng thấp. Hai trang bên cạnh dùng ảnh xem trước nhỏ hơn. Phóng to trong trình xem không thay đổi tệp lưu. Dùng **Mở bằng** nếu cần soi từng điểm ảnh của bản đầy đủ.
- Khi xem ảnh lâu, app có thể đóng camera sau khoảng 8 giây để giảm tải, sớm hơn nếu đang dùng đèn. Camera mở lại khi thoát trình xem. Không có quyền đọc toàn bộ thư viện hoặc quyền mạng mới.
- Cử chỉ mở, đóng, vuốt và phóng to tuân theo thiết lập hiệu ứng của hệ thống. Chớp tối ngắn lúc chụp gắn với phản hồi bắt đầu chụp của Camera2.

## Cách kiểm tra thực tế

1. Chụp vật A rồi chuyển sang vật B và chụp ngay khi nút chụp sáng lại. Chạm ô thu nhỏ ngay sau lần thứ hai. Ảnh B phải xuất hiện trước.
2. Vuốt phải trong lúc ảnh B đang xử lý. Ảnh A phải giữ nguyên trên màn hình ngay cả khi B vừa lưu xong. Vuốt trái để về B rồi kiểm tra màu và khung.
3. Chạm đúp để phóng to, kéo ảnh, chạm đúp để thu lại rồi vuốt xuống trở về máy ảnh. Lặp lại với ảnh xoay ngang và XPan.
4. Thử mở lại ứng dụng, kiểm tra dải ảnh gần đây và tệp chia sẻ bằng ứng dụng đích.

Bản 0.12.0 đạt 177/177 lượt Robolectric trên API 35, 36 và 37. Mỗi phiên bản chạy 59 bài, trong đó có 6 bài cho trình xem. Các bài dùng ảnh mẫu và bộ lưu trữ thử nghiệm. Cần thử trực tiếp trên RMX5200 để đo độ trễ, độ mượt trên màn hình thật và khả năng đọc ảnh của MediaStore trên ROM nội địa.
