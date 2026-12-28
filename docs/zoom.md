# Kiểm tra trên realme GT 8 Pro

## Chuyển ống kính trên bản 0.15.0

Ứng dụng giảm kích thước bước zoom khi đi qua vùng gần 1× và 3×. Khi có xác nhận đổi ID vật lý, các bước tiếp theo được giảm thêm trong thời gian ngắn. Mốc trên vòng là tiêu cự để điều khiển. Camera2 mới xác nhận cảm biến đang hoạt động.

`ZoomFrames` ghép chính xác `SENSOR_TIMESTAMP` với dấu thời gian của khung TextureView, chấp nhận cả hai thứ tự nhận dữ liệu. Khi hai khung có khoảng cách 8–75 ms và hướng zoom phù hợp, `ZoomPreview` thay đổi tỉ lệ hiển thị tối đa 1,065 lần giữa hai khung. Khi thu nhỏ, khung rộng hơn được mở dần. Khi phóng to, lượng nội suy bị giới hạn theo bước camera vừa trả và lệnh đã gửi. Không sao chép ảnh, không trộn hai ảnh khác thời điểm. App xóa chuyển động tạm khi lấy nét, chụp, hủy thao tác hoặc đổi phiên. Bỏ qua nội suy nếu thiếu thông số, hệ thống tắt hiệu ứng, đang quay, dùng XPan, tiện ích ROM hoặc cắt số thêm trên JPEG.

Trong `zoomTiming`, `matchedFrames` đếm số cặp khớp dấu thời gian trong lúc zoom và `interpolatedFrames` đếm số cặp đủ điều kiện khởi tạo chuyển động. Cả hai đều là số tích lũy, không phải tốc độ khung hình. Nếu giá trị thứ nhất bằng 0 thì ROM có thể thiếu thông số hoặc dùng hai cơ sở thời gian khác nhau. Khi đó vòng zoom và nhịp gửi lệnh vẫn hoạt động.

## Zoom ảnh đến 120× từ bản 0.14.0

[Thông số GT 8 Pro của realme Trung Quốc](https://www.realme.com/cn/realme-gt-8-pro/specs) ghi tele quang học 3×, zoom số tối đa 120× khi chụp ảnh và 30× khi quay video bằng ứng dụng của hãng. Camera2 trên máy đã khảo sát cho ứng dụng bên thứ ba gửi lệnh tối đa 20×. ROM tự chọn cảm biến, kể cả khi đang yêu cầu zoom lớn.

Trong **Ảnh** trên camera sau, chạm hàng tiêu cự rồi bấm mốc trên vòng zoom. Khi giới hạn Camera2 từ 20× trở lên, Nét GT mở rộng góc cắt cho JPEG thường đến 120×. Chế độ JPEG lớn nhất, camera trước, video, RAW, các chế độ khác và tiện ích ROM giữ giới hạn riêng.

| Mức hiển thị | Lệnh Camera2 trên máy khảo sát | Cắt thêm mỗi chiều | Kích thước trước khi xoay từ JPEG 4096 × 3072 |
| --- | --- | --- | --- |
| 20× | 20× | 1× | 4096 × 3072 |
| 60× | 20× | 3× | 1365 × 1024 |
| 120× | 20× | 6× | 683 × 512 |

Ứng dụng phóng vùng giữa khung ngắm, quy đổi ngược tọa độ chạm rồi lưu đúng vùng JPEG ở độ phân giải còn lại. Ảnh vuông cắt tiếp cạnh dài. Khung trang trí có thể thêm viền. Thuật toán này không phục hồi các chi tiết nằm ngoài dữ liệu JPEG. Chất lượng ảnh xa và độ ổn định cần kiểm chứng trên thiết bị thật.

Khi bật lưu thêm ảnh gốc, tệp `_GOC` giữ toàn bộ JPEG từ Camera2, tệp có đuôi `_Z1200` là bản cắt 120×. Khi thiếu bộ nhớ hoặc không đọc được vùng ảnh, ứng dụng cố lưu JPEG gốc và thông báo chưa cắt zoom. Trong `captureTiming`, `zoom` là mức hiển thị, `cameraZoom` là mức yêu cầu Camera2, `cropFactor` là hệ số cắt thêm. Chuyển từ 60× tới 120× trên máy này không phát sinh lần đổi ống kính.

## Những gì Camera2 cho phép

Bản 0.11.0 đọc giới hạn của từng camera khi mở. Bảng dưới đây tóm tắt các thông số phần cứng trên một RMX5200 nội địa chạy Android 17. Mã số camera có thể thay đổi theo firmware. APK không ép chọn theo các mã này.

| Camera | Tiêu cự vật lý | Lấy nét do Camera2 công bố |
| --- | ---: | --- |
| Chính | 5,00 mm | AF, tối đa 6,67 diop |
| Siêu rộng | 2,31 mm | Nét cố định, có một vùng đo sáng |
| Tele | 15,38 mm | AF, tối đa 4 diop |
| Trước | 3,23 mm | Nét cố định, có một vùng đo sáng |

Camera sau tổng hợp cho phép zoom từ 0,67× đến 20×. Camera trước cho phép từ 1× đến 10×. JPEG thường tối đa của camera sau trong báo cáo là 4096 × 3072. Tệp này xác nhận camera chính hoạt động ở 1×. Chưa có quan sát trực tiếp máy chuyển ống ở mức thấp nhất hoặc 3×. Các mức zoom trong giao diện camera hãng có thể khác.

Camera sau liệt kê Đêm và Xóa phông, camera trước có Đêm. Ở đúng chế độ, chạm sáu chấm rồi xem thẻ Ảnh. Nếu thiết bị cho phép, dòng **Chụp đêm từ ROM** hoặc **Xóa phông từ ROM** cho bật và tắt tiện ích. Khi tiện ích ROM hoạt động, app ẩn zoom và xử lý JPEG riêng. Chọn chế độ Chân dung thông thường chỉ bật các thiết lập chân dung khả dụng và bảo vệ kết cấu da. Độ mờ hậu cảnh phụ thuộc quang học hoặc tiện ích Xóa phông.

## Kiểm tra độ phản hồi

1. Mở Ảnh, chọn camera sau. Thử chạm mốc siêu rộng, 1×, 3× rồi trở về 1× trong điều kiện đủ sáng. Ở mỗi mốc giữ máy khoảng hai giây. Nếu có tên ống kính trong vòng zoom, so với góc nhìn thực tế.
2. Giữ hàng tiêu cự, kéo lên và xuống, sau đó rê theo cung và chụm hai ngón. Thử bấm chụp ngay lúc thả tay. Chuyển Ảnh → RICOH GR → Ảnh, bấm chụp lần hai trong lúc lưu. Xác nhận tệp vừa chụp và tiêu cự bằng ảnh thu nhỏ.
3. Thử lại với màu yêu thích, rồi ở nơi ít sáng. Trong cùng lần mở ứng dụng, vào **Sáu chấm → Cài đặt → Chung → Xuất báo cáo Camera2** một lần. Xem thông tin thiết bị và tên tệp trước khi chia sẻ.

### Đọc báo cáo

| Trường | Ý nghĩa |
| --- | --- |
| `observedLenses` | Mẫu gần nhất của từng camera vật lý mà Camera2 nhận diện được. |
| `zoomTransitions` | Tối đa 16 lần thay đổi ID vật lý gần nhất. Có mức yêu cầu, mức ROM trả về và khoảng thời gian giữa hai phản hồi liên tiếp tại lần đổi. Dấu hỏi chỉ yêu cầu thiếu nhãn zoom. |
| `zoomTiming` | Tổng lệnh zoom gửi thành công, số lệnh riêng biệt quan sát được, số lần phục hồi khi bị từ chối hoặc bị giới hạn, độ trễ lớn nhất tới phản hồi đầu tiên và số lần đổi ID. `method` là phương thức zoom lúc xuất. |
| `previewTiming` | Khoảng cách giữa các lần TextureView cập nhật, gồm trung bình, lâu nhất và số khoảng từ 100 ms. |

Camera có thể thay lệnh trước khi khung hình mới bắt đầu. Chênh lệch giữa `sent` và `observedCommands` vì thế chưa đủ để kết luận rớt hình. `resultGapMs` bao gồm cả thời gian chờ trên luồng giao diện. Các bộ đếm tích lũy khi màn hình máy ảnh còn sống. Không đếm chuyển ống giữa hai phiên hoặc suy đoán ID nếu ROM thiếu dữ liệu. `previewTiming` bỏ qua khoảng dừng khi chụp, đóng và mở lại phiên.

## Thay đổi kỹ thuật

- `ZoomRail` giữ nguyên các nút. Kéo liên tục sẽ cập nhật đích mới nhất. `ZoomFlow` chia bước theo tỉ lệ tiêu cự, dùng nhịp từ `SENSOR_FRAME_DURATION` trong khoảng 16,7–50 ms và bắt đầu ở 33,3 ms nếu thiếu dữ liệu. Mỗi bước giới hạn ở 0,15 trên thang log tự nhiên. Vạch vòng xoay chuyển động theo màn hình, Camera2 nhận trực tiếp `CONTROL_ZOOM_RATIO`.
- Khi thả tay, camera tiếp tục về đích. Chạm lấy nét hoặc chụp ưu tiên gửi ngay mức cuối. Đổi chế độ, đổi camera hay rời ứng dụng hủy phần chuyển còn lại.
- Từ Android 16, nếu có [CONTROL_ZOOM_METHOD](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest#CONTROL_ZOOM_METHOD), app yêu cầu `ZOOM_RATIO` để Camera2 trả mức zoom rõ ràng cả ở 1×. Khi yêu cầu bị từ chối, app có thể thử lại bằng cách mặc định. Máy RMX5200 được khảo sát công bố `availableSettingsOverrides = [0]` nên không ép chế độ ưu tiên zoom.
- Nếu ROM trả về một mức khác đích hơn 0,04× và giữ ổn định qua năm kết quả của lệnh cuối, app quay về mức được báo. Nếu ROM giữ camera chính tại 3× nhưng vẫn báo 3×, app giữ nguyên mức zoom. Hệ thống có quyền chọn cảm biến theo ánh sáng và khoảng lấy nét.
- Giữ phiên JPEG đang dùng nếu chế độ mới tương thích và lệnh cập nhật được Camera2 chấp nhận. Tạo lại phiên khi đổi loại đầu ra, đổi camera, dùng tiện ích ROM hoặc cần khôi phục sau lỗi.
- `FilmPreview` dựng dữ liệu bảng màu trên luồng nền. Khi vuốt nhanh, chỉ cập nhật lựa chọn mới nhất. Dữ liệu chụp vẫn gắn với lựa chọn lúc nhấn nút.
- Sau khi tách dữ liệu JPEG khỏi ImageReader, bộ xử lý có thể chạy trong nền với một luồng ghi, tối đa hai ảnh tính cả ảnh đang xử lý. Giới hạn cho mỗi ảnh nén là 16 MiB và yêu cầu khoảng trống bộ nhớ ước tính ít nhất 96 MiB sau khi sao chép. Đường lưu an toàn vẫn giữ ảnh gốc khi không đủ điều kiện xử lý.
- Ảnh chụp giao diện web dùng ảnh mẫu cắt kỹ thuật số. Kiểm thử tự động dùng Robolectric và Chromium. Chưa đo độ trễ trên máy thật.
