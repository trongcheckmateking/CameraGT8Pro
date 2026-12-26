# Nét GT Lab 0.3.0 trên realme GT 8 Pro

Các hệ số và kết quả dưới đây ghi lại mốc 0.3.0. Xem [thay đổi ở 0.4.0](calibration.md).

## Mục tiêu và căn cứ

Dự án hướng đến ảnh tự nhiên, bớt màn xám, giữ bóng tối và hạn chế quầng ở biên sáng. [realme Trung Quốc](https://www.realme.com/cn/realme-gt-8-pro) mô tả định hướng hình ảnh. [Onfix](https://onfix.cn/rom/1040703) liệt kê RMX5200_16.0.0.290 nhưng chưa đủ để khẳng định ROM xuất xưởng của từng máy, đối chiếu thuật toán hay xác định khác biệt với 17.0.2.300. Chưa có cặp JPEG cùng cảnh từ hai bản hoặc báo cáo Camera2 của máy đích. Mọi hệ số ở đây do dự án đặt để thử nghiệm.

| Nguồn công khai | Cách áp dụng trong app |
| --- | --- |
| [realme GT 8 Pro](https://www.realme.com/global/realme-gt-8-pro) | Tham khảo GR 28 mm, 40 mm, Standard, Positive Film, Negative Film, Monotone và Hi-Contrast B&W |
| [RICOH GR III và IIIx](https://www.ricoh-imaging.co.jp/english/products/gr-3/spec/) | Dùng nấc cắt đầu tiên 35 và 50 mm làm giả định cho thao tác chạm đúp. Chưa có tài liệu realme xác nhận cử chỉ hoặc nấc chính xác |
| [XPan](https://www.hasselblad.com/about/history/xpan/) và [HNCS](https://www.hasselblad.com/learn/hasselblad-natural-colour-solution/) | Cắt khung ngang 65:24. H01 ưu tiên màu dịu, H05 đơn sắc |
| [vivo X300 Pro](https://www.vivo.com.cn/vivo/x300pro/) | Tham khảo cách phân biệt màu tự nhiên, chân dung và kết cấu. Khung dòng V dùng chữ ZEISS kèm mã phong cách |
| [Xiaomi 15 Ultra](https://www.mi.com/global/product/xiaomi-15-ultra/specs/) | Tham khảo tên Authentic và Vibrant. Thêm L03 Rừng sớm, L04 Hoàng hôn, L05 Đèn phố |
| [Hassle-Kam-AI](https://github.com/swatker/Hassle-Kam-AI) | Tham khảo cách bố trí bộ chỉnh màu và máy ảnh ngang. Giao diện và mã xử lý được viết riêng |

Các hãng không cung cấp LUT hay thông số xử lý nội bộ qua những trang trên. Tên trên khung ảnh chỉ mô tả cảm hứng màu. Không có chứng nhận hay quan hệ hợp tác với hãng.

## Đường đi của một ảnh

1. Camera2 nhận yêu cầu chụp. Nếu được hỗ trợ, app yêu cầu OIS, giảm tăng nét bằng EDGE_MODE_OFF và ưu tiên khử nhiễu chất lượng cao cho ảnh thiếu sáng. Phần cứng tự quyết định kết quả thực tế.
2. `Shot.Request` lưu các tùy chọn của lần chụp. Luồng lưu ảnh chờ tối đa 180 ms để lấy kết quả chụp tương ứng, sau đó có thể dùng thông số khung xem trước. Ưu tiên ISO và thời gian phơi trong EXIF của JPEG nếu có. Nếu có ID camera vật lý, app ước tính tiêu cự quy đổi bằng tiêu cự và đường chéo cảm biến. Ưu tiên thông tin này hơn mức zoom. Ảnh 3× từ camera chính vẫn dùng thông số chính khi nhận diện được. Khi thiếu dữ liệu, chọn gần đúng theo zoom và đánh dấu ~ trong thẻ EXIF Software, ≈ trong thông báo.
3. `Optics` phối mức xử lý liên tục theo ISO, thời gian phơi và trung vị độ sáng JPEG. Ngày giảm thiểu lọc, tăng rất nhẹ tương phản của chi tiết ở tông giữa. Bỏ qua vùng phẳng, cạnh mạnh, vùng chói và vùng rất đen. Chân dung và camera trước bỏ tăng nét. Ban đêm lọc nhiễu sắc và sáng riêng, giảm lọc ở biên, không tăng nét. Các tham số trong bảng là hệ số nội bộ tính theo phần trăm, không phải phần trăm chất lượng ảnh.
4. Bộ lọc chỉ đọc 4 điểm lân cận và tâm. Mỗi dải 64 hàng giữ thêm 1 hàng gốc ở mỗi biên. Sau bước này mới giảm màn xám nếu bật và áp LUT. Chế độ khung xoay theo EXIF trước khi cắt ảnh. Khung giấy nằm ngoài vùng ảnh, nên tỉ lệ toàn tệp có thể thay đổi. Ảnh RAW, video, chế độ độ phân giải tối đa và ảnh chụp bằng tiện ích ROM đi theo đường riêng.
5. Nên bật lưu thêm JPEG gốc khi so sánh. Một JPEG không phục hồi được vùng đã cháy, ảnh mất nét do rung, sương trên mặt kính hoặc chi tiết cảm biến chưa ghi. App chưa ghép nhiều khung hình. XPan cắt từ một góc nhìn camera.

| Hồ sơ | Tăng chi tiết ban ngày | Lọc nhiễu sáng đêm | Lọc nhiễu màu đêm |
| --- | ---: | ---: | ---: |
| Siêu rộng | 15 | 48 | 78 |
| Chính | 19 | 30 | 58 |
| Tele | 26 | 40 | 69 |

## Kiểm chứng có thể chạy lại

Chạy `bash tests/run.sh`. Các số dưới đây được đo trên CPU trước khi áp tông, LUT và mã hóa JPEG. Ảnh thử không chụp bằng GT 8 Pro.

| Hồ sơ | RMS nhiễu sáng còn lại | RMS nhiễu màu còn lại | Tương phản cạnh trong ảnh bờ biển | Tương phản cạnh trong ảnh phố đêm |
| --- | ---: | ---: | ---: | ---: |
| Siêu rộng | 68,0% | 49,4% | 103,9% | 94,8% |
| Chính | 77,1% | 58,8% | 104,7% | 96,7% |
| Tele | 71,2% | 53,1% | 105,7% | 95,6% |

- `OpticsTest` đo RMS trên mảng tối nhân tạo với seed 55. Nhiễu sáng tính từ Y − 67, nhiễu màu từ R − B. Kiểm tra thêm vân tuần hoàn, dốc xám, biên sáng tối, chọn ống theo dữ liệu vật lý và đối chiếu xử lý liền ảnh với từng dải.
- `SceneTest` so tổng độ chênh sáng dọc tại những điểm ban đầu chênh ít nhất 12/255. Ba ảnh mẫu có sẵn trong repo. Lần tinh chỉnh sau giảm lọc tại biên, nâng tỉ lệ trên ảnh phố đêm từ 92,6–95,0% lên 94,8–96,7%. Bộ lọc không tạo kênh màu mới chạm 0 hoặc 255 trên các mẫu này. Chân dung đủ sáng không đổi ở bước lọc. Các chỉ số này không đo độ phân giải quang học hoặc độ chính xác màu.
- `ColorParity` so 898.425 nút LUT của 25 tông và 102.400 điểm nội suy giữa Java và JavaScript. Mục tiêu là hai bản dùng cùng phép tính. Không dùng kết quả này để kết luận khớp màu của hãng.
- `CameraTest` chạy bằng Robolectric với API 35, 36 và 37. `tests/preview.py` kiểm tra giao diện mô phỏng trên Chromium. Chưa kiểm chứng hình ảnh TextureView, độ trễ, nhiệt độ và chuyển ống trên máy thật. Xem [quy trình chụp đối chiếu](engineering.md).
