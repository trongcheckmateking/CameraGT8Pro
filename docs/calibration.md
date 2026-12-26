# Nét GT Lab 0.4.0 · Thử trên ảnh chụp bằng GT 8 Pro

## Ảnh nào dùng được?

[AnTuTu Trung Quốc, 21/10/2025](https://www.antutu.com/doc/135449) công bố ảnh từ ba camera sau, trong đó có cùng một tòa tháp chụp từ một vị trí. Dự án dùng 9 ảnh ngày và 5 ảnh đêm được chú thích rõ theo góc chụp. Những tệp web đã thu nhỏ, nén lại, đóng khung và không còn EXIF máy ảnh. Chưa xác nhận được số bản dựng ROM khi chụp. [IT之家 cùng ngày](https://www.ithome.com/0/891/223.htm) cung cấp thêm mô tả, máy chủ ảnh trả lỗi 403 nên không sử dụng tệp ảnh của bài này.

[Smartzone](https://www.smartzone.de/realme-gt8-pro-im-test/) có JPEG độ phân giải lớn, giữ EXIF tên realme GT 8 Pro, tiêu cự và khẩu độ. Một số thẻ ngày ghi 2024, trước ngày ra mắt. Chỉ dùng chín tệp này để đối chiếu cặp tiêu cự vật lý và khẩu độ với [thông số realme Trung Quốc](https://www.realme.com/cn/realme-gt-8-pro/specs). Không dùng để suy ra ngày chụp, ROM hay màu của máy nội địa.

| Ống kính | Cặp quan sát trong EXIF | Thay đổi xử lý |
| --- | --- | --- |
| Siêu rộng 0,6× | 2,31 mm, f/2,0 | Giảm làm mịn vùng có cạnh trong ảnh đêm, vẫn lọc nhiễu màu ở vùng phẳng |
| Chính 1× | 5,00 mm, f/1,8 | Giảm kéo vùng tối khi ảnh có nhiều trời sáng, giữ mảng màu đèn đêm |
| Tele 3× | 15,38 mm, f/2,6 | Giảm tăng nét tông giữa, giới hạn bù sáng cục bộ của bước tăng nét ở 2/255, giới hạn giảm màn xám ở 5/255 |

Camera2 có quyền chọn cảm biến. Ưu tiên camera vật lý đang hoạt động do ROM báo. Khi thiếu nhận diện và máy báo RMX5200, đối chiếu cặp EXIF theo khoảng hẹp. Nếu không đủ căn cứ, dùng mức zoom ước lượng. Thông báo có dấu ≈ và EXIF Software có dấu ~ khi thiếu xác nhận vật lý. Chụp 3× không bảo đảm dùng module tele. Ảnh crop 6× có thể có cùng tiêu cự vật lý với 3×.

## Từ số đo đến tùy chọn Phong cảnh

Đã loại vùng viền và chữ của từng ảnh trước khi đo. Ở bộ ba tòa tháp A35, A36 và A37, phân vị sáng 98% là 220, 219 và 222 trên thang 255. Phân vị 2% lần lượt là 27, 16 và 72. Khi chỉ tháp và trời còn trong khung, việc suy ra sương từ ngưỡng tối gây kéo đen quá mức. Bản mới giảm cường độ theo trung vị độ sáng. Mức chỉnh ở A37 từ 11 xuống 0.

Riêng khi bật **Phong cảnh**, app đo trung vị B − R của các điểm xanh nhạt có Y từ 180 đến 224, B > G ≥ R và B − R từ 6 đến 54. Mốc quan sát trên ba ảnh là 18, 19 và 20. Chỉ cân nhắc đổi khi vùng này chiếm ít nhất 20% khung, đủ 128 điểm, ánh sáng tốt và trung vị lệch ít nhất 4 mức. Không chỉnh khi trung vị ngoài khoảng 10–32. Giới hạn thay đổi độ chênh B − R ở 3/255, giảm dần về biên vùng chọn. Ba ảnh tham khảo giữ nguyên sắc trời ở bước này. Đây là dấu hiệu về màu và độ sáng, không có phân đoạn bầu trời. Có thể nhận nhầm vật thể màu xanh nhạt. Tùy chọn mặc định tắt.

Không có cặp ảnh trước và sau cập nhật của cùng máy, cùng độ phơi và cùng cảnh. Không dùng các số liệu này để suy ra ma trận màu chuẩn, cân bằng trắng toàn cảnh hay LUT của hãng.

## Kết quả và cách tái hiện

Bảng dưới dùng xử lý GT, bật Phong cảnh, cố định ngày hoặc đêm theo bài, không thêm màu và chưa nén lại JPEG. Đo tỉ lệ tổng chênh lệch độ sáng giữa các điểm ảnh kề dọc tại những vị trí mà ảnh đầu vào chênh ít nhất 12/255. Mốc 100% tương ứng giữ nguyên tổng chênh lệch. Giá trị cao hơn có thể do tăng nét. Giá trị thấp hơn có thể do giảm nhiễu. Chỉ số này không đo độ phân giải quang học hoặc điểm chất lượng.

| Mẫu | Lượt đầu | Sau tinh chỉnh |
| --- | ---: | ---: |
| A37 · tháp, tele | 114,96% | 107,25% |
| A45 · mái ngói, tele | 116,04% | 107,77% |
| A49 · hành lang tối, siêu rộng | 89,72% | 94,60% |

- [Danh sách URL và SHA-256](samples.csv) ghi lại nguồn, kích thước và tên tệp dùng trong kiểm tra. Kho mã chỉ chứa số đo và đường dẫn tới nhà xuất bản.
- [Kết quả đủ 14 ảnh](launch-results.csv) có tỉ lệ cạnh, mức chỉnh, vùng xanh và sai khác sáng trung bình. Phép thử đo trực tiếp trên vùng ảnh chính ở độ phân giải web. APK dùng bản thu nhỏ để đo histogram nhằm tiết kiệm tài nguyên.
- Chạy `bash tests/run.sh` để kiểm tra công thức và ảnh mẫu đi kèm. Nếu đã có bản sao hợp lệ của 14 JPEG trong danh sách, đặt tên A35.pic đến A53.pic theo tệp CSV và chạy `NETGT_SAMPLES=/duong/dan/thu-muc bash tests/run.sh`. Kiểm thử không tự tải ảnh.
- Các ảnh này dùng để tinh chỉnh và kiểm tra hồi quy. Chưa có bộ thử độc lập trên thiết bị của người dùng.

## An toàn trên máy

App cài riêng với Camera2. Không root, không ghi phân vùng, không thay camera hệ thống. Bộ lọc dùng JPEG sRGB thường tối đa 16,5 MP. Khi cần, JPEG lớn đi thẳng tới bộ lưu theo từng khối 64 KiB. Trước khi giải mã, app ước lượng bộ nhớ cho bitmap và khung để chuyển sang giữ gốc nếu thiếu chỗ. Nếu GPU không chạy được bộ màu, vẫn có đường xử lý khi lưu. Ứng dụng kiểm tra dải zoom, khóa yêu cầu và chế độ OIS, khử nhiễu, tăng nét do máy công bố. Hiệu năng, ảnh hiển thị, nhiệt độ và khả năng chuyển ống thực tế cần đo trên RMX5200. Dùng **☰ → Xuất báo cáo Camera2** để biết ROM đang mở những gì.
