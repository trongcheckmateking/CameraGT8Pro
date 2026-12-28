# Rà soát camera Nét GT Lab 0.15.0

Căn cứ chính là ảnh màn hình Camera do người dùng gửi từ realme GT 8 Pro nội địa, báo cáo Camera2 của một máy RMX5200 và [các tài liệu chính thức đã đối chiếu](coloros.md). Các ảnh cho biết vị trí nút và tên mục. Không có số liệu về đường chuyển zoom, rung, tốc độ liên tiếp hoặc bộ xử lý tín hiệu của camera gốc trên bản 17.0.2.300.

## Kiểm tra các thao tác mới trong APK

| Vị trí | Thao tác và kết quả cần thấy |
| --- | --- |
| Hàng tiêu cự | Kéo tới lui qua 0,67×, 1× và 3×. Vùng sáng chuyển theo vị trí trên thang zoom. Dừng giữa hai mốc, đảo chiều rồi chụp. Kiểm tra ảnh vừa lưu khớp góc cắt đã chọn. |
| Cài đặt → Ảnh → Làm mượt khung ngắm | Bật mặc định. Thử lại cùng đường kéo sau khi tắt để so với khung ngắm gốc của Camera2. Chỉ thay đổi phần nội suy trên màn hình. |
| Cài đặt → Ảnh → Rung khi đổi ống kính | Mặc định tắt. Khi bật, có thể cảm thấy một nhịp nhẹ nếu ROM trả ID vật lý mới lúc vòng zoom đang mở. Tuân theo cài đặt phản hồi xúc giác của hệ thống. Mốc 3× có thể vẫn dùng camera chính. |
| Cài đặt → Ảnh → Giữ nút để chụp liên tiếp | Chọn Ảnh thường, tắt hẹn giờ, đóng bảng màu và giữ nút ít nhất 380 ms. Nút chụp hiện số lần yêu cầu. Thả tay để dừng. Đợi biểu tượng lưu kết thúc để kiểm tra đủ ảnh. |
| Cài đặt → Ảnh → Chạm để chụp | Chạm một lần vào chủ thể. Ứng dụng dùng luồng lấy nét và đo sáng hiện có trước khi chụp. Chụm hai ngón và vuốt đổi chế độ không kích hoạt chụp. |
| Chung → Ảnh selfie chụp qua gương | Chụp một tờ có chữ bằng camera trước, bật và tắt công tắc rồi xem hai ảnh. Chỉ lật phần ảnh JPEG đã xử lý. Chữ trang trí vẫn đọc được. Bản gốc nếu giữ thêm sẽ không lật. |
| Chung → Trợ giúp về bố cục → Đường cân bằng | Nếu máy nhận biết được hướng, nghiêng điện thoại rồi đưa về thẳng. Vạch chuyển vàng trong khoảng 1° quanh phương ngang hoặc dọc. Ẩn khi hiện vòng lấy nét. |
| Chung → Âm thanh chụp | Dùng âm màn trập Android khi nhận sự kiện bắt đầu chụp. Âm lượng phụ thuộc hệ thống. Ẩn công tắc khi Android báo bắt buộc phát âm. |
| Chung → Giới thiệu về Camera và Khôi phục mặc định | Xem phiên bản, nơi lưu và cách xử lý. Khôi phục cần xác nhận và không được chạy khi đang lưu JPEG. Ứng dụng mở lại sau khi xóa tùy chọn. Các tệp trong thư viện vẫn được giữ. |

Chụp liên tiếp dùng từng yêu cầu Camera2 qua cùng quy trình với nút chụp. Giới hạn 10 lần, tối đa 8 giây giữ, thử gửi cách nhau ít nhất 220 ms. Khi camera chưa sẵn sàng hay đã có hai JPEG chờ lưu, ứng dụng chờ thay vì tăng hàng đợi. Tốc độ thực phụ thuộc lấy nét, ánh sáng, màu và tốc độ lưu. Đây không phải chế độ chụp tốc độ cao của hãng.

## Phần chưa tương đương với camera gốc

- Chưa có ảnh động Live Photo, HDR đa khung của hãng, chỉnh chân dung AI hoặc xóa méo chân dung theo mô hình riêng của realme. Giữ vùng sáng tự động và giảm màn trắng là hai thao tác riêng.
- Chưa có nhận diện QR, văn bản, quét giấy tờ, pano ghép ảnh, tua nhanh, quay chậm, chế độ dưới nước hay trình sửa thứ tự các ô trong Thêm nữa.
- Chưa có gắn GPS, phím tắt khởi động hệ thống và tùy chọn giữ từng thiết lập như bản gốc. APK không yêu cầu vị trí. Khóa mức zoom video chỉ ngăn thao tác của ứng dụng, ROM vẫn có thể chọn cảm biến khác.
- Zoom số 120× chỉ trên JPEG thường ở camera sau đủ điều kiện. Khi Camera2 dừng tại 20×, phần 20–120× dùng cắt ảnh. Không suy ra chất lượng hoặc độ phân giải của camera gốc từ bản web.

## Đo lại trên thiết bị

Kéo qua các mốc theo cả hai chiều trong cùng lần mở ứng dụng, sau đó xuất một báo cáo Camera2. Xem [cách đọc báo cáo zoom](zoom.md). Muốn kiểm tra ảnh lưu có đúng khung thì chụp thêm ở từng mốc. Các lần thử Robolectric và Chromium dùng ảnh hoặc thông số mô phỏng, chưa đo độ lệch tâm, thay đổi phơi sáng hay độ trễ thực trên điện thoại.
