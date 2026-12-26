package com.studentphone.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.studentphone.StudentPhone;
import com.studentphone.block.VendingSlot;
import com.studentphone.school.AdminAction;
import com.studentphone.school.Door;
import com.studentphone.school.Duel;
import com.studentphone.school.LedgerEntry;
import com.studentphone.school.Msg;
import com.studentphone.school.Note;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.StringRepresentable;

/** All messages. "S2C" records carry state to show; "C2S" records only state what the player wants. */
public final class Payloads {
    private Payloads() {}

    /** A payload's id and wire format. */
    public record Kind<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        static <T extends CustomPacketPayload> Kind<T> of(String name, Codec<T> codec) {
            return new Kind<>(new CustomPacketPayload.Type<>(StudentPhone.id(name)), ByteBufCodecs.fromCodecWithRegistries(codec));
        }
    }

    // ---- pieces ----

    public record Profile(String name, int age, String code, String grade) {
        static final Codec<Profile> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Profile::name),
                Codec.INT.fieldOf("age").forGetter(Profile::age),
                Codec.STRING.fieldOf("code").forGetter(Profile::code),
                Codec.STRING.fieldOf("grade").forGetter(Profile::grade)
        ).apply(i, Profile::new));
    }

    public record DuelView(int id, String nameA, String codeA, String nameB, String codeB, int stake, long startedAt, Duel.Status status) {
        static final Codec<DuelView> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("id").forGetter(DuelView::id),
                Codec.STRING.fieldOf("na").forGetter(DuelView::nameA),
                Codec.STRING.fieldOf("ca").forGetter(DuelView::codeA),
                Codec.STRING.fieldOf("nb").forGetter(DuelView::nameB),
                Codec.STRING.fieldOf("cb").forGetter(DuelView::codeB),
                Codec.INT.fieldOf("stake").forGetter(DuelView::stake),
                Codec.LONG.fieldOf("at").forGetter(DuelView::startedAt),
                Duel.Status.CODEC.fieldOf("status").forGetter(DuelView::status)
        ).apply(i, DuelView::new));
    }

    public record LobbyView(String name, String code, int stake, int secondsLeft, boolean mine) {
        static final Codec<LobbyView> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(LobbyView::name),
                Codec.STRING.fieldOf("code").forGetter(LobbyView::code),
                Codec.INT.fieldOf("stake").forGetter(LobbyView::stake),
                Codec.INT.fieldOf("left").forGetter(LobbyView::secondsLeft),
                Codec.BOOL.fieldOf("mine").forGetter(LobbyView::mine)
        ).apply(i, LobbyView::new));
    }

    public enum HubMode implements StringRepresentable {
        REGISTER, JUDGE;

        static final Codec<HubMode> CODEC = StringRepresentable.fromEnum(HubMode::values);

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    // ---- S2C ----

    /** {@code open} opens the phone; otherwise an already open phone is refreshed. No profile means not registered yet. */
    public record PhoneState(boolean open, Optional<Profile> profile, long points, int checkInReward, boolean canCheckIn, int unread,
                             List<LedgerEntry> history, List<Note> notes, List<DuelView> duels) implements CustomPacketPayload {
        static final Kind<PhoneState> KIND = Kind.of("phone_state", RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("open").forGetter(PhoneState::open),
                Profile.CODEC.optionalFieldOf("profile").forGetter(PhoneState::profile),
                Codec.LONG.fieldOf("points").forGetter(PhoneState::points),
                Codec.INT.fieldOf("reward").forGetter(PhoneState::checkInReward),
                Codec.BOOL.fieldOf("can_check_in").forGetter(PhoneState::canCheckIn),
                Codec.INT.fieldOf("unread").forGetter(PhoneState::unread),
                LedgerEntry.CODEC.listOf().fieldOf("history").forGetter(PhoneState::history),
                Note.CODEC.listOf().fieldOf("notes").forGetter(PhoneState::notes),
                DuelView.CODEC.listOf().fieldOf("duels").forGetter(PhoneState::duels)
        ).apply(i, PhoneState::new)));

        @Override
        public Type<PhoneState> type() { return KIND.type(); }
    }

    /** A notification to pop up. */
    public record Popup(Msg message) implements CustomPacketPayload {
        static final Kind<Popup> KIND = Kind.of("popup", Msg.CODEC.xmap(Popup::new, Popup::message));

        @Override
        public Type<Popup> type() { return KIND.type(); }
    }

    /** Result of the last action, shown in the open screen. */
    public record Feedback(boolean ok, Msg message) implements CustomPacketPayload {
        static final Kind<Feedback> KIND = Kind.of("feedback", RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("ok").forGetter(Feedback::ok),
                Msg.CODEC.fieldOf("message").forGetter(Feedback::message)
        ).apply(i, Feedback::new)));

        @Override
        public Type<Feedback> type() { return KIND.type(); }
    }

    /** Who a transfer would go to, for the confirmation page. */
    public record TransferPreview(String code, String name, int amount) implements CustomPacketPayload {
        static final Kind<TransferPreview> KIND = Kind.of("transfer_preview", RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("code").forGetter(TransferPreview::code),
                Codec.STRING.fieldOf("name").forGetter(TransferPreview::name),
                Codec.INT.fieldOf("amount").forGetter(TransferPreview::amount)
        ).apply(i, TransferPreview::new)));

        @Override
        public Type<TransferPreview> type() { return KIND.type(); }
    }

    public record VendingState(BlockPos pos, boolean open, boolean edit, long points, int orderSeconds, List<VendingSlot> slots) implements CustomPacketPayload {
        static final Kind<VendingState> KIND = Kind.of("vending_state", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(VendingState::pos),
                Codec.BOOL.fieldOf("open").forGetter(VendingState::open),
                Codec.BOOL.fieldOf("edit").forGetter(VendingState::edit),
                Codec.LONG.fieldOf("points").forGetter(VendingState::points),
                Codec.INT.fieldOf("order_seconds").forGetter(VendingState::orderSeconds),
                VendingSlot.CODEC.listOf().fieldOf("slots").forGetter(VendingState::slots)
        ).apply(i, VendingState::new)));

        @Override
        public Type<VendingState> type() { return KIND.type(); }
    }

    /** The machine now waits for this slot to be paid by phone. */
    public record VendingSelected(BlockPos pos, int slot) implements CustomPacketPayload {
        static final Kind<VendingSelected> KIND = Kind.of("vending_selected", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(VendingSelected::pos),
                Codec.INT.fieldOf("slot").forGetter(VendingSelected::slot)
        ).apply(i, VendingSelected::new)));

        @Override
        public Type<VendingSelected> type() { return KIND.type(); }
    }

    /** {@code duels}: when judging, all active duels; when registering, only the viewer's own active duel. */
    public record HubState(BlockPos pos, boolean open, HubMode mode, long points, int minStake, int maxStake,
                           Optional<LobbyView> lobby, List<DuelView> duels) implements CustomPacketPayload {
        static final Kind<HubState> KIND = Kind.of("hub_state", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(HubState::pos),
                Codec.BOOL.fieldOf("open").forGetter(HubState::open),
                HubMode.CODEC.fieldOf("mode").forGetter(HubState::mode),
                Codec.LONG.fieldOf("points").forGetter(HubState::points),
                Codec.INT.fieldOf("min").forGetter(HubState::minStake),
                Codec.INT.fieldOf("max").forGetter(HubState::maxStake),
                LobbyView.CODEC.optionalFieldOf("lobby").forGetter(HubState::lobby),
                DuelView.CODEC.listOf().fieldOf("duels").forGetter(HubState::duels)
        ).apply(i, HubState::new)));

        @Override
        public Type<HubState> type() { return KIND.type(); }
    }

    public record Student(UUID id, String player, Optional<Profile> profile, long points, boolean teacher) {
        static final Codec<Student> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Student::id),
                Codec.STRING.fieldOf("player").forGetter(Student::player),
                Profile.CODEC.optionalFieldOf("profile").forGetter(Student::profile),
                Codec.LONG.fieldOf("points").forGetter(Student::points),
                Codec.BOOL.fieldOf("teacher").forGetter(Student::teacher)
        ).apply(i, Student::new));
    }

    /** For the admin tablet. Students without a profile are players who are online. */
    public record AdminState(boolean open, List<Student> students, List<DuelView> duels, List<Door> doors) implements CustomPacketPayload {
        static final Kind<AdminState> KIND = Kind.of("admin_state", RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("open").forGetter(AdminState::open),
                Student.CODEC.listOf().fieldOf("students").forGetter(AdminState::students),
                DuelView.CODEC.listOf().fieldOf("duels").forGetter(AdminState::duels),
                Door.CODEC.listOf().fieldOf("doors").forGetter(AdminState::doors)
        ).apply(i, AdminState::new)));

        @Override
        public Type<AdminState> type() { return KIND.type(); }
    }

    /** Whether the receiving player is a school admin. */
    public record Role(boolean admin) implements CustomPacketPayload {
        static final Kind<Role> KIND = Kind.of("role", Codec.BOOL.xmap(Role::new, Role::admin));

        @Override
        public Type<Role> type() { return KIND.type(); }
    }

    /** The price board shown before entering a training room. */
    public record GymOffer(BlockPos pos, String room, int price, int minutes, long points) implements CustomPacketPayload {
        static final Kind<GymOffer> KIND = Kind.of("gym_offer", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(GymOffer::pos),
                Codec.STRING.fieldOf("room").forGetter(GymOffer::room),
                Codec.INT.fieldOf("price").forGetter(GymOffer::price),
                Codec.INT.fieldOf("minutes").forGetter(GymOffer::minutes),
                Codec.LONG.fieldOf("points").forGetter(GymOffer::points)
        ).apply(i, GymOffer::new)));

        @Override
        public Type<GymOffer> type() { return KIND.type(); }
    }

    /** The running visit, for the corner of the screen and the phone. {@code elapsed} is in-game minutes. */
    public record GymStatus(boolean active, String room, long elapsed, long spent, long points, int price, int minutes) implements CustomPacketPayload {
        static final Kind<GymStatus> KIND = Kind.of("gym_status", RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("active").forGetter(GymStatus::active),
                Codec.STRING.fieldOf("room").forGetter(GymStatus::room),
                Codec.LONG.fieldOf("elapsed").forGetter(GymStatus::elapsed),
                Codec.LONG.fieldOf("spent").forGetter(GymStatus::spent),
                Codec.LONG.fieldOf("points").forGetter(GymStatus::points),
                Codec.INT.fieldOf("price").forGetter(GymStatus::price),
                Codec.INT.fieldOf("minutes").forGetter(GymStatus::minutes)
        ).apply(i, GymStatus::new)));

        @Override
        public Type<GymStatus> type() { return KIND.type(); }
    }

    // ---- C2S ----

    public record GymEnter(BlockPos pos) implements CustomPacketPayload {
        static final Kind<GymEnter> KIND = Kind.of("gym_enter", BlockPos.CODEC.xmap(GymEnter::new, GymEnter::pos));

        @Override
        public Type<GymEnter> type() { return KIND.type(); }
    }

    /** With a member: adds or removes that student. Otherwise saves the name and price. */
    public record DoorEdit(GlobalPos door, String name, int price, int minutes, Optional<UUID> member) implements CustomPacketPayload {
        static final Kind<DoorEdit> KIND = Kind.of("door_edit", RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("door").forGetter(DoorEdit::door),
                Codec.string(0, 64).fieldOf("name").forGetter(DoorEdit::name),
                Codec.INT.fieldOf("price").forGetter(DoorEdit::price),
                Codec.INT.fieldOf("minutes").forGetter(DoorEdit::minutes),
                UUIDUtil.CODEC.optionalFieldOf("member").forGetter(DoorEdit::member)
        ).apply(i, DoorEdit::new)));

        @Override
        public Type<DoorEdit> type() { return KIND.type(); }
    }

    public record AdminDo(AdminAction action, UUID target, String name, int age, String grade, int number) implements CustomPacketPayload {
        static final Kind<AdminDo> KIND = Kind.of("admin_do", RecordCodecBuilder.create(i -> i.group(
                AdminAction.CODEC.fieldOf("action").forGetter(AdminDo::action),
                UUIDUtil.CODEC.fieldOf("target").forGetter(AdminDo::target),
                Codec.string(0, 64).fieldOf("name").forGetter(AdminDo::name),
                Codec.INT.fieldOf("age").forGetter(AdminDo::age),
                Codec.string(0, 32).fieldOf("grade").forGetter(AdminDo::grade),
                Codec.INT.fieldOf("number").forGetter(AdminDo::number)
        ).apply(i, AdminDo::new)));

        @Override
        public Type<AdminDo> type() { return KIND.type(); }
    }

    public record CheckIn() implements CustomPacketPayload {
        static final Kind<CheckIn> KIND = Kind.of("check_in", Codec.unit(CheckIn::new));

        @Override
        public Type<CheckIn> type() { return KIND.type(); }
    }

    public record ReadNotes() implements CustomPacketPayload {
        static final Kind<ReadNotes> KIND = Kind.of("read_notes", Codec.unit(ReadNotes::new));

        @Override
        public Type<ReadNotes> type() { return KIND.type(); }
    }

    /** Asks for a preview, or with {@code confirmed} performs the transfer. */
    public record Transfer(String code, int amount, boolean confirmed) implements CustomPacketPayload {
        static final Kind<Transfer> KIND = Kind.of("transfer", RecordCodecBuilder.create(i -> i.group(
                Codec.string(1, 32).fieldOf("code").forGetter(Transfer::code),
                Codec.INT.fieldOf("amount").forGetter(Transfer::amount),
                Codec.BOOL.fieldOf("confirmed").forGetter(Transfer::confirmed)
        ).apply(i, Transfer::new)));

        @Override
        public Type<Transfer> type() { return KIND.type(); }
    }

    public record VendingSelect(BlockPos pos, int slot) implements CustomPacketPayload {
        static final Kind<VendingSelect> KIND = Kind.of("vending_select", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(VendingSelect::pos),
                Codec.INT.fieldOf("slot").forGetter(VendingSelect::slot)
        ).apply(i, VendingSelect::new)));

        @Override
        public Type<VendingSelect> type() { return KIND.type(); }
    }

    /** {@code source}: index in the editor's inventory whose stack becomes the product, {@link #KEEP} or {@link #CLEAR}. */
    public record VendingEdit(BlockPos pos, int slot, int source, int price, int stock, boolean infinite) implements CustomPacketPayload {
        public static final int KEEP = -1;
        public static final int CLEAR = -2;

        static final Kind<VendingEdit> KIND = Kind.of("vending_edit", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(VendingEdit::pos),
                Codec.INT.fieldOf("slot").forGetter(VendingEdit::slot),
                Codec.INT.fieldOf("source").forGetter(VendingEdit::source),
                Codec.INT.fieldOf("price").forGetter(VendingEdit::price),
                Codec.INT.fieldOf("stock").forGetter(VendingEdit::stock),
                Codec.BOOL.fieldOf("infinite").forGetter(VendingEdit::infinite)
        ).apply(i, VendingEdit::new)));

        @Override
        public Type<VendingEdit> type() { return KIND.type(); }
    }

    public record HubOpen(BlockPos pos, int stake) implements CustomPacketPayload {
        static final Kind<HubOpen> KIND = Kind.of("hub_open", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(HubOpen::pos),
                Codec.INT.fieldOf("stake").forGetter(HubOpen::stake)
        ).apply(i, HubOpen::new)));

        @Override
        public Type<HubOpen> type() { return KIND.type(); }
    }

    public record HubWithdraw(BlockPos pos) implements CustomPacketPayload {
        static final Kind<HubWithdraw> KIND = Kind.of("hub_withdraw", BlockPos.CODEC.xmap(HubWithdraw::new, HubWithdraw::pos));

        @Override
        public Type<HubWithdraw> type() { return KIND.type(); }
    }

    /** Repeats what the opponent saw, so the server can refuse if the lobby changed. */
    public record HubAccept(BlockPos pos, String challengerCode, int stake) implements CustomPacketPayload {
        static final Kind<HubAccept> KIND = Kind.of("hub_accept", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(HubAccept::pos),
                Codec.string(1, 32).fieldOf("code").forGetter(HubAccept::challengerCode),
                Codec.INT.fieldOf("stake").forGetter(HubAccept::stake)
        ).apply(i, HubAccept::new)));

        @Override
        public Type<HubAccept> type() { return KIND.type(); }
    }

    public record HubJudge(BlockPos pos, int duel, Duel.Status outcome) implements CustomPacketPayload {
        static final Kind<HubJudge> KIND = Kind.of("hub_judge", RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(HubJudge::pos),
                Codec.INT.fieldOf("duel").forGetter(HubJudge::duel),
                Duel.Status.CODEC.fieldOf("outcome").forGetter(HubJudge::outcome)
        ).apply(i, HubJudge::new)));

        @Override
        public Type<HubJudge> type() { return KIND.type(); }
    }
}
