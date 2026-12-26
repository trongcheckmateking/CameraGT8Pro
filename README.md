# CameraGT8Pro

**Nét GT Lab 0.5.0** là ứng dụng Camera2 thử nghiệm cho realme GT 8 Pro nội địa (RMX5200). Bản Android và bản mô phỏng web dùng chung 25 công thức màu sRGB. Mọi xử lý ảnh diễn ra trên thiết bị. Không cần root hay thay ROM.

![Màn hình Ảnh với nút Xử lý, bộ màu vivo và dải thẻ chọn nhanh trên bản mô phỏng](docs/photo.png)

## Chọn xử lý và màu ngay trong chế độ Ảnh

1. Bấm **Xử lý · GT ⌄** ở giữa thanh công cụ trên cùng. Chọn GT, RICOH GR, Hasselblad, vivo ZEISS hoặc Leica. Nút này đổi cách xử lý, giữ nguyên mã màu và các mức đã chỉnh.
2. Bấm **Màu** bên phải dãy zoom. Kéo dải ảnh nhỏ để chọn thẻ giữa, hoặc vuốt ngang trên khung ngắm để chuyển từng tông. Chạm tên tông ở giữa để nhảy đến một trong năm bộ màu. **Gốc** bỏ lớp màu và giữ cách xử lý đã chọn.
3. Kéo **Cường độ** từ 0 đến 100%. Bạn có thể lấy nét, zoom hoặc chụp ngay khi dải màu còn mở. Android tự lưu lựa chọn nhanh. Nút **Xong** và thao tác Quay lại đóng dải màu. Khi dải màu đóng, vuốt ngang trên ảnh sẽ chuyển chế độ chụp.
4. Bấm **Chỉnh ›** để chỉnh sáng, độ đậm và khung. Kéo ngang trên lưới chấm để thay đổi độ đậm, kéo dọc để thay đổi độ sáng. Chạm đúp để đưa hai trục về 0. Trên Android, **Áp dụng** lưu các chỉnh sửa nâng cao, Quay lại hủy bản nháp. Khi đổi sang thẻ khác, hai trục về 0 và cường độ về 100%.

![Nút Xử lý ở màn hình Ảnh](docs/photo-controls.png) ![Chọn một trong năm cách xử lý](docs/processing.png)

| Xử lý | Giới hạn và đặc điểm |
| --- | --- |
| GT | Giữ màu JPEG, xử lý kết cấu và nhiễu theo ống kính khi bật hồ sơ |
| RICOH GR | Tăng tương phản tông giữa, chỉnh ấm theo sắc độ và giảm lọc sáng |
| Hasselblad | Làm dịu vùng sáng và bão hòa trên dải màu ấm, giảm tăng nét |
| vivo ZEISS | Nhấn kết cấu khi đủ sáng, ưu tiên vùng ít bão hòa và giữ trục xám |
| Leica | Tăng độ sâu của vùng tối, điều chỉnh có chọn lọc màu xanh lá và xanh lam |

Bộ xử lý và màu có thể phối chéo. Ví dụ, với **vivo ZEISS + H01**, thông số khử nhiễu và tương phản theo cách xử lý vivo ZEISS, còn màu và nhãn khung theo H01. Các hãng là nguồn cảm hứng. Dự án độc lập, không tích hợp thuật toán độc quyền. Cử chỉ vuốt chọn màu lấy cảm hứng từ LUMO theo mô tả của người dùng. Lưới chấm, chạm đúp về giữa và cách đặt lại thông số khi đổi màu tham khảo [tài liệu Hassle-Kam-AI](https://github.com/swatker/Hassle-Kam-AI#readme).

Đọc [kết quả thử trên ảnh review Trung Quốc và giới hạn của dữ liệu](docs/calibration.md).

## Chọn nhanh theo cảnh

| Cảnh | Bắt đầu từ | Gợi ý |
| --- | --- | --- |
| So với ảnh máy lúc mới mua | GT tự nhiên, 1× | Chụp cùng một cảnh, so JPEG gốc và JPEG chỉnh nhẹ |
| Rừng, núi, kiến trúc | 0,6×, L01 hoặc L03 | Bật **Phong cảnh** khi đủ sáng, giữ máy thẳng để đỡ nghiêng nhà |
| Chân dung | 1× hoặc 3×, H02 hoặc V04 | Dùng **Chân dung** để tránh tăng nét da |
| Cảnh xa ban ngày | 3×, V03 | Chọn **Phong cảnh**, thử 60–80% cường độ màu |
| Phố đêm, đèn hiệu | 1×, L05 hoặc C04 | Tắt đèn liên tục. Nếu có chỗ tựa máy, dùng hẹn giờ 2 giây |
| Khung ngang dài | XPan, H01 hoặc H05 | Chụp ngang, đặt chủ thể trong dải 65:24. Chọn **Không khung** nếu cần cả tệp đúng tỉ lệ |

Đây là các lựa chọn để bắt đầu khi thử máy. Các tông và gợi ý chưa được hiệu chuẩn trên RMX5200. [Xem cách đo và giới hạn](docs/optics.md).

## Dùng trên Android

Cài APK có mã gói `vn.netgt.lab` trên Android 12 trở lên. Có thể giữ cả bản Nét GT 0.1.0 và camera hệ thống. Cấp quyền máy ảnh khi dùng app. Ứng dụng chỉ hỏi quyền mic nếu bật thu âm. Không yêu cầu Internet, vị trí hay quyền đọc toàn bộ thư viện ảnh.

- Chạm vào khung ngắm để lấy nét, chụm hai ngón để zoom, vuốt ngang để chuyển chế độ. Nút **EV** hiện thanh bù sáng và thông tin ISO. Bấm số EV để đưa về 0.
- Vuốt xuống từ nút chụp hoặc chọn **RICOH GR** để vào chế độ tông phim. Khi Camera2 cung cấp đủ thông số, các nút **≈28 mm** và **≈40 mm** đặt góc nhìn ước lượng bằng zoom. Chạm đúp một nút để chuyển **28 → 35 mm** hoặc **40 → 50 mm** rồi bấm một lần để quay lại. Đây là các nấc cắt thử nghiệm, phụ thuộc dải zoom. Trên RMX5200 có zoom dưới 1×, nếu thiếu dữ liệu tiêu cự, ứng dụng tạm ước tính 1× là 23 mm. Khi thiếu căn cứ trên máy khác, ứng dụng hiện thang zoom.
- Chọn **XPan** trên thanh chế độ. App yêu cầu Android xoay ngang và đưa nút chụp sang phải. Chạm dấu × để về Ảnh. GR và XPan ghi nhớ màu riêng.
- Trong **☰ → Hồ sơ ống kính**, để **Tự động** theo độ sáng, ISO và thời gian phơi hoặc tự chọn **Ngày**, **Đêm**, **Tắt**. Khi bật **Phong cảnh**, app thử điều chỉnh nhẹ sắc xanh khi khung có nhiều mảng sáng xanh nhạt. Tùy chọn này điều khiển xử lý JPEG theo ống kính. Các tùy chọn màu, giảm màn xám, xử lý của máy và khung ảnh hoạt động riêng.
- Trong **Màu → Chỉnh**, chạm **Khung** để chọn nền trắng, đen, kem hoặc màu theo ảnh. Nhãn đi theo nhóm màu, ví dụ **V01 → Khung → Trắng → Áp dụng** sẽ cho chữ ZEISS và mã Nét GT bên dưới ảnh. Đó là chú thích phong cách. Có thể tắt bằng **Không khung**.
- Chọn **☰ → GT tự nhiên** để chụp đối chiếu ở 1×, EV 0, không lọc màu. Ứng dụng yêu cầu giảm tăng nét nếu máy hỗ trợ, đo độ tương phản để cân nhắc giảm màn xám và lưu thêm JPEG gốc khi có thay đổi. Tùy chọn này đưa các thiết lập liên quan về mốc so sánh.
- Ảnh và video nằm trong `DCIM/NetGT`. **☰ → Xuất báo cáo Camera2** ghi thông tin thiết bị, bản dựng và camera vào `Download/NetGT`. Tệp có thể chứa tên ảnh gần nhất. Kiểm tra trước khi chia sẻ.

## Phạm vi xử lý

Các tông C01–C05, R01–R05, H01–H05, V01–V05 và L01–L05 do dự án tự phối theo cảm hứng ColorOS 17, RICOH GR, Hasselblad, vivo và Leica trên Xiaomi. Chưa có dữ liệu để xác nhận khớp màu, thuật toán hay giao diện chính xác của một bản ROM. Đây là dự án độc lập.

- Màu áp dụng khi lưu JPEG thường sRGB tối đa 16,5 MP. Bộ lọc được xử lý theo dải 64 dòng trên luồng nền. Với HDR gain map được Android 14+ nhận diện, mặc định giữ gốc. Khi cần XPan hoặc khung, app lưu cả gốc và bản SDR đã xử lý nếu được hỗ trợ. JPEG độ phân giải tối đa, ảnh từ Camera2 Extensions, DNG và video được giữ nguyên. Nếu cần bảo toàn metadata riêng của hãng hãy bật lưu JPEG gốc. Ảnh chỉnh được nén lại ở chất lượng 98.
- Android 13 trở lên thử dựng màu trực tiếp bằng RuntimeShader. Bản xem trước dùng bảng 8 bit, mã xử lý JPEG dùng bảng 16 bit. Màn hình, xử lý của hãng, chế độ Trong và nén JPEG có thể tạo khác biệt. Trên máy thiếu hỗ trợ, bộ màu chỉ áp dụng lúc lưu.
- Mức zoom, RAW, FPS, HDR, xóa phông, chống rung và các camera khả dụng phụ thuộc API mà ROM mở cho bên thứ ba. Mức 3× không chứng minh ống tele đang hoạt động. Không có cam kết dùng được cảm biến 200 MP ở độ phân giải tối đa.
- Bản web mô phỏng thêm Hi-Res, ảnh động, Snap và một số thao tác giao diện. Không ghi video thật. APK có Đêm, Video, Ảnh, Chân dung, RICOH GR, XPan và Pro. Hai bản dùng chung công thức màu, bố cục có khác biệt. Bản web dùng ảnh mẫu, không chạy bộ lọc nhiễu theo cảm biến.

## Phát triển

Dùng JDK 17 hoặc 21, Android SDK 35 và Build Tools 35.0.0. Mở bằng Android Studio với Gradle 8.9 hoặc dùng lệnh dưới đây từ thư mục gốc. Nhánh này không kèm Gradle Wrapper.

```sh
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

Có thể biên dịch độc lập trên Linux với JDK, bash, zip và SDK đã cài. Đặt `ANDROID_HOME` rồi chạy `bash build-local.sh`. Đường dẫn APK in ở dòng cuối. Script tạo khóa thử cục bộ bên ngoài repo. Không dùng khóa thử để phân phối chính thức. Nếu tự ký bằng khóa khác, dùng applicationId khác hoặc máy thử riêng để tránh đụng chữ ký.

### Web và kiểm tra đối chiếu

Chạy với Node.js 20 trở lên. Không cần tải thư viện JavaScript.

```sh
node tools/build.mjs
node tools/build.mjs --lut
bash tests/run.sh
```

Mở `dist/index.html` để thử ảnh mẫu hoặc chọn ảnh cục bộ. Mặc định bản mô phỏng mở màn hình Ảnh. Dùng `?mode=photo&palette=1&engine=3&look=V03` để thử ngay dải màu với vivo ZEISS. Có thể mở riêng `?mode=xpan` hoặc `?mode=gr`. Bấm chụp rồi mở ảnh thu nhỏ để kiểm tra khung và lưu JPEG mô phỏng. Bản dựng nhúng toàn bộ ảnh và font. Có thể phục vụ bằng `python3 -m http.server 3000 --directory dist`. Tùy chọn `--lut` xuất các tệp Adobe Cube 33³ vào `dist/lut`. Dùng với ảnh sRGB đã hoàn tất chuyển đổi màu. Không áp trực tiếp lên RAW, Log hay HDR.

Để chạy kiểm thử giao diện tùy chọn, cài Playwright cho Python cùng Chromium rồi chạy `python3 tests/preview.py` sau bước dựng web. Kiểm thử dùng máy chủ tạm chỉ lắng nghe trên localhost.

## Cấu trúc

| Thành phần | Chức năng |
| --- | --- |
| `app/src/main/assets/presets.json` | Danh sách mã màu và hệ số dùng chung |
| `CameraUi.java`, `Glyph.java` | Bố cục, nút xử lý ảnh, cử chỉ |
| `QuickPalette.java`, `PaletteDialog.java`, `FilmCards.java`, `CardStrip.java`, `ColorPad.java` | Chọn nhanh, chỉnh nâng cao, thu nhỏ ảnh mẫu, cuộn thẻ và lưới chấm |
| `MainActivity.java`, `Probe.java`, `Vendor.java` | Quản lý phiên Camera2, khả năng thiết bị và phần mở rộng |
| `Engine.java`, `Look.java`, `FilmCube.java`, `FilmPreview.java` | Thiết lập màu cho mỗi lần chụp, phép biến đổi màu và xem trước GPU |
| `Shot.java`, `Optics.java`, `FilmPrint.java` | Đọc kết quả Camera2, lọc theo ánh sáng và ống kính, cắt XPan và thêm khung |
| `Tone.java`, `Clarity.java`, `MediaFiles.java` | Đo sáng, chỉnh JPEG và lưu tệp |
| `web/`, `tools/build.mjs` | Giao diện mô phỏng, công thức web và xuất LUT |

Đọc [ghi chú kỹ thuật, nguồn tham khảo và cách hiệu chuẩn](docs/engineering.md) trước khi cập nhật công thức hoặc nâng phiên bản SDK.
