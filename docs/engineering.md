# Phát triển và hiệu chuẩn Nét GT Lab

Xem [hiệu chỉnh từ ảnh review và kiểm thử 0.4.0](calibration.md).

## Bố cục và xử lý thích ứng từ 0.9.0

Xem [thông tin từ realme và OPPO cùng quy trình kiểm tra trên máy](coloros.md). `Framing` dùng 6 mẫu từ luồng xem trước, tối đa 16 lần thử. `FocusPolicy` dùng mức zoom, độ sáng và khoảng cách nét để tính kích thước vùng đo và giới hạn chờ khi chụp. `Shot` giữ các lựa chọn độc lập cho từng ảnh trong hàng đợi.

Chạy `python3 tools/train_veil.py` với NumPy để kiểm tra lại hệ số mô hình. Nếu thay đổi, cập nhật cả `Optics.Veil` và `web/veil.js`, sau đó chạy `bash tests/run.sh` để so sánh hai bản. Xem [kết quả 14 ảnh mẫu](validation-0.9.csv) cho phiên bản này.

## Màn hình Ảnh từ 0.8.0

- Chạm **Ảnh** từ chế độ khác để chuyển chế độ. Khi đang ở **Ảnh**, chạm thêm một lần để mở danh sách xử lý. Chặn khi máy bận hoặc `canColor()` không cho phép. Web và Android cùng bỏ bộ đếm thời gian nhấn giữ.
- Khi mở bảng màu, thanh trên hiển thị tông sáng, độ bão hòa và ánh sáng. Cường độ chỉ xuất hiện khi chọn một tông. Thanh dưới nhường chỗ cho nút chụp, lưới chấm và hai nút hai bên. Chiều cao của vùng ngắm giữ nguyên. Android cắt bo góc khi vẽ trên `Canvas`, giữ nguyên luồng Camera2 và ảnh lưu. Hai mép trên Android dùng cùng ảnh trực tiếp, web dùng hai mẫu thu nhỏ của tông liền kề.
- `Look.styleId()` trả về −1 ở Tiêu chuẩn. Chỉnh hai trục trong trạng thái này dùng mức pha 0 để giữ màu nền. `LightTray` lấy một mẫu nhỏ khi mở và có ô màu dự phòng nếu không có ảnh. Bốn mục trong `lights` dùng chung giữa Android và web. Mỗi mục lưu tên, độ lệch tông sáng và độ lệch bão hòa. Tổng từng trục giới hạn ở [−100, 100]. `Look.Library.illuminated` tạo bản riêng cho xem trước và chụp. Không cộng dồn vào các giá trị người dùng đang chỉnh.
- Chạm tên tông để chọn hãng, chạm cụm số để mở trình chỉnh chi tiết. Vuốt ngang khi mở bảng đổi tông trong cùng hãng. Nút quay lại đóng dải ánh sáng trước, sau đó đóng bảng màu.
- `FrameStyle` lưu theo `frame.<engine>.*`, kế thừa giá trị `border` của phiên bản cũ nếu chưa có dữ liệu riêng. `Shot.Request` giữ bản thiết lập bất biến đến khi ghi xong JPEG. Huy hiệu theo hãng ngay cả khi chọn **Tiêu chuẩn**. Bố cục chỉ viền bỏ toàn bộ phần chú thích.
- `FrameDialog` dùng một ảnh nhỏ từ khung ngắm để thử bố cục. Màu và thông số thực tế lấy từ ảnh sau khi chụp. Thanh viền không đọc lại camera hoặc tạo bitmap mới khi kéo. Hai vùng xem trước và JPEG dùng chung phép vẽ trong `FilmPrint`. Trình mô phỏng giữ bản nháp tách biệt tới khi nhấn **Áp dụng**.
- `Engine.first()`, `owns()` và `step()` quy định năm tông được phép. Thứ tự nhóm trong `presets.json` phải khớp thứ tự `GT, GR, H, V, L`. Khi đọc thiết lập cũ, chỉ dùng màu thuộc đúng nhóm. Mỗi hãng có một bộ thông số lưu riêng cho Ảnh, RICOH GR và XPan. Đổi hãng trong cùng chế độ không cần khởi tạo lại phiên Camera2.
- `QuickPalette` và `PaletteDialog` dùng chung `ColorPad`. Trình chỉnh nâng cao dùng `FilmCards` để dựng năm thẻ. Lưới chấm cập nhật xem trước khi kéo và lưu khi thả. Khay giữ nguyên kích thước TextureView. `FilmPreview` giữ tối đa năm bảng màu xem trước và một bảng xử lý nền. Mỗi bảng 33³ điểm RGBA 8 bit chiếm khoảng 140 KiB dữ liệu điểm ảnh, chưa tính bộ nhớ của trình điều khiển.
- `Shot.Request` ghi lại cả cách xử lý và tông màu cùng mức zoom khi gửi yêu cầu chụp. Luồng lưu JPEG đọc cùng dữ liệu này sau khi nhận ảnh. Dữ liệu của từng ống kính, ISO và thời gian phơi vẫn phụ thuộc thông tin Camera2 hoặc EXIF.
- Kiểm tra trên máy bằng cách chọn **vivo ZEISS**, **V02** ở 65%, sau đó đổi sang **Leica** và trở lại vivo. Xác nhận V02 vẫn ở 65%. Vuốt từ V05 sang V01. Thử chạm đúp lưới và chụp khi bảng màu còn mở ở 0,6×, 1× và 3×. So với **GT + Tiêu chuẩn** và ghi nhận camera vật lý thực tế, thời gian lưu và nhiệt độ.

## Mốc ảnh tự nhiên

[Trang realme Trung Quốc](https://www.realme.com/cn/realme-gt-8-pro) mô tả hướng giảm tạo chi tiết bằng AI, giảm bệt và giảm tăng nét. [Thông số GT 8 Pro](https://www.realme.com/cn/realme-gt-8-pro/specs) là mô tả phần cứng và app gốc. [Onfix](https://onfix.cn/rom/1040703) liệt kê RMX5200_16.0.0.290, Android 16. Trang này yêu cầu mua để xem liên kết tải. Chưa xác nhận đó là firmware xuất xưởng của từng máy. Không dùng tệp từ ROM trong dự án.

Mốc **GT tự nhiên** ưu tiên phép so sánh lặp lại được. Từ 0.3, ứng dụng chỉ tăng tương phản nhẹ ở vùng có kết cấu khi đủ sáng, không tạo chi tiết bằng AI. Chế độ Chân dung bỏ bước tăng tương phản này. Xem [bộ lọc theo từng ống kính](optics.md). Chế độ Trong dùng phân vị sáng để nhận biết khi vùng tối bị nâng. Mức giảm giới hạn 14/255 mỗi kênh, giảm một nửa khi chụp chân dung. Bỏ qua cảnh quá tối, sáng đều hoặc thiếu dải sáng cần thiết. Mức chỉnh màu khác hoạt động độc lập. Lóa quang học hay hơi nước trên ống kính có thể gây màn trắng ngoài khả năng sửa của phép chỉnh sắc độ.

1. Giữ cố định máy và điểm lấy nét. Thu ảnh gốc Camera2, ảnh đã chỉnh, ảnh từ camera hãng hiện tại và nếu có thì ảnh gốc từ phiên bản trước cập nhật. Ghi bản ROM, chế độ, ISO, thời gian phơi, EV, tiêu cự và ánh sáng. Không cần hạ ROM.
2. So các góc 0,6×, 1× và 3× khi Camera2 cho phép. Dùng ảnh có vải tối, tóc, lá cây, chữ nhỏ, vật trắng cạnh cửa sổ, da người và đèn đêm. Đối chiếu ID camera vật lý trong báo cáo. Không gán máy ảnh dựa vào số zoom.
3. So cùng màn hình, tắt chế độ làm đẹp và hiệu ứng tăng sáng HDR nếu có thể. Kiểm tra vùng bị cháy từng kênh, mất chi tiết ở bóng tối, ám da, quầng quanh cạnh và nhiễu. Mỗi lần chỉ đổi một thông số. Dùng một nhóm ảnh khác để đánh giá lại trước khi đổi mặc định.
4. Chỉ lưu ảnh thử được phép sử dụng ở nơi riêng tư. Lọc GPS và thông tin cá nhân trước khi chia sẻ. Repo không cần ảnh người dùng hay dữ liệu thiết bị cá nhân.

## Nâng cấp

- Mỗi dòng trong `presets.json` gồm mã, tên, tương phản, độ đậm, sáng vùng giữa, nhiệt độ vùng tối, nhiệt độ vùng sáng, sắc lục, màu lá, màu trời, nâng điểm đen. Các nhóm có 5 vị trí. Khi thêm nhóm, bổ sung nhãn và màu chữ trong `FilmPrint.java` và `web/studio.js`. Giữ nguyên thứ tự để thiết lập cũ còn đúng. Nếu thay cấu trúc, di chuyển tùy chọn đã lưu và cập nhật kiểm thử.
- Sau khi sửa công thức, chạy `node tools/build.mjs --lut` và `bash tests/run.sh`. Thay đổi thuật toán cần cập nhật cả `FilmCube.java` lẫn `web/grade.js`. Bảng đổi màu dùng lưới RGB 33 × 33 × 33, đỏ thay đổi nhanh nhất, nội suy ba tuyến tính.
- Khi nâng Android, soát API mới trong phần thăm dò và yêu cầu chụp. Chỉ bật khi camera báo hỗ trợ. Giữ đường lui JPEG và thử lại ca hủy phiên khi app ra nền. Đồng bộ versionCode, versionName và SDK của Gradle với script build độc lập.
- Không kiểm tra chất lượng ảnh qua texture giả lập. Bộ Robolectric tạo thông số và phiên Camera2 giả. Cảnh báo ShadowTextureView trên API 37 giới hạn việc đánh giá khung ngắm. Màn hình, GPU, độ trễ, nhiệt độ, chuyển ống và ảnh thật vẫn cần đo trên RMX5200.

## Tài liệu và tài nguyên

- [GT 8 Pro](https://www.realme.com/cn/realme-gt-8-pro) và [bài đánh giá iXBT](https://www.ixbt.com/mobile/realme-gt8-pro-review.html) là nguồn tham khảo thao tác và bố cục.
- [OPPO Reno17](https://www.oppo.com/cn/smartphones/series-reno/reno17/#one-live-section-a) mô tả 17 phong cách, vuốt bảng màu cùng chỉnh sáng và đậm. Dự án giữ 5 tông cho mỗi bộ xử lý. Bố cục dựa vào bốn ảnh giao diện của người dùng. Không đưa ảnh chụp riêng tư vào kho mã.
- [ColorOS 17](https://www.coloros.com/version/coloros17/) chưa cung cấp công thức LUT gốc để đối chiếu với các tông C01–C05.
- [Hassle-Kam-AI](https://github.com/swatker/Hassle-Kam-AI) gợi ý cách chọn tông, chỉnh cường độ, độ sáng và độ đậm, cùng tỉ lệ XPan. Dự án tự viết phần xử lý và giao diện. Không phân phối mã hay tài nguyên trích từ app đó.
- Font Be Vietnam Pro kèm [giấy phép OFL](../web/static/OFL.txt). Ảnh mẫu theo [giấy phép Unsplash](https://unsplash.com/license) gồm [làng ven biển](https://images.unsplash.com/photo-1516483638261-f4dbaf036963), [chân dung](https://images.unsplash.com/photo-1524504388940-b1c1722653e1) và [phố đêm](https://images.unsplash.com/photo-1542051841857-5f90071e7989).
