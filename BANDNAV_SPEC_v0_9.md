# BandNav v0.9 – Đặc tả (Android Kotlin/Compose + .rpk Vela)

## Phạm vi
- Cam kết: `.apk` + `.rpk` cho Xiaomi Smart Band 9 (192×490, pill).
- Làm sau, khi có máy thử: Band 9 Pro, Band 10, Band 8 Pro, Watch S4/S5, Redmi Watch 5/6.
- Amazfit, Huawei: chỉ xem trước. Danh sách và thông số profile lấy theo `DEVICE_PROFILES` trong file prototype.
- Bỏ Vietmap Live.

## Ràng buộc
- Đọc code hiện có trước khi sửa. Không đổi định dạng gói, UUID, chunking, intent/action đang nói chuyện với Gadgetbridge.
- HTML prototype chỉ là mẫu giao diện, không chép logic giả lập.
- Nhánh `feat/v0.9`, mỗi module một commit; CI xanh đủ `.apk` và `.rpk` rồi mới mở PR.

## Giao diện
3 tab như prototype (Bản đồ, Thiết bị, Cài đặt), giữ rung báo rẽ (50/150/300 m), nạp nhật ký Mi Fitness, thông báo dự phòng, quyền chạy nền.

## Module (làm theo thứ tự)
1. **Khoảng cách**: ≥1000 m: "1,3 km"; 100–999 m: làm tròn 50 m, ra 1000 thì "1,0 km"; <100 m: từng mét. Có unit test.
2. **Tìm kiếm**: tên, tọa độ, link Maps (app tự theo redirect link rút gọn), chạm giữ bản đồ, lịch sử, Nhà/Cơ quan. Nhận "Chia sẻ" từ Google Maps. Geocoder sau một interface; Nominatim công cộng chỉ để thử (tối đa 1 yêu cầu/giây, không gợi ý khi đang gõ).
3. **Tuyến đường**: Valhalla `motor_scooter`/`auto`/`pedestrian`, tối đa 3 tuyến, tránh cao tốc/phí/phà. URL máy chủ cấu hình được.
4. **Dẫn đường**: foreground service, GPS thật, bám tuyến; lệch >50 m trong 5 giây thì tính lại (giãn ít nhất 10 giây). Mất mạng vẫn đi theo tuyến đã tải.
5. **Đồng hồ**: chế độ chữ và bản đồ; chỉ gửi khi dữ liệu đổi; mất kết nối thì tự nối lại và báo trên điện thoại.
6. **Kiểm tra kết nối**: một màn hình xanh/đỏ cho Gadgetbridge, quyền vị trí, chạy nền, app đồng hồ; nút gửi thử.
7. **(Tùy chọn, thử sau) Đọc thông báo Google Maps** làm nguồn chỉ dẫn thay thế. Chỉ khi bật công tắc; phải ghi log thông báo thật trên máy trước khi viết bộ đọc.
8. **(Để sau) Giới hạn tốc độ** từ OSM `maxspeed`; không có dữ liệu thì ẩn, không đoán.
