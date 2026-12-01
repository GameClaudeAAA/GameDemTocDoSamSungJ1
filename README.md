# Đêm Tốc Độ + Dọn dẹp J1

Hai ứng dụng Android nhỏ, viết để chạy mượt trên máy cũ **Samsung Galaxy J1 (SM-J120H, Android 5.1.1, RAM 1 GB)**. Cả hai vẫn chạy được trên Android 4.1 trở lên.

## Đêm Tốc Độ (`dem-toc-do/`)
Game đua xe giả 3D, vẽ bằng Canvas. Không dùng thư viện ngoài, file ảnh hay file âm thanh.

- **5 bản đồ:** Thành Phố Đêm, Biển Hoàng Hôn, Đèo Sương Mù, Sa Mạc Đỏ, Núi Tuyết.
- **Đua giải:** mỗi bản đồ 5 chặng, tổng 75 sao. Có đối thủ AI, va chạm, hạ gục bằng nitro.
- **Chế độ khác:**
  - Chạy tự do
  - Xe tải chở hàng
  - Cảnh sát rượt
- **Lối chơi:** drift, nitro, nhảy dốc, lộn vòng và xoay 360°.
- **Góc nhìn:** sau xe hoặc trong xe (vô lăng, đồng hồ, gương chiếu hậu).
- **Tiến trình:** gara mua xe và nâng cấp, thành tích, quà hằng ngày.
- **Âm thanh:** tự tổng hợp bằng `AudioTrack`, gồm động cơ, nitro, drift, còi cảnh sát và hiệu ứng.
- **Điều khiển:** nút bấm, hoặc nghiêng máy.

## Dọn dẹp J1 (`j1-cleaner/`)
Ứng dụng liệt kê toàn bộ app trong máy kèm dung lượng. Từ đó bạn quyết định giữ, tắt hay gỡ app nào, và dọn bộ nhớ đệm.

## Cài nhanh
APK đã build sẵn nằm trong `apk/`:

```
adb install -r apk/DemTocDo.apk
adb install -r apk/DonDepJ1.apk
```

## Tự build (Linux, không cần Gradle)
Cần các gói Ubuntu/Debian: `aapt`, `dalvik-exchange`, `zipalign`, `apksigner`, `android-sdk-platform-23` và JDK.

```
cd dem-toc-do
KS_PASS=matkhau_cua_ban bash build.sh   # ra file out/DemTocDo.apk
```

Lần build đầu, `build.sh` tự tạo keystore `key.jks` (file này không được đưa lên git). Nếu APK được ký bằng khóa khác với bản đã cài, bạn phải gỡ bản cũ trước khi cài bản mới, và dữ liệu game sẽ mất.
