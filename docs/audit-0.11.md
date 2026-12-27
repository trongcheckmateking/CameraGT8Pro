# Rà soát Nét GT Lab 0.11.0 trên Android

Bản này tập trung vào thao tác zoom, phản hồi từ camera và các nút từng báo sai trạng thái. Hồ sơ Camera2 của RMX5200 nội địa chỉ có một mẫu đang xem ở 1×. Cần đo trên điện thoại để kết luận về độ trễ, đổi màu và độ lệch khung khi chuyển cảm biến. Bản web giữ cách mô phỏng của phiên bản trước.

## Thử nhanh khi cài đè bản 0.10.0

1. Chọn **Ảnh**, hướng ra cảnh xa đủ sáng. Chạm **0,67× → 1× → 3× → 1×**. Sau đó giữ hàng tiêu cự khoảng 0,3 giây, rê dọc cung và đổi hướng ngay giữa chừng.
2. Chụm hai ngón rồi thử chụp khi vừa thả tay. Ở 3×, chạm lấy nét vào vật xa. Lặp lại lúc thiếu sáng. Kiểm tra ảnh lưu trong **DCIM/NetGT**.
3. Trong cùng lần mở app, vào **Sáu chấm → Cài đặt → Chung → Xuất báo cáo Camera2** một lần. Báo cáo nằm trong **Download/NetGT**. [Cách đọc các chỉ số](zoom.md).

## Các chức năng đã đối chiếu với mã xử lý

| Nhóm | Hành vi và giới hạn |
| --- | --- |
| Hàng tiêu cự, vòng xoay, chụm hai ngón, phím âm lượng | Đổi `CONTROL_ZOOM_RATIO` trong phiên hiện tại. Khi kéo ngược, đặt đích mới từ mức vừa gửi. Khóa zoom khi quay giữ mức zoom, ROM vẫn quyết định dùng cảm biến nào. |
| Tên ống kính | Lấy từ ID vật lý mà Camera2 trả về và tiêu cự cảm biến. 3× có thể là ảnh cắt từ camera chính, nhất là nơi thiếu sáng. Giới hạn dưới camera sau là 0,67× theo báo cáo. |
| Chạm lấy nét | Gửi vùng AF và đo sáng nếu camera cho phép. Vòng xanh cần xác nhận khóa nét. Ống siêu rộng và camera trước báo nét cố định, có thể đo sáng tại điểm chạm. |
| EV, đèn, giữ sáng | EV gửi số bước bù sáng. Nút tia chớp bật đèn liên tục. Mặt trời là **Giữ sáng**, đo vùng sáng từ khung ngắm để giảm EV khi cần. Ẩn nút thiếu hỗ trợ và trả lại thiết lập cũ nếu gửi lệnh thất bại. |
| HDR, Đêm, Chân dung | Hồ sơ máy có tiện ích Đêm và Xóa phông phía sau. Ứng dụng kiểm tra cặp kích thước trước khi cho bật. Chân dung thường ưu tiên khuôn mặt khi được phép. Muốn dùng xóa phông của máy cần bật riêng trong thẻ Ảnh. Hồ sơ này không liệt kê HDR mở rộng. |
| Gợi ý góc, lưới | Nút ô vuông cạnh sáu chấm phân tích vùng nổi bật trên các khung ngắm thực và vẽ hướng căn bố cục. Lưới 3 × 3 có công tắc riêng trong Chung. |
| Hẹn giờ | Đêm cho chọn Tắt, 2, 3 hoặc 10 giây. Hẹn 2 giây chỉ áp dụng cho Đêm. Tắt trong Đêm loại bỏ cả thời gian chờ mặc định. Phím âm lượng có các lựa chọn chụp, zoom hoặc theo hệ thống. |
| Ảnh, bộ màu, khung | Chạm lại **Ảnh** để đổi nhóm. Mỗi nhóm có công thức màu riêng, áp dụng trên JPEG hỗ trợ. Có chỉnh tông, độ bão hòa, ánh sáng và khung. Đây là các công thức tự phát triển lấy cảm hứng từ hãng, chưa hiệu chuẩn theo ROM xuất xưởng. |
| RICOH GR, XPan, tỉ lệ vuông | GR dùng tiêu cự quy đổi ước tính. Chạm đúp 28 hoặc 40 mm chuyển sang 35 hoặc 50 mm nếu nằm trong dải zoom. XPan xoay ngang và cắt 65:24. Ảnh vuông được cắt ở giữa khi lưu. |
| Chi tiết, màn trắng, đêm tự động | Dựa trên thông số phơi sáng, ống kính và mẫu pixel của JPEG. Mô hình nhỏ ước lượng mức giảm màn trắng ở Ảnh và Chân dung. Các mục phụ thuộc hồ sơ sẽ ẩn khi tắt hồ sơ hoặc định dạng không qua xử lý. |
| Pro, JPEG lớn, DNG | Mục chỉnh tay phụ thuộc khóa điều khiển và dải cảm biến. DNG bỏ qua bảng màu và khung. Máy được khảo sát cho JPEG thường tối đa 4096 × 3072 nên không hiện nút tăng độ phân giải. |
| Video | Tùy chỉnh nâng cao mở đúng Video. Cài đặt mic, tốc độ bit, dải FPS, cân bằng trắng và chống rung đi tới MediaRecorder hoặc Camera2. Chỉ đề xuất 60 fps khi có dải phù hợp và thời gian khung hình được xác nhận theo kích thước. Máy báo khoảng 16,67 ms ở FHD và 33,33 ms ở 4K. Cần quay thử để đo FPS thực. |
| Đổi camera, Thêm nữa, lưu và thư viện | Dùng danh sách camera ROM cho mở. Vuốt tiếp từ Chân dung mở **Thêm nữa**. Đổi chế độ hủy zoom đang chờ. Ảnh và video đi qua MediaStore. Ảnh thu nhỏ mở tệp vừa lưu. Nếu thiếu bộ nhớ hoặc JPEG không phù hợp, ứng dụng ưu tiên giữ ảnh gốc. |
| Quyền và báo cáo | Xin quyền camera và tùy chọn mic. Báo cáo có mẫu máy, bản dựng và thông số camera. Chỉ chia sẻ khi người dùng chọn. APK không khai báo quyền Internet. |

## Kết quả kiểm thử 0.11.0

Đạt 159/159 lượt Robolectric, gồm 53 bài trên mỗi API 35, 36 và 37. Bộ thử xử lý ảnh và zoom độc lập cũng đạt. Bản APK đã xác minh chữ ký, cùng chứng thư với bản Lab 0.10.0. Robolectric dùng TextureView mô phỏng nên không dùng hình ảnh từ bài thử này để đánh giá cảm biến.

## Kiểm tra lặp lại

- `bash tests/run.sh` kiểm tra chuyển động với 72 lượt zoom trên 12 tổ hợp nhịp màn hình và cảm biến giả lập, 12.000 đầu vào có độ trễ ngắt quãng, đảo chiều, phản hồi trễ, giới hạn ROM, chuyển ID, màu, tông, xử lý theo ống kính và bố cục.
- `CameraTest` dùng Robolectric trên API 35, 36 và 37 để kiểm tra giao diện, yêu cầu Camera2, trạng thái chụp, lưu ảnh, cấu hình quay, hẹn giờ và phục hồi sau lỗi. Có thể chạy với `gradle :app:testDebugUnitTest` khi đã cài SDK và Gradle phù hợp.
- Các kiểm thử trên máy tính không xác nhận chuyển cảm biến quang học, độ mượt hình ảnh, hiệu quả OIS/EIS, tiếng mic, dịch vụ mở rộng của ROM hay chất lượng ảnh thực tế.
