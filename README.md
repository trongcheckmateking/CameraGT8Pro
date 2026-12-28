# CameraGT8Pro

**Nét GT Lab 0.15.0** là ứng dụng Camera2 thử nghiệm cho realme GT 8 Pro nội địa (RMX5200). Bản Android và bản mô phỏng web dùng chung 25 công thức màu sRGB. Mọi xử lý ảnh diễn ra trên thiết bị. Không cần root hay thay ROM.

[Đối chiếu với camera ColorOS 17](docs/audit-0.15.md) · [Cách đo chuyển ống kính trên máy](docs/zoom.md)

## Bản 0.15.0

[Tải APK 0.15.0](https://raw.githubusercontent.com/trongcheckmateking/CameraGT8Pro/v0.15.0/releases/v0.15.0/NetGT-Lab-0.15.0.apk) · [SHA-256](releases/v0.15.0/NetGT-Lab-0.15.0.sha256) · [Ghi chú phát hành](https://github.com/trongcheckmateking/CameraGT8Pro/releases/tag/v0.15.0)

- Kéo hàng tiêu cự, rê theo vòng hoặc chụm hai ngón. Các bước thay đổi nhỏ hơn gần 1× và 3×. Khi dấu thời gian Camera2 khớp với khung ngắm, ứng dụng nội suy chuyển động ngắn giữa các khung. Bật rung khi đổi cảm biến trong **Cài đặt → Ảnh** nếu máy có hỗ trợ.
- Trong **Ảnh**, bật chạm để chụp hoặc giữ nút để chụp đến 10 JPEG khi không hẹn giờ. Trong **Chung**, có thêm lưu selfie qua gương, âm thanh chụp, đường cân bằng, giới thiệu và khôi phục mặc định. Xem [cách thử và các giới hạn còn lại](docs/audit-0.15.md).
- Bản web có `?camera=1&tour=1` để xem chuyển động zoom tự chạy. Chạm hoặc kéo để tự điều khiển. Dùng `?camera=1&settings=photo` để bật chụp liên tiếp và chạm chụp. Trang mô phỏng dùng ảnh mẫu và không truy cập camera.

## Bản 0.14.0

[Tải APK 0.14.0](https://raw.githubusercontent.com/trongcheckmateking/CameraGT8Pro/v0.14.0/releases/v0.14.0/NetGT-Lab-0.14.0.apk) · [SHA-256](releases/v0.14.0/NetGT-Lab-0.14.0.sha256) · [Ghi chú phát hành](https://github.com/trongcheckmateking/CameraGT8Pro/releases/tag/v0.14.0)

- Mở **Ảnh** trên camera sau. Chạm một mốc hoặc giữ hàng tiêu cự để mở vòng. Chọn nhanh **1×, 20×, 60×, 120×** hoặc kéo liên tục. Trên RMX5200 đã khảo sát, Camera2 cho ứng dụng điều khiển đến 20×. Phần còn lại dùng [cắt giữa ảnh JPEG](docs/zoom.md). Càng zoom xa càng còn ít điểm ảnh.
- Chạm vào chủ thể rồi vuốt dọc khi dấu lấy nét còn hiện để chỉnh EV nếu camera cho phép. Khi đang hẹn giờ, nhấn lại nút chụp hoặc Quay lại để hủy.
- Bản web có thể xem lại 12 ảnh chụp thử gần nhất trong bộ nhớ của trang. Chạm ảnh thu nhỏ, vuốt ngang để đổi ảnh, vuốt xuống để đóng. Lưu ảnh cần giữ trước khi tải lại trang.

## Lấy nét và chụp nhanh trên Android 0.13.0

- Khi có mã ống kính đang hoạt động, app dùng giới hạn nét của chính ống đó. Trên RMX5200 đã kiểm tra thông số, camera siêu rộng và camera trước chỉ đo sáng tại điểm chạm. Camera chính và tele có thể lấy nét tại điểm chạm.
- Khi chạm rồi bấm chụp, app gửi lệnh chụp ngay khi nhận được xác nhận khóa nét hợp lệ hoặc khi hết thời gian chờ. Sau khi nhận ảnh, app trả camera về chế độ lấy nét liên tục nếu ống kính hỗ trợ.
- [Cách thử lấy nét gần, xa và đọc thời gian chụp](docs/focus.md). Xuất một báo cáo Camera2 để xem cả zoom, lấy nét và tốc độ chụp.

## Chụp và xem ảnh trên Android

- Chạm ô thu nhỏ ngay khi vừa bấm chụp. Trình xem theo đúng lần bấm đó. Khi đang chờ camera, app hiện trạng thái chụp. Khi có JPEG phù hợp, app hiển thị nhanh từ dữ liệu ảnh và tự thay bằng kết quả đã chỉnh khi lưu xong.
- Vuốt phải để xem ảnh cũ, vuốt trái để xem ảnh mới hơn. Chạm một ảnh trong dải dưới để chọn. Chạm một lần để ẩn hoặc hiện các nút. Chạm đúp hoặc dùng hai ngón để phóng to, kéo để xem chi tiết.
- Khi ảnh đang ở kích thước vừa màn hình, vuốt xuống để quay lại máy ảnh. Nút mũi tên luôn đóng trình xem. Chạm **Chia sẻ** để gửi tệp đã lưu hoặc **Mở bằng** để chọn ứng dụng khác.
- [Chi tiết bản 0.12.0 và cách thử chụp liên tiếp](docs/gallery.md). Bản mô phỏng web dùng trình xem riêng.

## Vòng zoom và chuyển chế độ

![Vòng zoom trong phạm vi Camera2 ở bản trước](docs/zoom.png)

- Trên Android, chạm một mốc để chuyển dần đến tiêu cự đã chọn. Kéo ngang trên hàng tiêu cự hoặc kéo lên để tăng zoom, kéo xuống để giảm. Giữ khoảng 0,3 giây để mở vòng zoom rồi rê theo cung tròn. Vẫn có thể chụm hai ngón trên khung ngắm. Mục **Cài đặt → Ảnh → Tiêu cự ống kính** mở vòng này khi đang chụp và camera cho phép zoom. Nếu tắt hiệu ứng Android, chạm mốc áp dụng trực tiếp, còn thao tác kéo vẫn bám theo nhịp camera.
- Hàng tiêu cự lấy giới hạn từ Camera2. Dải 0,67× đến 20× đã bao gồm zoom kỹ thuật số. Chỉ chế độ Ảnh thường trên camera sau đủ điều kiện mới có phần mở rộng đến 120×. Tên ống kính trên vòng chỉ hiện khi xác định được từ metadata camera vật lý.
- **Giữ sáng** có biểu tượng mặt trời. Tính năng này tự giảm EV khi vùng sáng có nguy cơ cháy. Mục này xuất hiện nếu ROM thiếu chế độ HDR và hỗ trợ bù sáng. Nét GT chỉ đưa chế độ ROM vào menu khi tìm được cặp kích thước xem trước và JPEG tương thích. Mục **Độ phân giải** chỉ xuất hiện nếu có mức JPEG thường lớn hơn.
- Khi bộ nhớ cho phép, ứng dụng có thể xử lý tối đa hai tệp JPEG nối tiếp trong nền. Vòng nhỏ trên nút thư viện báo đang lưu. RAW, tệp lớn và chế độ ROM vẫn dùng đường lưu riêng. Chờ thông báo lưu xong trước khi buộc dừng ứng dụng.
- [Cách kiểm tra nhịp khung ngắm và ống kính](docs/zoom.md). [Giao diện và tài liệu đối chiếu từ bản 0.9.0](docs/coloros.md).

## Gợi ý góc chụp và lấy nét

- Chạm **ô vuông bên trái nút sáu chấm**. Giữ yên máy đến khi quét xong. Nếu tìm được vùng nổi bật, chấm vàng đánh dấu tâm vùng đó và vòng trắng chỉ vị trí gợi ý. Trên Android, dịch máy theo mũi tên rồi chạm dòng gợi ý để đo lại. App giữ nguyên mức zoom.
- Vào **Sáu chấm → Cài đặt → Chung → Trợ giúp về bố cục** để đổi lưới 3 × 3. Chạm ô vuông dưới khung ngắm bên phải để mở bảng màu.
- Chạm vật gần hoặc xa để đặt điểm đo. Khi Camera2 hỗ trợ, vòng chuyển xanh khi đã khóa nét và đỏ khi không khóa được. App có thể gợi ý lùi máy nếu ống kính đã ở gần giới hạn lấy nét.
- Vào **Cài đặt → Ảnh** để bật **Ước lượng màn trắng** cùng **Giảm màn trắng**. Bật **Lưu thêm JPEG gốc** ở thẻ **Chung** để so sánh. Mô hình nhỏ chạy tại máy chỉ ước lượng mức chỉnh màn trắng trên JPEG hỗ trợ, khi hồ sơ ống kính hoạt động.

Xem [nguồn chính thức của realme và OPPO, các giới hạn của bản 0.9.0 và cách thử trên máy](docs/coloros.md).

## Chọn hãng và chỉnh màu ở màn hình Ảnh

1. Ở chế độ **Ảnh**, chạm lại **Ảnh ▴** để chọn hãng. Mỗi hãng có năm phong cách riêng. Chạm ô vuông vàng ở góc phải khung ngắm để chỉnh màu của hãng đang dùng.
2. Vuốt ngang trên ảnh hoặc chạm một chấm dưới tên tông. Ví dụ, với vivo ZEISS, vuốt tiếp từ V05 sẽ về V01. Ô vuông đầu tiên chọn **Tiêu chuẩn**. Chạm tên tông để đổi hãng ngay khi bảng đang mở.
3. Kéo trên lưới chấm để đổi **Tông màu** theo trục dọc (sáng, tối) và **Độ bão hòa** theo chiều ngang. Chạm đúp để đưa hai trục về 0. Thanh **Cường độ** chỉ hiện khi đã chọn một phong cách. Mỗi lần đổi tông, hai trục về 0 và cường độ về 100%.
4. Chạm **Ánh sáng** để mở dải **Ánh sáng mềm mại**, vuốt hoặc chạm một mẫu. Chọn **Không có** để bỏ hiệu ứng. Chạm mũi tên quay lại để về lưới. **Đặt lại** đưa màu về Tiêu chuẩn và tắt hiệu ứng, giữ nguyên hãng và khung.
5. Chạm cụm số trên cùng để chỉnh nâng cao. Có thể chụp khi đang chỉnh nhanh. Mũi tên góc trên trái đóng từng bảng và đưa về giao diện máy ảnh.

![Mục Ảnh dưới khung ngắm](docs/photo-controls.png) ![Danh sách hiện sau khi chạm lại Ảnh](docs/processing.png)

| Xử lý | Giới hạn và đặc điểm |
| --- | --- |
| GT · C01–C05 | Lớp xử lý nền giữ màu JPEG và chỉnh kết cấu, nhiễu theo ống kính khi bật hồ sơ |
| RICOH GR · R01–R05 | Tăng tương phản tông giữa, chỉnh ấm theo sắc độ và giảm lọc sáng |
| Hasselblad · H01–H05 | Làm dịu vùng sáng và bão hòa trên dải màu ấm, giảm tăng nét |
| vivo ZEISS · V01–V05 | Nhấn kết cấu khi đủ sáng, ưu tiên vùng ít bão hòa và giữ trục xám |
| Leica · L01–L05 | Tăng độ sâu của vùng tối, điều chỉnh có chọn lọc màu xanh lá và xanh lam |

Ứng dụng nhớ tông vừa chọn cùng hai trục màu, cường độ và ánh sáng riêng cho từng hãng. Nếu chưa có tông đã lưu, chọn hãng sẽ kích hoạt thẻ đầu tiên. App Android lưu trên máy, bản web ghi nhớ trong phiên đang mở. Chế độ RICOH GR mặc định dùng R01, XPan dùng H01. Quay về Ảnh sẽ khôi phục lựa chọn trước đó.

Nét GT là dự án độc lập. Bảng màu dựa trên bốn ảnh chụp giao diện do người dùng cung cấp. Tông **C05 Ngọc trai** dùng lại công thức C05 trước đây với tên và màu minh họa mới. Các hiệu ứng ánh sáng điều chỉnh độ sáng và độ bão hòa. Đây là công thức riêng của Nét GT. Chưa có LUT hoặc thuật toán LUMO gốc để đối chiếu. Tham khảo thêm [OPPO Reno17](https://www.oppo.com/cn/smartphones/series-reno/reno17/#one-live-section-a) và [Hassle-Kam-AI](https://github.com/swatker/Hassle-Kam-AI#readme).

![Cách chọn Ngọc trai](docs/palette.png) ![Ánh sáng mềm mại](docs/soft.png)

Đọc [kết quả thử trên ảnh review Trung Quốc và giới hạn của dữ liệu](docs/calibration.md).

## Khung ảnh riêng từng hãng

Chạm nút ở góc trái dưới khung ngắm hoặc **Khung** trong XPan. Nếu chưa có khung, trình chỉnh thử trước nền trắng. Chọn **Áp dụng** để lưu, **Hủy** để giữ nguyên hoặc **Tắt → Áp dụng** để bỏ khung. Nếu vào qua cụm thông số ở đầu bảng màu trên Android, bấm **Áp dụng** ở cả hai bảng để xác nhận bản nháp.

- Chọn nền trắng, đen, kem hoặc màu theo ảnh. Đặt độ rộng viền từ 0,5 đến 5% chiều rộng ảnh. Viền nằm ngoài ảnh.
- Chọn chữ ở hai bên, căn giữa hoặc chỉ viền. Màu nhấn có thể theo hãng, đơn sắc hoặc vàng.
- Bật riêng tên hãng, tên máy, thông số chụp và phong cách. Thêm chữ ký tối đa 28 ký tự. Dòng chữ phóng to dưới bản xem trước giúp kiểm tra bố cục.
- Khung được nhớ theo hãng và dùng chung ở các chế độ hỗ trợ hãng đó. Ví dụ, có thể để nền trắng cho vivo ZEISS và viền đen trơn cho Leica. Android lưu trên máy, trình mô phỏng chỉ ghi nhớ trong phiên.
- Chú thích hãng biểu thị phong cách do người dùng chọn. Bản Android chỉ in ISO và thời gian phơi khi có dữ liệu. Bản web dùng thông số mô phỏng. Khi đăng ảnh, lưu ý chữ ký xuất hiện trực tiếp trên ảnh.

![Tùy chỉnh khung ảnh](docs/frames.png)

## Chọn nhanh theo cảnh

| Cảnh | Bắt đầu từ | Gợi ý |
| --- | --- | --- |
| So với ảnh máy lúc mới mua | GT tự nhiên, 1× | Chụp cùng một cảnh, so JPEG gốc và JPEG chỉnh nhẹ |
| Rừng, núi, kiến trúc | Siêu rộng, L01 hoặc L03 | Bật **Phong cảnh** khi đủ sáng, giữ máy thẳng để đỡ nghiêng nhà |
| Chân dung | 1× hoặc 3×, H02 hoặc V04 | Dùng **Chân dung** để tránh tăng nét da |
| Cảnh xa ban ngày | 3×, V03 | Chọn **Phong cảnh**, thử 60–80% cường độ màu |
| Phố đêm, đèn hiệu | 1×, L05 hoặc C04 | Tắt đèn liên tục. Nếu có chỗ tựa máy, dùng hẹn giờ 2 giây |
| Khung ngang dài | XPan, H01 hoặc H05 | Chụp ngang, đặt chủ thể trong dải 65:24. Chọn **Tắt** trong phần khung nếu cần cả tệp đúng tỉ lệ |

Đây là các lựa chọn để bắt đầu khi thử máy. Các tông và gợi ý chưa được hiệu chuẩn trên RMX5200. [Xem cách đo và giới hạn](docs/optics.md).

## Dùng trên Android

Cài APK có mã gói `vn.netgt.lab` trên Android 12 trở lên. Có thể giữ cả bản Nét GT 0.1.0 và camera hệ thống. Cấp quyền máy ảnh khi dùng app. Ứng dụng chỉ hỏi quyền mic nếu bật thu âm. Không yêu cầu Internet, vị trí hay quyền đọc toàn bộ thư viện ảnh.

- Chạm vào khung ngắm để lấy nét, chụm hai ngón để zoom, vuốt ngang để chuyển chế độ. Nút **EV** hiện thanh bù sáng và thông tin ISO. Bấm số EV để đưa về 0.
- Vuốt xuống từ nút chụp hoặc chọn **RICOH GR** để vào chế độ tông phim. Khi Camera2 cung cấp đủ thông số, các nút **≈28 mm** và **≈40 mm** đặt góc nhìn ước lượng bằng zoom. Chạm đúp một nút để chuyển **28 → 35 mm** hoặc **40 → 50 mm** rồi bấm một lần để quay lại. Đây là các nấc cắt thử nghiệm, phụ thuộc dải zoom. Trên RMX5200 có zoom dưới 1×, nếu thiếu dữ liệu tiêu cự, ứng dụng tạm ước tính 1× là 23 mm. Khi thiếu căn cứ trên máy khác, ứng dụng hiện thang zoom.
- Chọn **XPan** trên thanh chế độ. App yêu cầu Android xoay ngang và đưa nút chụp sang phải. Chạm dấu × để về Ảnh. GR và XPan ghi nhớ màu riêng.
- Trong **Sáu chấm → Cài đặt → Ảnh → Tùy chỉnh nâng cao → Hồ sơ ống kính**, để **Tự động** theo độ sáng, ISO và thời gian phơi hoặc tự chọn **Ngày**, **Đêm**, **Tắt**. Khi bật **Phong cảnh**, app thử điều chỉnh nhẹ sắc xanh khi khung có nhiều mảng sáng xanh nhạt. Tùy chọn này điều khiển xử lý JPEG theo ống kính. Các tùy chọn màu, giảm màn xám, xử lý của máy và khung ảnh hoạt động riêng.
- Chọn **Sáu chấm → Cài đặt → Chung → GT tự nhiên** để chụp đối chiếu ở 1×, EV 0, không lọc màu. Ứng dụng yêu cầu giảm tăng nét nếu máy hỗ trợ, đo độ tương phản để cân nhắc giảm màn xám và lưu thêm JPEG gốc khi có thay đổi. Tùy chọn này đưa các thiết lập liên quan về mốc so sánh.
- Ảnh và video nằm trong `DCIM/NetGT`. **Sáu chấm → Cài đặt → Chung → Xuất báo cáo Camera2** ghi thông tin thiết bị, bản dựng và camera vào `Download/NetGT`. Tệp có thể chứa tên ảnh gần nhất. Kiểm tra trước khi chia sẻ.

## Phạm vi xử lý

Các tông C01–C05, R01–R05, H01–H05, V01–V05 và L01–L05 do dự án tự phối theo cảm hứng ColorOS 17, RICOH GR, Hasselblad, vivo và Leica trên Xiaomi. Chưa có dữ liệu để xác nhận khớp màu, thuật toán hay giao diện chính xác của một bản ROM. Đây là dự án độc lập.

- Màu áp dụng khi lưu JPEG thường sRGB tối đa 16,5 MP. Bộ lọc được xử lý theo dải 64 dòng trên luồng nền. Với HDR gain map được Android 14+ nhận diện, mặc định giữ gốc. Khi cần XPan, ảnh vuông hoặc khung, app lưu cả gốc và bản SDR đã xử lý nếu được hỗ trợ. JPEG độ phân giải tối đa, ảnh từ Camera2 Extensions, DNG và video được giữ nguyên. Nếu cần bảo toàn metadata riêng của hãng hãy bật lưu JPEG gốc. Ảnh chỉnh được nén lại ở chất lượng 98.
- Android 13 trở lên thử dựng màu trực tiếp bằng RuntimeShader. Bản xem trước dùng bảng 8 bit, mã xử lý JPEG dùng bảng 16 bit. Màn hình, xử lý của hãng, chế độ Trong và nén JPEG có thể tạo khác biệt. Trên máy thiếu hỗ trợ, bộ màu chỉ áp dụng lúc lưu.
- Mức zoom, RAW, FPS, HDR, xóa phông, chống rung và các camera khả dụng phụ thuộc API mà ROM mở cho bên thứ ba. Mức 3× không chứng minh ống tele đang hoạt động. Không có cam kết dùng được cảm biến 200 MP ở độ phân giải tối đa.
- Bản web mô phỏng thêm Hi-Res, ảnh động, Snap và một số thao tác giao diện. Không ghi video thật. APK có Đêm, Video, Ảnh, Chân dung, RICOH GR, XPan và Pro. Mô phỏng ở chế độ Ảnh mặc định dùng khung vuông như ảnh tham khảo. APK mặc định giữ tỉ lệ do Camera2 cung cấp. Chọn **Tỷ lệ khung** trong menu sáu chấm để cắt giữa ảnh thành 1:1 trên các JPEG thường được hỗ trợ. Bo góc khi mở bảng màu chỉ áp dụng cho khung ngắm. Bản web dùng ảnh mẫu, không chạy bộ lọc nhiễu theo cảm biến.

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

Mở `dist/index.html` để thử ảnh mẫu hoặc chọn ảnh cục bộ. Mặc định bản mô phỏng mở màn hình Ảnh. Dùng `?camera=1&dial=1` để hiện vòng zoom. Mở `?tele=1` để dùng ảnh phố đêm giả lập đầu vào ở 20×. Chọn 120× để xem vùng giữa được cắt 6 lần theo mỗi chiều. Từ 20× trở lên có thể chạm nhãn đầu vào để đổi giữa hai cách mô phỏng. Dùng `?camera=1&menu=1` để thử menu sáu chấm hoặc `?camera=1&settings=photo` để mở cài đặt ảnh. Thêm `?camera=1&palette=1&look=C05` để mở Ngọc trai hoặc `?camera=1&palette=1&soft=1` để thử dải ánh sáng. Tham số `camera=1` ẩn thanh đầu trang trên điện thoại dọc. Dùng `?mode=photo&palette=1&engine=3&look=V03` để thử vivo ZEISS. Có thể mở riêng `?mode=xpan` hoặc `?mode=gr`. Bấm chụp rồi mở ảnh thu nhỏ để kiểm tra khung và lưu JPEG mô phỏng. Bản dựng nhúng toàn bộ ảnh và font. Có thể phục vụ bằng `python3 -m http.server 3000 --directory dist`. Tùy chọn `--lut` xuất các tệp Adobe Cube 33³ vào `dist/lut`. Dùng với ảnh sRGB đã hoàn tất chuyển đổi màu. Không áp trực tiếp lên RAW, Log hay HDR.

Để chạy kiểm thử giao diện tùy chọn, cài Playwright cho Python cùng Chromium rồi chạy `python3 tests/preview.py` sau bước dựng web. Kiểm thử dùng máy chủ tạm chỉ lắng nghe trên localhost.

## Cấu trúc

| Thành phần | Chức năng |
| --- | --- |
| `app/src/main/assets/presets.json` | Danh sách mã, dải màu minh họa và hệ số dùng chung |
| `CameraUi.java`, `Glyph.java`, `CameraSheets.java` | Bố cục, chạm lại Ảnh, cử chỉ, menu và cài đặt |
| `CameraRoll.java`, `PhotoViewer.java`, `PhotoPager.java` | Theo dõi từng lần chụp, giải mã ảnh, quản lý dải ảnh và cử chỉ xem |
| `ZoomRail.java`, `ZoomFlow.java`, `Motion.java`, `PreviewTiming.java` | Cử chỉ zoom, hiệu ứng giao diện và nhịp cập nhật khung ngắm |
| `Framing.java`, `FramingOverlay.java`, `FocusPolicy.java` | Phân tích bố cục, hiển thị gợi ý và điều chỉnh điểm đo |
| `tools/train_veil.py`, `Optics.Veil`, `web/veil.js` | Huấn luyện bằng dữ liệu tổng hợp và ước lượng mức giảm màn trắng |
| `QuickPalette.java`, `LightTray.java`, `PaletteDialog.java`, `FilmCards.java`, `CardStrip.java`, `ColorPad.java` | Chọn nhanh, chỉnh nâng cao, thu nhỏ ảnh mẫu, vuốt thẻ và lưới chấm |
| `MainActivity.java`, `Probe.java`, `Vendor.java` | Quản lý phiên Camera2, khả năng thiết bị và phần mở rộng |
| `Engine.java`, `Look.java`, `FilmCube.java`, `FilmPreview.java` | Thiết lập màu cho mỗi lần chụp, phép biến đổi màu và xem trước GPU |
| `Shot.java`, `Optics.java` | Lưu thiết lập lúc bấm chụp, đọc kết quả Camera2 và lọc theo ánh sáng và ống kính |
| `FrameStyle.java`, `FrameDialog.java`, `FilmPrint.java` | Hồ sơ khung theo hãng, chỉnh bản nháp, cắt XPan và vẽ khung |
| `Tone.java`, `Clarity.java`, `MediaFiles.java` | Đo sáng, chỉnh JPEG và lưu tệp |
| `web/`, `tools/build.mjs` | Giao diện mô phỏng, công thức web và xuất LUT |

Đọc [ghi chú kỹ thuật, nguồn tham khảo và cách hiệu chuẩn](docs/engineering.md) trước khi cập nhật công thức hoặc nâng phiên bản SDK.

## Phát hành và xem thử

Với mỗi phiên bản, kiểm tra chữ ký, mã phiên bản APK, các bài thử Android và giao diện web. Đẩy mã nguồn lên GitHub, đính kèm APK đã ký cùng tệp SHA-256 vào [GitHub Releases](https://github.com/trongcheckmateking/CameraGT8Pro/releases) theo thẻ `vX.Y.Z`. Nếu dịch vụ đính kèm tệp không khả dụng, lưu hai tệp trong `releases/vX.Y.Z/` và đặt liên kết đến đúng phiên bản trong ghi chú phát hành. Tải lại APK để đối chiếu mã băm. Sau đó phục vụ bản web cùng phiên bản, kiểm tra trên màn hình điện thoại và máy tính, rồi gửi đường dẫn xem thử trước liên kết tải. Không đưa khóa ký hay báo cáo riêng của thiết bị vào gói phát hành.
