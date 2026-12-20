# Hanoi Nav: dẫn đường trên Mi Band 9 (Xiaomi 13)

Xem ảnh `mo-phong-man-hinh-band.png` (mô phỏng bố cục, **không phải ảnh chụp thật**).

## Cách hiển thị bản đồ (đã làm lại theo cách BandNav làm)
Ban đầu mình dựng bản đồ bằng nét vẽ ngay trên band, nhưng Vela JS của Xiaomi **không có canvas**, nên cách đó không ra được hình như ảnh bạn gửi. BandNav (chế độ "Thông minh") làm khác: **điện thoại vẽ sẵn một ảnh bản đồ rồi gửi sang band**, band chỉ hiện ảnh. Bản này làm theo hướng đó:

```
GPS 1 Hz ─> NavEngine ─> mũi tên + mét + tên đường + rung (gói JSON nhỏ, 1–3 giây/lần)
         └─> MapRenderer: tải ô bản đồ, xoay theo hướng đi, vẽ tuyến xanh + mũi tên vị trí + biển tốc độ
                 └─> JPEG ─> chia gói 450 byte (base64) ─> Gadgetbridge ─> band ghép lại, ghi file, hiện ảnh
```
- Chế độ **Thông minh** (mặc định): chỉ gửi ảnh khi còn ≤ 300 m tới ngã rẽ, làm mới 4 giây/lần. **Luôn bật** là thử nghiệm (BandNav cũng cảnh báo chế độ này có thể làm band khởi động lại).
- Ảnh bản đồ chỉ có ở **chế độ bản đồ trong app** (vì cần hình học tuyến). Chế độ đọc thông báo Google Maps chỉ có mũi tên, mét, tên đường.

## Đã xác minh từ tài liệu chính thức
- Xiaomi Vela: thành phần `image` nhận png/jpg từ đường dẫn nội bộ; `@system.file` có `writeArrayBuffer` ghi vào `internal://cache/...`. Band 9 màn hình 192×490.
- Gadgetbridge đã gộp cài `.rpk` lên Mi Band (PR #5864, thử trên Band 9) và Intent API gửi tin tới app trên band (PR #7204).
- CARTO hiện **bắt buộc khóa API miễn phí** (tới 5 triệu ô/tháng, phi thương mại, giữ ghi nguồn).

## Trạng thái từng phần
| Phần | Trạng thái |
|---|---|
| `band-quickapp/dist/com.hanoinav.band.debug.1.0.0.rpk` | Đã build thật bằng `aiot build`. **Chưa chạy trên band** |
| Logic nhận ảnh trên band (giải mã base64, ghép gói lộn xộn/lặp/thiếu) | 5 test Node đạt (`node band-quickapp/test/band_test.js`) |
| Lõi dẫn đường + toán bản đồ + chia gói | 42 test Kotlin đạt (`core-tests/run.sh`) |
| App Android (trừ giao diện Compose) | Biên dịch sạch lỗi, gồm cả phần vẽ ảnh bản đồ. **Chưa chạy** |
| `MainActivity.kt` (giao diện) | Chưa qua trình biên dịch (cần Compose). Mình đã rà tay và sửa một lỗi thiếu import |
| Cả APK | Chưa build ở đây. Build bằng GitHub Actions hoặc Android Studio |

## Bước 1: Lấy file cài đặt
1. Tạo repo GitHub riêng tư, đẩy toàn bộ thư mục này lên (nhánh `main`).
2. Tab **Actions** → chờ `build` xong. Job `apk` đỏ thì gửi mình log lỗi, mình sửa.
3. Tải artifact `HanoiNav-apk` và `band-rpk` (hoặc dùng rpk có sẵn).

## Bước 2: Gadgetbridge (cầu nối)
1. Cài Gadgetbridge F-Droid 2026.11.1 (có cả hai tính năng trên). Nếu tin bị kẹt, đổi sang bản vá của BandNav (`gb-2026.11.1-bandnav`, mã vá mở, AGPL). Export dữ liệu trước khi gỡ bản cũ.
2. Ghép Band 9. Cần **auth key**: Mi Fitness → Hồ sơ → Giới thiệu ứng dụng này → chạm logo 10 lần → zip ở `Download/wearablelog`. **Xóa zip sau khi lấy khóa.**
3. Tắt hẳn Mi Fitness (Buộc dừng, tắt tự khởi chạy, thu quyền Thiết bị ở gần).
4. Xiaomi 13 (HyperOS): nếu Gadgetbridge kẹt ở "Connecting", dịch vụ Xiaomi Interconnectivity đang giành kết nối. BandNav xử lý bằng cách gỡ nó qua gỡ lỗi (mất Mi Share, khôi phục được). Chỉ làm khi gặp triệu chứng.
5. Bật Intent API (cài đặt chung) và *Allow messages to watch apps* (cài đặt riêng của thiết bị).
6. Cài rpk qua quản lý app của Gadgetbridge.

## Bước 3: Hanoi Nav
1. Cài APK. Tab **Device**: nhập MAC band, làm 4 nút chạy nền.
2. Tab **Screen**, chế độ bản đồ để **Tắt** → bấm **Hiện thử trên band**. Band hiện mũi tên rẽ phải + 200/100/50 m + rung là đường truyền đã thông.
3. Lấy khóa CARTO miễn phí (nút "Xin khóa miễn phí" trong tab Screen), dán vào ô khóa. Hoặc chọn "OSM chuẩn" (chỉ dùng nhẹ).
4. Chọn **Thông minh** → **Hiện thử trên band** lần nữa. App sẽ hiện ở tab Device dòng "Khung gần nhất: X KB, N gói". Nếu band không hiện ảnh hoặc giật: giảm chất lượng ảnh, tăng khoảng làm mới, rồi gửi mình con số X, N.
5. Đi thật: tab Directions → "Bản đồ trong app" → chọn điểm đến → Bắt đầu.

## Bảng test (ghi kết quả gửi mình)
| # | Việc | Kết quả |
|---|---|---|
| 1 | Gadgetbridge cài được rpk lên Band 9 | |
| 2 | Demo với bản đồ Tắt: mũi tên, mét, rung | |
| 3 | Tiếng Việt có dấu trên band (mặc định không bỏ dấu; ảnh bạn gửi cho thấy band hiện được) | |
| 4 | Demo với bản đồ Thông minh: có ảnh bản đồ không | |
| 5 | "Khung gần nhất": bao nhiêu KB / gói; thời gian từ lúc bấm tới lúc hiện ảnh | |
| 6 | Band có giật, khởi động lại, hay nóng khi nhận ảnh | |
| 7 | Đi thật 1 đoạn ngắn: tuyến xanh có khớp đường, xoay đúng hướng | |
| 8 | Lệch tuyến: báo "Lệch tuyến" rồi tính lại | |
| 9 | Google Maps mode: mũi tên/mét/tên đường theo thông báo | |
| 10 | Tắt màn hình điện thoại 10 phút vẫn cập nhật | |

## Chưa chắc chắn (nói thẳng)
- **Đường truyền ảnh là rủi ro số 1.** BandNav cho thấy việc này làm được, nhưng app của họ đóng mã nên mình không biết họ mã hóa và gửi thế nào. Mình gửi ảnh dưới dạng các tin base64 qua Intent API của Gadgetbridge; giới hạn kích thước tin và tốc độ thật trên Band 9 mình chưa biết, nên kích thước gói (450 byte) và nhịp gửi là con số bảo thủ để chỉnh sau khi thử.
- Band có hiện được ảnh từ `internal://cache` ngay sau khi ghi hay không chưa được thử. Nếu không, mình đổi sang đường dẫn khác (`internal://files`).
- Biển tốc độ chỉ hiện khi Valhalla trả `speed_limit` cho tuyến; dữ liệu OSM Việt Nam có thể thiếu.
- Ảnh bạn gửi bố trí ngang (chữ bên trái, bản đồ bên phải). Bản này bố trí dọc (chữ trên, bản đồ dưới) cho màn 192×490. Muốn kiểu ngang thì nói mình, nhưng cần biết app đó xoay màn hình bằng cách nào.
- Chưa có ghim điểm đến trên bản đồ (đang có tìm kiếm + dán link Google Maps). Hướng đi chỉ từ GPS khi chạy, chưa dùng la bàn.
- Định tuyến dùng server công cộng Valhalla của FOSSGIS, tìm địa điểm dùng Photon: đủ cho dùng cá nhân.
- Thông tin tuyến mang tính tham khảo, không có dữ liệu kẹt xe. Luôn theo biển báo.
