# Camera trên GT 8 Pro và Nét GT Lab 0.9.0

## Đối chiếu các tài liệu Trung Quốc

| Nguồn chính thức | Thông tin có thể xác nhận | Cách áp dụng |
| --- | --- | --- |
| [realme UI 7.0](https://www.realme.com/cn/realme-ui-7) | AI 构图大师 nhận diện cảnh, đề xuất phạm vi lấy hình và có thể đổi tiêu cự. | Ô vuông trên cùng chạy gợi ý góc chụp. Bản này giữ tiêu cự người dùng đã chọn. |
| [ColorOS 16](https://www.coloros.com/version/coloros16/) và [Find X9 Pro](https://www.oppo.com/cn/smartphones/series-find-x/find-x9-pro/) | Trang hệ điều hành giới thiệu AI 人像补光. Trang sản phẩm mô tả lấy nét gần và xử lý Hasselblad trên phần cứng Find. | Các giới hạn lấy nét của Find không dùng để đặt khoảng cách cho realme. |
| [ColorOS 17](https://www.coloros.com/version/coloros17/) và [Reno17](https://www.oppo.com/cn/smartphones/series-reno/reno17/) | AI 修图师 là công cụ chỉnh ảnh của hệ thống. Reno17 giới thiệu 实况调色盘 với 17 phong cách, vuốt để chọn và chỉnh độ đậm, sáng tối. | Bảng màu giữ 5 phong cách riêng cho mỗi hãng. Nét GT dùng xử lý cục bộ, chưa hỗ trợ ra lệnh sửa ảnh bằng văn bản. |
| [Thông số GT 8 Pro nội địa](https://www.realme.com/cn/realme-gt-8-pro/specs) | Chính 50 MP f/1.8 và tele 200 MP f/2.6 có AF, OIS hai trục. Siêu rộng 50 MP f/2.0, 116°. Máy hỗ trợ zoom quang đến 3×. | Kiểm tra chế độ AF, vùng đo, giới hạn zoom và yêu cầu Camera2. Trang thông số chưa đủ căn cứ để gán AF cho siêu rộng. |
| [GT 8 Pro](https://www.realme.com/cn/realme-gt-8-pro) | Chống lóe quang học trên camera chính, năm tông GR và công nghệ xử lý riêng của realme. | Không thể suy ra LUT, hệ số ISP, khoảng cách lấy nét tối thiểu hay chất lượng JPEG từ thông số quảng bá. |

Bảy ảnh chụp giao diện do người dùng cung cấp là căn cứ trực tiếp cho vị trí nút, cách chia thẻ và hình thức hiển thị. Các nguồn công khai chưa xác nhận đầy đủ menu, changelog camera của riêng build 17.0.2.300 hoặc sự khác biệt với firmware xuất xưởng. Mục **Thêm nữa** chỉ đưa vào các chế độ có đường xử lý. Tên hãng biểu thị phong cách độc lập của Nét GT.

## Menu trên Android

![Menu nhanh và ba thẻ cài đặt từ giao diện Android đang chạy trong Robolectric](android-settings.png)

Các ảnh trên được dựng bằng Robolectric với Camera2 mô phỏng. Nền đen ở màn đầu là phần bên ngoài hộp thoại. Máy giả lập không có luồng camera thực. Mục Video chỉ hiện các lựa chọn mà cấu hình thử hỗ trợ. Trình mô phỏng web cho thử cả khóa cân bằng trắng và tốc độ khung hình thích ứng.

## Kiểm tra trên máy

1. Trong **Ảnh**, chạm ô vuông cạnh nút sáu chấm. Nét GT lấy 6 mẫu 48 × 64 từ khung ngắm và bỏ mẫu cũ khi cảnh thay đổi mạnh. Tỉ lệ phần trăm theo số mẫu đã xử lý. Bản web quét 6 dải của ảnh tĩnh. Chấm vàng là trọng tâm các cạnh nổi bật. Vòng trắng là vị trí bố cục đề xuất. Cảnh nhiều họa tiết hoặc thiếu sáng có thể làm sai trọng tâm. Chạm lại để tắt. Lưới được khôi phục theo lựa chọn trước đó.
2. Chọn **Sáu chấm → Cài đặt → Chung → Trợ giúp về bố cục** để bật hoặc tắt lưới. Chọn **Tỷ lệ khung** để chuyển giữa tỉ lệ gốc và cắt giữa 1:1 trên JPEG thường trong chế độ Ảnh. Nếu phải giữ tệp gốc do định dạng, áp lực bộ nhớ hoặc giới hạn độ phân giải, ảnh gốc vẫn giữ nguyên tỉ lệ.
3. Ở mỗi mức 0,6×, 1×, 3×, chạm luân phiên một vật gần có chữ và một vật xa có đường nét. Vòng vàng là điểm đo, xanh là AF báo khóa được nét, đỏ là AF báo thất bại. Máy có thể chỉ cho đo sáng. Thời gian chờ chụp sau khi chạm có giới hạn 360–720 ms. Trường hợp camera không trả trạng thái không được coi là đã xác nhận nét.
4. Bật **Lưu thêm JPEG gốc** ở thẻ Chung. So ảnh có cùng điểm đo và ánh sáng ở chế độ Ảnh, cả khi bật và tắt **Chỉnh ảnh tự động**. Để **Giảm màn trắng** bật và hồ sơ ống kính ở Tự động. Kiểm tra vùng trắng, chữ nhỏ, da, tóc, cây, trời và đèn đường. Ảnh bị mờ quang học, lóa, rung hoặc sai nét không thể khôi phục hoàn toàn từ một JPEG.
5. Sau khi thử một mức zoom, mở **Cài đặt → Chung → Xuất báo cáo Camera2**. Bản ghi gần nhất có thể chứa ID camera vật lý, ISO, thời gian phơi, trạng thái AF, vị trí nét tính theo diop khi HAL trả về. Có thể bỏ tên tệp ảnh trước khi chia sẻ. Chỉ dùng dữ liệu đã được phép chia sẻ.
6. Khi quay, **Khóa mức zoom** chặn thao tác đổi zoom của ứng dụng. Thiết bị vẫn có thể chuyển camera vật lý. Cân bằng trắng và dải FPS thích ứng phụ thuộc khóa yêu cầu và dải tốc độ mà ROM công bố. Tốc độ bit tiết kiệm bằng 75% mức tiêu chuẩn.

## Xử lý ảnh

- Sau khi chạm, yêu cầu lấy nét được gắn mã riêng. Bỏ kết quả sai phiên, sai mức zoom hoặc đến từ trước khung hình bắt đầu lấy nét. Không cưỡng ép khoảng cách nét thủ công. Chỉ gợi ý lùi máy khi HAL báo không khóa được nét và vị trí thấu kính đạt ít nhất 82% giới hạn diop gần. Đây là ngưỡng thử nghiệm.
- Nếu HAL trả trạng thái đang quét chủ động hoặc không nét khi chụp, bỏ bước tăng nét chi tiết. Mức tăng nét giảm theo phần zoom cắt thêm so với ống kính được nhận diện. Khi 3× thực sự dùng cảm biến chính, hệ số giảm mạnh hơn so với tele thật. Thiếu metadata thì dự đoán theo zoom và đánh dấu gần đúng. Không tự áp số MP hay ép camera vật lý.
- GT giữ mức cơ sở. GR giảm tăng nét và lọc nhiễu màu nhiều hơn ở góc rộng. H ưu tiên chuyển sắc dịu, giảm tăng nét tele. V ưu tiên kết cấu và tăng lọc nhiễu màu tele. L hạn chế làm tối thêm vùng bóng và giảm tăng nét tele. Các hệ số là giả thuyết kỹ thuật, chưa hiệu chuẩn bằng ảnh cặp của máy đích.
- Mô hình hồi quy ridge trong [tools/train_veil.py](../tools/train_veil.py) dùng 9.216 mẫu huấn luyện và 2.304 mẫu kiểm tra tổng hợp, không dùng ảnh riêng tư hoặc ảnh review để huấn luyện. Mô hình ước lượng mức trộn lớp sáng trung tính từ các phân vị sáng, kênh tối và chênh lệch RGB. Sai số tuyệt đối trung bình trên bộ tổng hợp là 10,808 trên thang 255, so với 24,160 khi luôn đoán trung vị. Chỉ số này không đo chất lượng camera thật.
- Mô hình chỉ tinh chỉnh mức giảm màn trắng mà bộ bảo vệ hiện có đã cho phép. Không vượt qua quy tắc bỏ qua ảnh quá sáng, quá tối, ít tương phản hoặc có vùng đen sâu. Giới hạn 9 mức với siêu rộng, 11 với camera chính và 5 với tele. Không tăng mức đối với chân dung hoặc cảnh sáng cao. Chế độ JPEG thường, sRGB tối đa 16,5 MP. Các chế độ đặc biệt theo giới hạn trong README.

## Kiểm tra bằng ảnh review

[Bảng kết quả](validation-0.9.csv) gồm 9 ảnh ngày và 5 ảnh đêm [từ bài AnTuTu ngày 21/10/2025](https://www.antutu.com/doc/135449). Mỗi ảnh được chạy qua 5 cách xử lý GT, GR, H, V và L, tổng cộng 70 lượt. Đây là tệp web đã qua xử lý, xem [nguồn và giới hạn](calibration.md). Bộ kiểm tra lấy vùng giữa ảnh đã bỏ viền, bật chi tiết phong cảnh và phân loại ngày, đêm theo bài viết. Ứng dụng trên máy đo sáng từ ảnh thu nhỏ và metadata nên kết quả có thể khác. Chưa có cặp ảnh cùng cảnh giữa ROM gốc và ROM hiện tại.

- Hai cột `old_veil` và `new_veil` đo mức khử màn trắng trước và sau khi áp dụng mô hình. Với GT, GR, H và L, có 5 ảnh giảm mức chỉnh và 9 ảnh giữ nguyên. Với V, 4 ảnh giảm và 10 ảnh giữ nguyên.
- `edge_ratio` đo tỉ lệ thay đổi độ tương phản tại các cạnh. `mean_abs_luma` đo chênh lệch độ sáng tuyệt đối trung bình trên thang 255. Cả hai được tính trước đường cong màu riêng. Tỉ lệ cạnh trên 70 lượt nằm trong khoảng 0,9423 đến 1,0812. Tăng tương phản cạnh có thể làm rõ cả nhiễu.
- `new_black_pct` và `new_white_pct` ghi phần trăm điểm ảnh có độ sáng mới chạm 0 hoặc 255 so với ảnh đầu vào. Đo sau đường cong màu riêng và trước khi thêm một trong 25 tông, ánh sáng, khung hoặc nén JPEG. Phép đo này không phát hiện mất chi tiết ở từng kênh màu.

| Mẫu và cách xử lý | Hiện tượng đo được | Trước khi giới hạn tương phản | Sau khi giới hạn |
| --- | --- | ---: | ---: |
| A51, 1× đêm, GR và L | Điểm chuyển sang đen tuyệt đối | 0,1717% | 0,0000% |
| A52, 3× đêm, GR | Điểm chuyển sang trắng tuyệt đối | 0,1649% | 0,0000% |

Hai lần đo dùng cùng bộ xử lý 0.9.0, chỉ đổi đường cong cơ sở. Khi đường cong đẩy tông tối xuống thấp hoặc đẩy vùng sáng lên cao, ứng dụng giảm dần mức tác động ở phần gần hai đầu dải sáng. Phép thử tự động cảnh báo nếu tỉ lệ đen mới hoặc trắng mới đạt 0,05% ở bất kỳ mẫu nào. Ngưỡng này dành cho bộ ảnh thử hiện tại. Không thể suy ra độ chi tiết quang học hay chất lượng trên máy thật từ hai chỉ số đó.
