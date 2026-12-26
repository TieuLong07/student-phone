# Modpack Zaku 1.21.1: ghi chú khảo sát

Minecraft 1.21.1, NeoForge 21.1.268. Khảo sát ngày 26/12/2026, chỉ đọc, không sửa instance.

## Phần Gundam (tác giả zapho, All rights reserved)

- `zaku-core`: toàn bộ code (mod id `zaku`, "Mecha Framework"), cần GeckoLib. Phần lớn tên lớp đã bị làm rối.
- 9 gói `zaku-<series>-protected`: chỉ có asset, không có code.
- Tổng 144 mecha, 24 loại căn cứ (worldgen).

| Gói | Số mecha | Ví dụ (ID sau `zaku:`) |
|---|---|---|
| `zaku-uc_early` | 21 | rx_78_2, rgm79, ms07b, ms14s, acguy, … |
| `zaku-uc_mid` | 12 | zeta, zz_gundam, zaku_iii_custom, ex_s_gundam, nu_gundam, … |
| `zaku-uc_late` | 11 | mass_production_nu, alyzeus, xi_gundam, penelope, odysseus, … |
| `zaku-unicorn` | 12 | unicorn, full_armor_unicorn, unicorn_perfectibility, banshee_norn, phenex, … |
| `zaku-other` | 15 | god_gundam, gundam_x, turn_a, turn_x, gundam_barbatos, … |
| `zaku-seed` | 43 | strike_base, strike_aile, strike_sword, strike_launcher, strike_iwsp, … |
| `zaku-wing` | 6 | heavyarms_custom_ew, wing_zero_ew, sandrock_custom_tv, wing_zero_tv, heavyarms_custom_tv, … |
| `zaku-gn` | 24 | gundam_exia, gundam_dynames, gundam_kyrios, gundam_virtue, gundam_00, … |

Căn cứ: zeon_camp, acguy_coastal_base, gm_joint_outpost, zaku_service_base, jegan_airfield, mafty_camp, graze_quarry_base, ginn_fire_base, tieren_border_base, celestial_hidden_base, tieren_railyard, zaft_special_base, trinity_hideout, tekkadan_factory, sleeves_redoubt, titans_laboratory, meteor_hideout, neo_zeon_hangar, orb_coastal_base, nu_test_range, red_comet_base, celestial_final_base, unicorn_laboratory, dark_history_ruins.

- `zaku-distance`, `ring-view`: hiển thị ở tầm xa.
- `ring-field`: 24 loại block và bảo vệ block.
- `jawgiants`: người khổng lồ Attack on Titan (huyết thanh, dù).

## Mod lớn khác

- `pandora-awakens` (`avatarmod`): thế giới Avatar, hơn 800 block, 360 khóa item, có vai nhân vật và chiều không gian Pandora. Hỏi chọn vai khi vào thế giới mới.
- `redecoratethefuture`, `cfm-nfm`: nội thất. `waystones`: dịch chuyển.
- Còn lại là thư viện và tiện ích (bản đồ, shader/tầm nhìn xa, replay, skin, schematic).

## Vấn đề thấy được

- `zaku-benchmark-0.7.7.jar` (~810 MB) **không được nạp**: trùng mod id `zaku` với `zaku-core`, NeoForge chọn `0.7.7-series.1` (xem `debug.log`). Có thể chuyển ra khỏi `mods` để nhẹ pack.
- File `.deactivation` (betterfpsdist, cupboard, hai mod tên tiếng Trung) đang tắt.
- Với `studentphone`: nạp được, log không có lỗi nào từ mod. Các app, máy bán hàng, hub chưa thử trong pack này.

## Giới hạn khi "xào nấu"

- Các jar Zaku kèm `AI-USE-NOTICE.txt`: tác giả yêu cầu công cụ AI không xuất model/texture/âm thanh, không tìm cách giải mã, không sao chép code sau dịch ngược. Asset và file ngôn ngữ trong bản `protected` đã mã hóa.
- Giấy phép All rights reserved: không phát hành lại jar đã sửa nếu chưa được tác giả cho phép. IP Gundam thuộc chủ sở hữu.

## Cách mở rộng không cần sửa jar của họ

1. **Datapack**: công thức (25), loot table (61), tag (18), worldgen (392) của `zaku` là JSON đọc được, ghi đè được.
2. **Addon riêng** (mở rộng `studentphone`): dùng ID trong registry và sự kiện của NeoForge, không cần biên dịch cùng code Zaku. Ý tưởng:
   - thưởng điểm khi hạ lính/mecha địch;
   - máy bán hàng bán đạn, nhiên liệu, đồ phi công `zaku:*`;
   - trận cược bằng mecha, tự phân thắng thua khi mecha bị hạ (cần thử trong game xem sự kiện nào phát ra);
   - app trên điện thoại: gọi mecha, xem chiến tích.
3. **Config**: `config/zaku-*-server.toml`.
4. Muốn sửa sâu (thêm vũ khí, đổi cơ chế mecha): xin tác giả mã nguồn hoặc API.
