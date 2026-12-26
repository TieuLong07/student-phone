# Student Phone (Điện thoại học viên)

Mod NeoForge cho Minecraft 1.21.1. Cần cài trên **cả server và máy người chơi**.

Cài đặt: chép `build/libs/studentphone-1.0.0.jar` vào thư mục `mods`.

## Bắt đầu nhanh (admin)

1. Tạo hồ sơ: `/school student create <người chơi> <tuổi> <khối lớp> <họ tên>`
   Ví dụ: `/school student create Steve 16 10A3 Nguyễn Văn An`. Khối lớp có dấu cách hoặc dấu tiếng Việt thì đặt trong ngoặc kép: `"Khối 10"`.
2. Phát điện thoại: `/give Steve studentphone:phone`, hoặc để học viên tự chế (6 hạt sắt, 2 tấm kính, 1 redstone).
3. Lấy máy bán hàng và hub trong tab sáng tạo "Điện thoại học viên" rồi đặt xuống. Chỉ admin (op cấp 2) đặt và phá được.
4. Chỉ định giáo viên: `/school teacher add <người chơi>`.

## Sử dụng

| Việc | Cách làm |
|---|---|
| Mở điện thoại | Cầm điện thoại, chuột phải vào không khí |
| Mua hàng | Chuột phải vào máy, chọn món, bấm "Đi quét", rồi cầm điện thoại chuột phải vào máy |
| Chỉnh hàng | Admin/giáo viên: tay không, giữ Shift và chuột phải vào máy |
| Khiêu chiến | Cầm điện thoại chuột phải vào hub, nhập mức cược. Đối thủ quét cùng hub trong 60 giây |
| Phân xử | Admin/giáo viên: không cầm điện thoại, chuột phải vào hub |

Lưu ý:
- Số lượng hàng trong máy là con số do người quản lý nhập, không lấy từ rương. Vì vậy giáo viên có thể bán bất kỳ món nào họ đang có mẫu; chỉ giao quyền cho người tin cậy.
- Không ai tự phân xử được trận của mình. Trận chưa phân xử vẫn được giữ khi restart server.

## Lệnh

| Lệnh | Quyền |
|---|---|
| `/school student create\|edit\|info ...` | Giáo viên |
| `/school duel list`, `settle <số trận> a\|b`, `cancel <số trận>` | Giáo viên |
| `/school points add\|remove\|set <người chơi> <số>` | Admin |
| `/school teacher add\|remove <người chơi>` | Admin |

## Cấu hình

`<world>/serverconfig/studentphone-server.toml`: điểm khởi đầu, điểm danh, mức cược, thời gian chờ, tiền tố mã học viên.

## Nối với mod Gundam

Lắng nghe trên `NeoForge.EVENT_BUS` (phía server):
- `com.studentphone.api.DuelStartedEvent`: đã giữ cược, có thể đưa hai người vào sân đấu.
- `com.studentphone.api.DuelSettledEvent`: đã trả thưởng hoặc hoàn cược.

## Phát triển

```
gradlew build                 # tạo jar trong build/libs
gradlew runGameTestServer     # kiểm thử tự động
gradlew runClient             # mở game có mod
bash tools/demo.sh            # hai client tự chơi thử mọi tính năng, ảnh trong build/demo
python tools/make_assets.py   # vẽ lại texture, model
python tools/lang.py          # tạo lại bản dịch
```

Cần JDK 21. Nếu Gradle báo `Unable to establish loopback connection`, đặt biến môi trường trước khi chạy (PowerShell):

```
$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=D:/2026WORK/student-phone/.gradle"
```

## Máy quản trị

Người vận hành server (op) đăng ký quản trị viên bằng lệnh, máy được phát tự động nếu người đó đang online:

```
/school admin add <tên người chơi>
```

Cầm máy và chuột phải để: tạo, sửa hồ sơ; cộng, trừ, đặt điểm; cho làm giáo viên; phát điện thoại; phân xử trận.
Máy bán hàng vẫn chỉnh bằng cách ngồi (shift) và chuột phải vào máy.

## Phòng tập và phòng VIP

Đặt **Cửa phòng tập** hoặc **Cửa phòng VIP** khi đang **đứng ngoài phòng, nhìn vào trong**. Phòng phải kín, cửa là lối duy nhất.

- Phòng tập: cầm điện thoại chuột phải vào cửa, xem bảng giá, bấm Vào tập. Mặc định 1 điểm cho mỗi 10 phút trong game,
  chỉ tính khối đủ. Đi ra thì chuột phải vào cửa từ bên trong. Chết, thoát game, dịch chuyển: tự kết thúc.
  Hết điểm thì được đưa ra ngoài.
- Phòng VIP: chỉ học viên trong danh sách mở được, không tốn điểm. Giáo viên và admin cũng phải có trong danh sách.
- Chỉ quét điện thoại mới mở được cửa, cả khi đi ra (trong người không có điện thoại thì vẫn ra được).
- Đặt ngược chiều? Đứng **bên ngoài**, cầm máy quản trị chuột phải vào cửa.
- Máy quản trị, tab **Cửa**: đổi tên, giá, danh sách VIP.
- Một ngày đêm trong game mặc định dài 60 phút thật (`dayLengthMinutes`), đồng hồ điện thoại theo giờ trong game.

## Thưởng điểm khi hạ địch

Hạ lính hoặc phi công của mod Zaku được cộng điểm (mặc định: lính 5, phi công 10), tối đa 200 điểm mỗi ngày.
Người chơi cần có hồ sơ học viên và không ở chế độ sáng tạo. Chỉnh trong `<thế giới>/serverconfig/studentphone-server.toml`:
`killRewards` (dạng `"mod:entity=điểm"`) và `killDailyCap` (0 là không giới hạn).
