package com.studentphone.school;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Everything the school knows, saved with the overworld. */
public final class SchoolData extends SavedData {
    private static final String FILE = "studentphone_school";
    private static final int KEEP_FINISHED_DUELS = 200;

    private record Saved(List<Account> accounts, List<Duel> duels, List<UUID> teachers, int nextStudent, int nextDuel, List<UUID> admins, List<Door> doors) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
                Account.CODEC.listOf().fieldOf("accounts").forGetter(Saved::accounts),
                Duel.CODEC.listOf().fieldOf("duels").forGetter(Saved::duels),
                UUIDUtil.CODEC.listOf().fieldOf("teachers").forGetter(Saved::teachers),
                Codec.INT.fieldOf("next_student").forGetter(Saved::nextStudent),
                Codec.INT.fieldOf("next_duel").forGetter(Saved::nextDuel),
                UUIDUtil.CODEC.listOf().optionalFieldOf("admins", List.of()).forGetter(Saved::admins),
                Door.CODEC.listOf().optionalFieldOf("doors", List.of()).forGetter(Saved::doors)
        ).apply(i, Saved::new));
    }

    /** A challenger waiting at a hub. No points are held yet, so it is not saved. */
    public record Lobby(UUID challenger, int stake, long expiresAt) {}

    private final Map<UUID, Account> accounts = new LinkedHashMap<>();
    /** Oldest first. */
    final List<Duel> duels = new ArrayList<>();
    final Set<UUID> teachers = new LinkedHashSet<>();
    final Set<UUID> admins = new LinkedHashSet<>();
    final Map<GlobalPos, Door> doors = new LinkedHashMap<>();
    /** Visits to training rooms, by student. They end with the server, so they are not saved. */
    final Map<UUID, GymService.Session> sessions = new HashMap<>();
    int nextSession = 1;
    int nextStudent = 1;
    int nextDuel = 1;
    final Map<GlobalPos, Lobby> lobbies = new HashMap<>();

    public static SchoolData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(SchoolData::new, SchoolData::load), FILE);
    }

    public static SchoolData load(CompoundTag tag, HolderLookup.Provider registries) {
        Saved saved = Saved.CODEC.parse(NbtOps.INSTANCE, tag.get("school")).getOrThrow();
        SchoolData data = new SchoolData();
        saved.accounts().forEach(data::put);
        data.duels.addAll(saved.duels());
        data.teachers.addAll(saved.teachers());
        data.nextStudent = saved.nextStudent();
        data.nextDuel = saved.nextDuel();
        data.admins.addAll(saved.admins());
        saved.doors().forEach(d -> data.doors.put(d.pos(), d));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        Saved saved = new Saved(List.copyOf(accounts.values()), List.copyOf(duels), List.copyOf(teachers), nextStudent, nextDuel, List.copyOf(admins), List.copyOf(doors.values()));
        tag.put("school", Saved.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow());
        return tag;
    }

    void put(Account account) {
        accounts.put(account.id(), account);
    }

    public Collection<Account> accounts() {
        return Collections.unmodifiableCollection(accounts.values());
    }

    public Optional<Account> account(UUID id) {
        return Optional.ofNullable(accounts.get(id));
    }

    public Optional<Account> byCode(String code) {
        String wanted = code.strip();
        return accounts.values().stream().filter(a -> a.code().equalsIgnoreCase(wanted)).findFirst();
    }

    /** Registered by command. Server operators are admins without being listed. */
    public boolean isRegisteredAdmin(UUID id) {
        return admins.contains(id);
    }

    public Collection<Door> doors() {
        return Collections.unmodifiableCollection(doors.values());
    }

    public Optional<GymService.Session> session(UUID student) {
        return Optional.ofNullable(sessions.get(student));
    }

    public boolean isTeacher(UUID id) {
        return teachers.contains(id);
    }

    public List<Duel> activeDuels() {
        return duels.stream().filter(Duel::active).toList();
    }

    public Optional<Duel> activeDuelOf(UUID player) {
        return duels.stream().filter(d -> d.active() && d.involves(player)).findFirst();
    }

    /** Newest first. */
    public List<Duel> duelsOf(UUID player, int limit) {
        return duels.reversed().stream().filter(d -> d.involves(player)).limit(limit).toList();
    }

    /** Drops the oldest finished duels. Active ones hold points and are never dropped. */
    void trimDuels() {
        long finished = duels.stream().filter(d -> !d.active()).count();
        for (var it = duels.iterator(); finished > KEEP_FINISHED_DUELS && it.hasNext(); ) {
            if (!it.next().active()) {
                it.remove();
                finished--;
            }
        }
    }
}
