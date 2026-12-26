package com.studentphone;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Per-world settings, stored in {@code <world>/serverconfig/studentphone-server.toml}. */
public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue STARTING_POINTS = B
            .comment("Points given once, when the school creates a student profile")
            .defineInRange("startingPoints", 100, 0, 1_000_000);
    public static final ModConfigSpec.IntValue DAILY_CHECK_IN = B
            .comment("Points for the daily check-in. 0 disables check-in")
            .defineInRange("dailyCheckIn", 10, 0, 1_000_000);
    public static final ModConfigSpec.IntValue MIN_STAKE = B
            .comment("Smallest stake allowed in a challenge")
            .defineInRange("minStake", 1, 1, 1_000_000);
    public static final ModConfigSpec.IntValue MAX_STAKE = B
            .comment("Largest stake allowed in a challenge")
            .defineInRange("maxStake", 1000, 1, 1_000_000);
    public static final ModConfigSpec.IntValue LOBBY_SECONDS = B
            .comment("How long a hub waits for an opponent")
            .defineInRange("lobbySeconds", 60, 5, 3600);
    public static final ModConfigSpec.IntValue ORDER_SECONDS = B
            .comment("How long a vending machine keeps a selection before it must be scanned")
            .defineInRange("orderSeconds", 30, 5, 600);
    public static final ModConfigSpec.ConfigValue<String> CODE_PREFIX = B
            .comment("Prefix of generated student codes (1-6 letters or digits)")
            .define("codePrefix", "HV", o -> o instanceof String s && s.matches("[A-Za-z0-9]{1,6}"));

    public static final ModConfigSpec.ConfigValue<List<? extends String>> KILL_REWARDS = B
            .comment("Points for defeating a creature, as \"mod:entity=points\". Ids of mods that are not installed are ignored")
            .defineListAllowEmpty("killRewards", List.of(
            "zaku:zeon_infantry=5",
            "zaku:zeon_pilot=10",
            "zaku:federation_infantry=5",
            "zaku:federation_pilot=10",
            "zaku:mafty_infantry=5",
            "zaku:mafty_pilot=10",
            "zaku:zaft_infantry=5",
            "zaku:zaft_pilot=10",
            "zaku:gjallarhorn_infantry=5",
            "zaku:gjallarhorn_pilot=10",
            "zaku:hrl_infantry=5",
            "zaku:hrl_pilot=10",
            "zaku:camp_zeon_infantry=5",
            "zaku:camp_zeon_pilot=10",
            "zaku:camp_federation_infantry=5",
            "zaku:camp_federation_pilot=10",
            "zaku:camp_hrl_infantry=5",
            "zaku:camp_hrl_pilot=10",
            "zaku:camp_celestial_infantry=5",
            "zaku:camp_celestial_pilot=10"), () -> "minecraft:zombie=1",
                    o -> o instanceof String s && s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+=[0-9]{1,6}"));
    public static final ModConfigSpec.IntValue KILL_DAILY_CAP = B
            .comment("Most points one student can earn from defeats per day. 0 means no limit")
            .defineInRange("killDailyCap", 200, 0, 1_000_000);

    public static final ModConfigSpec.IntValue DAY_MINUTES = B
            .comment("Real minutes in one full day and night. Minecraft uses 20. 0 leaves the day length alone")
            .defineInRange("dayLengthMinutes", 60, 0, 1440);
    public static final ModConfigSpec.IntValue GYM_PRICE = B
            .comment("Default price of a new training room door: points ...")
            .defineInRange("gymPrice", 1, 1, 1_000_000);
    public static final ModConfigSpec.IntValue GYM_MINUTES = B
            .comment("... for every this many in-game minutes. Only completed blocks are charged")
            .defineInRange("gymMinutes", 10, 1, 1440);

    static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
