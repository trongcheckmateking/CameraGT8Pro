# Phát triển và hiệu chuẩn Nét GT Lab

Xem [hiệu chỉnh từ ảnh review và kiểm thử 0.4.0](calibration.md).

## Màn hình Ảnh từ 0.5.0

- Thanh công cụ của màn hình dọc chứa nút **Xử lý**. XPan dùng lại chính nút đó khi màn hình chuyển ngang. Chỉ hiện xử lý và bảng màu khi `canColor()` cho phép.
- `QuickPalette` phủ dải thẻ lên phần dưới khung ngắm. Thanh cường độ chiếm đúng chiều cao của thanh chế độ. Mở khay không thay đổi kích thước TextureView và không yêu cầu phiên Camera2 mới. Khi kéo thanh, app cập nhật bản xem trước và lưu thông số khi thả tay.
- Hai bộ chọn trên Android dùng chung `FilmCards`. Vị trí thẻ và ID màu lưu trong thiết lập là hai giá trị riêng. Đặt năm thẻ cuối trước Gốc để có thể vuốt trái hoặc phải ngay từ đầu. Bản web di chuyển cùng một dải thẻ vào khung ngắm khi mở Màu.
- Kiểm tra trên máy bằng cách chọn **vivo ZEISS**, **H02**, cường độ 65%. Đổi xử lý sang **GT** và xác nhận còn **H02** ở 65%. Mở **Chỉnh**, kéo lưới, chạm đúp và xác nhận độ sáng, độ đậm trở về 0. Chụp thử khi dải màu mở, đóng rồi mở lại ứng dụng. So sánh với ảnh chụp qua **GT + Gốc**.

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
- [ColorOS 17](https://www.coloros.com/version/coloros17/) chưa cung cấp công thức LUT gốc để đối chiếu với các tông C01–C05.
- [Hassle-Kam-AI](https://github.com/swatker/Hassle-Kam-AI) gợi ý cách chọn tông, chỉnh cường độ, độ sáng và độ đậm, cùng tỉ lệ XPan. Dự án tự viết phần xử lý và giao diện. Không phân phối mã hay tài nguyên trích từ app đó.
- Font Be Vietnam Pro kèm [giấy phép OFL](../web/static/OFL.txt). Ảnh mẫu theo [giấy phép Unsplash](https://unsplash.com/license) gồm [làng ven biển](https://images.unsplash.com/photo-1516483638261-f4dbaf036963), [chân dung](https://images.unsplash.com/photo-1524504388940-b1c1722653e1) và [phố đêm](https://images.unsplash.com/photo-1542051841857-5f90071e7989).
