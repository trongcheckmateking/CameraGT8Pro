# Lấy nét và tốc độ chụp trên Nét GT Lab 0.13.0

## Cách thử trên GT 8 Pro

1. Ở chế độ **Ảnh**, dùng camera sau, EV 0, tắt hẹn giờ và đèn. Chọn một hộp có chữ nhỏ phía trước và một biển chữ hoặc tòa nhà ở xa. Giữ cả hai trong khung ngắm.
2. Tại 1×, đặt hộp cách camera khoảng 25–35 cm. Chạm chữ trên hộp rồi bấm chụp ngay. Tiếp theo chạm vật xa rồi chụp. Lặp lại với 3×, bắt đầu ở khoảng 40–60 cm. Chụp thêm một ảnh mỗi mốc sau khi máy đã tự lấy nét, không chạm màn hình.
3. Ở mốc rộng nhất, thử chạm vùng sáng và vùng tối. Nếu máy dùng ống siêu rộng cố định, độ sáng có thể thay đổi. Đưa vật quá sát sẽ làm mờ chữ. Lùi máy hoặc dùng 1× để chụp gần.
4. So ảnh ở cùng mức phóng đại. Chú ý chữ nhỏ, cạnh vật thể và hậu cảnh. Thử lại ở nơi ít sáng. Khi cần đối chiếu chất lượng, lưu thêm JPEG gốc và chụp cùng cảnh với camera hệ thống.
5. Trong cùng lần mở app, chọn **Sáu chấm → Cài đặt → Chung → Xuất báo cáo Camera2**. Một tệp dùng cho cả các mốc zoom và chụp. Khi chỉ thử zoom, không cần chụp ở từng mốc. Để có thời gian chụp cần bấm chụp thật. Xem lại thông tin thiết bị và tên tệp trong báo cáo trước khi chia sẻ.

## Giới hạn và cách app chọn ống

Camera2 trên một RMX5200 nội địa công bố dải zoom sau từ 0,67× đến 20×. Hệ thống quyết định dùng ống nào. Khi có ID vật lý, app đọc đặc tính của ống đang hoạt động, kể cả khi máy dùng ảnh cắt từ camera chính ở 3×. Xem [cách kiểm tra chuyển ống](zoom.md) khi cần xác nhận. Nếu thiếu ID, ứng dụng có thể ước tính hồ sơ từ tiêu cự, khẩu độ, mức zoom hoặc đặc tính của camera tổng hợp. App không ghi ID ước đoán vào báo cáo.

| Ống kính theo thông số máy | Khả năng | Xử lý khi chạm |
| --- | --- | --- |
| Siêu rộng và camera trước | Nét cố định | Đo sáng nếu được hỗ trợ, bỏ qua chờ lấy nét |
| Chính | Tối đa khoảng 6,67 diop | Vùng nét nhỏ hơn vùng sáng, chờ tối đa 360 ms ở điều kiện thường |
| Tele | Tối đa khoảng 4 diop | Vùng nét nhỏ hơn camera chính, chờ tối đa 480 ms ở điều kiện thường |

Giới hạn trên tương ứng xấp xỉ 15 cm và 25 cm theo phép nghịch đảo diop. Camera công bố hiệu chuẩn gần đúng. Vị trí thấu kính cho biết máy đang lấy nét ở đâu, không đo được khoảng cách tới vật vừa chạm. Các khoảng thử nêu trên chừa dư khoảng cách so với giới hạn này.

Thời gian chờ tính từ lúc chạm. Khi vị trí nét đạt ít nhất 82% giới hạn gần, app cho phép thêm 80 ms. Thiếu sáng hoặc chế độ Đêm cho phép thêm 160 ms. Các con số này là thông số thử nghiệm. Khi khóa nét thành công và camera không báo thấu kính đang chạy, máy có thể chụp ngay sau hẹn giờ. Nếu báo thất bại sớm và còn đủ thời gian, app nới vùng nét một lần, giữ nguyên vùng sáng và hạn chờ. Gần giới hạn nét, app bỏ bước nới vùng để giảm nguy cơ lấy nét vào nền. Vòng đỏ hoặc hết hạn vẫn cho phép lưu ảnh, nên ảnh có thể chưa nét.

Khi không chạm, app chỉ chờ ngắn nếu có phản hồi gần đây cho thấy ống kính đang di chuyển hoặc đang dò nét. Giới hạn cơ bản là 48 ms cho camera chính và 75 ms cho tele, có thể thêm 20 ms khi ở gần và 38 ms khi thiếu sáng. Các giới hạn này không bao gồm thời gian phơi sáng hay xử lý JPEG.

## Đọc dữ liệu

App giữ tối đa 16 lần chạm và 16 lần chụp gần nhất trong bộ nhớ của màn hình camera. Dữ liệu chỉ được xuất khi người dùng yêu cầu. Các trường có thể vắng mặt nếu ROM thiếu thông tin hoặc ảnh chưa xử lý xong.

- `focusTiming` ghi loại ống, vị trí nét ban đầu theo nhóm, ánh sáng, giới hạn chờ, lần thử lại nếu có, thời điểm kết thúc và kết quả. `meter` là đo sáng. `locked` là camera xác nhận khóa nét.
- `captureTiming` ghi chế độ, zoom, hẹn giờ, trạng thái lấy nét, các mốc thời gian và siêu dữ liệu camera khi có. `tapId` ghép ảnh với điểm chạm có hiệu lực lúc bấm. Một điểm chạm có thể hết hạn trong lúc đếm ngược.

| Mốc trong captureTiming | Cách đọc |
| --- | --- |
| `readyMs` | Đã qua hẹn giờ. Các mốc kết thúc bằng Ms trong bảng này tính từ lúc app xử lý nút chụp. |
| `gateMs`, `gate` | Thời điểm và lý do kết thúc chờ nét. Hiệu giữa gateMs và readyMs là phần chờ nét sau hẹn giờ. |
| `submittedMs`, `warm` | Ngay trước khi gọi camera và thông tin mẫu yêu cầu đã được chuẩn bị sẵn hay chưa. App áp dụng các điều khiển tại lúc chụp. |
| `startCallbackMs`, `sensorStartMs` | Thời điểm app nhận thông báo bắt đầu và thời điểm cảm biến bắt đầu phơi nếu có chung gốc thời gian. Giá trị cảm biến có thể âm với ảnh đệm. |
| `imageReadyMs`, `savedMs` | App nhận dữ liệu ảnh và nhận thông báo lưu xong. Hiệu giữa hai mốc bao gồm xử lý, xếp hàng, ghi tệp và thời gian chờ luồng giao diện. |
| `previewPhysicalId`, `physicalId` | ID trước khi chụp và ID trong kết quả ảnh, nếu ROM cung cấp. |
| `focusDiopters`, `lensState`, `afState`, `iso`, `exposureNs` | Vị trí lấy nét, tình trạng thấu kính và AF, độ nhạy và thời gian phơi sáng tính bằng nano giây. |

App có thể yêu cầu dùng ảnh đệm qua `CONTROL_ENABLE_ZSL` nếu camera công bố hỗ trợ. App theo dõi ít nhất tám phản hồi trong tối thiểu 500 ms, yêu cầu AF liên tục báo nét, phơi sáng ổn định và đủ sáng. App bỏ yêu cầu khi vừa đổi zoom, chạm lấy nét, bật đèn, hẹn giờ, dùng Pro, Đêm, RAW, độ phân giải cao hoặc tiện ích ROM. Điều kiện này không loại trừ chuyển động của chủ thể. `zslRequested` và `zslReported` cho biết yêu cầu và phản hồi. Chỉ đo thời gian cùng ảnh thực tế mới xác minh được lợi ích. Nếu ROM từ chối đồng bộ, app thử lại một lần theo đường chụp thường. Lỗi báo sau khi đã nhận lệnh không kích hoạt chụp lặp.

## Phân tích trên máy tính

Chạy `python3 tools/capture_timing.py duong-dan-bao-cao.json` để xem trung vị, mức lớn nhất và số mẫu hợp lệ cho từng giai đoạn. Công cụ chạy cục bộ và nhóm ảnh theo ID trong kết quả chụp. Dấu hỏi giữ riêng ảnh thiếu ID. Thời gian khóa nét chỉ tính các lần Camera2 báo khóa thành công. Khi so sánh hai bản, giữ cùng cảnh, ánh sáng, chế độ và cách chạm. Tách kết quả thử có hẹn giờ hoặc chụp đêm nếu cần đánh giá riêng.
