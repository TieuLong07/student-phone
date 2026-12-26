# studentphone: ghi chú bàn giao

Người dùng viết tiếng Việt, trả lời bằng tiếng Việt. Thường tự test trong game. Mã nguồn: repo GitHub `TieuLong07/student-phone`.

Mod NeoForge 1.21.1 (NeoForge 21.1.268, JDK 21), mod id `studentphone`, phục vụ modpack Zaku Gundam theo chủ đề trường học.
Tính năng và cách dùng: `README.md`. Khảo sát modpack: `docs/zaku-modpack.md`, phím: `docs/zaku-keys.md`.

## Lệnh
- Build và test: `./gradlew build runGameTestServer` (JAVA_HOME trỏ tới JDK 21). Jar ở `build/libs/`.
- Máy gốc (Windows) bị lỗi loopback của Gradle; cách sửa: `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=<thư mục dự án>/.gradle`.
- Chuỗi vi/en: sửa `tools/lang.py` rồi chạy `python -X utf8 tools/lang.py`. Texture, model, loot, tag: `python tools/make_assets.py`.

## Quy ước
- Server quyết định mọi thứ. Số dư chỉ đổi qua `PointService`. Dữ liệu lưu ở `SchoolData`.
- Block mới của trường phải thêm vào `SchoolProperty`.
- `tools/*.sh` dùng instance CamLauncher mặc định; máy khác đặt biến `INSTANCE` trỏ tới thư mục instance.
- Không ghi đè jar trong `mods` khi game đang chạy.

## Giới hạn với modpack
Jar Zaku là All rights reserved và kèm thông báo của tác giả xin công cụ AI không trích xuất asset, không giải mã,
không chép code decompile. Chỉ mở rộng bằng datapack, config, mod phụ (ID đăng ký, event NeoForge). Không đóng gói lại jar của họ.

## Tình trạng (2026-12-27)
- 16 game test qua. Cửa phòng tập đã được người dùng thử và chạy.
- Đã sửa: cửa mở được bằng tay, cửa VIP không phản hồi. Người dùng CHƯA xác nhận lại trong game.
- Ý tưởng chưa chốt: shop đồ Gundam, nhiệm vụ, bảng xếp hạng, đấu mecha tự phân thắng thua, nhắn tin.
