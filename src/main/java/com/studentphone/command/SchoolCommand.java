package com.studentphone.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.studentphone.Registration;
import com.studentphone.network.Views;
import com.studentphone.school.Account;
import com.studentphone.school.Duel;
import com.studentphone.school.DuelService;
import com.studentphone.school.Msg;
import com.studentphone.school.PointService;
import com.studentphone.school.Result;
import com.studentphone.school.School;
import com.studentphone.school.StudentService;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** {@code /school}: staff manage profiles and duels, admins also points and teachers, operators also admins. */
public final class SchoolCommand {
    private static final DynamicCommandExceptionType ERROR = new DynamicCommandExceptionType(m -> (Component) m);

    @FunctionalInterface
    private interface PointChange { Result apply(School school, Account account, int amount); }

    @FunctionalInterface
    private interface ProfileChange { Result apply(CommandContext<CommandSourceStack> c, School school, Account a); }

    private SchoolCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("school").requires(School::isStaff)
                .then(literal("student")
                        .then(literal("create").then(player().then(argument("age", IntegerArgumentType.integer())
                                .then(argument("grade", StringArgumentType.string())
                                        .then(argument("name", StringArgumentType.greedyString()).executes(SchoolCommand::create))))))
                        .then(literal("edit").then(player()
                                .then(literal("name").then(argument("value", StringArgumentType.greedyString()).executes(c -> edit(c,
                                        (x, s, a) -> StudentService.edit(s, a, StringArgumentType.getString(x, "value"), a.age(), a.grade())))))
                                .then(literal("age").then(argument("value", IntegerArgumentType.integer()).executes(c -> edit(c,
                                        (x, s, a) -> StudentService.edit(s, a, a.name(), IntegerArgumentType.getInteger(x, "value"), a.grade())))))
                                .then(literal("grade").then(argument("value", StringArgumentType.greedyString()).executes(c -> edit(c,
                                        (x, s, a) -> StudentService.edit(s, a, a.name(), a.age(), StringArgumentType.getString(x, "value"))))))))
                        .then(literal("info").then(player().executes(c -> edit(c, (x, s, a) ->
                                Result.ok("command.info", a.name(), a.code(), a.age(), a.grade(), a.points()))))))
                .then(literal("points").requires(School::isAdmin)
                        .then(points("add", 1, PointService::adminAdd))
                        .then(points("remove", 1, PointService::adminRemove))
                        .then(points("set", 0, PointService::adminSet)))
                .then(literal("teacher").requires(School::isAdmin)
                        .then(literal("add").then(player().executes(c -> teacher(c, true))))
                        .then(literal("remove").then(player().executes(c -> teacher(c, false)))))
                // Appointing admins takes a server operator.
                .then(literal("admin").requires(s -> s.hasPermission(School.ADMIN_LEVEL))
                        .then(literal("add").then(player().executes(c -> admin(c, true))))
                        .then(literal("remove").then(player().executes(c -> admin(c, false)))))
                .then(literal("duel")
                        .then(literal("list").executes(SchoolCommand::listDuels))
                        .then(literal("settle").then(argument("id", IntegerArgumentType.integer(1))
                                .then(literal("a").executes(c -> settle(c, Duel.Status.A_WON)))
                                .then(literal("b").executes(c -> settle(c, Duel.Status.B_WON)))))
                        .then(literal("cancel").then(argument("id", IntegerArgumentType.integer(1))
                                .executes(c -> settle(c, Duel.Status.REFUNDED))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, GameProfileArgument.Result> player() {
        return argument("player", GameProfileArgument.gameProfile());
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> points(String name, int min, PointChange change) {
        return literal(name).then(player().then(argument("amount", IntegerArgumentType.integer(min, 1_000_000_000))
                .executes(c -> edit(c, (x, s, a) -> change.apply(s, a, IntegerArgumentType.getInteger(x, "amount"))))));
    }

    private static School school(CommandContext<CommandSourceStack> c) {
        return School.of(c.getSource().getServer());
    }

    private static GameProfile target(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var profiles = GameProfileArgument.getGameProfiles(c, "player");
        if (profiles.size() != 1) throw ERROR.create(Msg.of("error.one_player").text());
        return profiles.iterator().next();
    }

    private static int reply(CommandContext<CommandSourceStack> c, Result result) throws CommandSyntaxException {
        if (!result.ok()) throw ERROR.create(result.message().text());
        c.getSource().sendSuccess(() -> result.message().text(), true);
        return 1;
    }

    private static int create(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return reply(c, StudentService.create(school(c), target(c).getId(), StringArgumentType.getString(c, "name"),
                IntegerArgumentType.getInteger(c, "age"), StringArgumentType.getString(c, "grade")));
    }

    /** Runs something on the target student's account. */
    private static int edit(CommandContext<CommandSourceStack> c, ProfileChange change) throws CommandSyntaxException {
        GameProfile target = target(c);
        School school = school(c);
        Account account = school.data().account(target.getId())
                .orElseThrow(() -> ERROR.create(Msg.of("error.target_no_profile", target.getName()).text()));
        return reply(c, change.apply(c, school, account));
    }

    private static int teacher(CommandContext<CommandSourceStack> c, boolean add) throws CommandSyntaxException {
        GameProfile target = target(c);
        boolean changed = StudentService.setTeacher(school(c), target.getId(), add);
        // The client only offers commands it was told about.
        ServerPlayer online = c.getSource().getServer().getPlayerList().getPlayer(target.getId());
        if (online != null) c.getSource().getServer().getCommands().sendCommands(online);
        String key = add ? "command.teacher_added" : "command.teacher_removed";
        return reply(c, changed ? Result.ok(key, target.getName()) : Result.fail("error.teacher_unchanged", target.getName()));
    }

    private static int admin(CommandContext<CommandSourceStack> c, boolean add) throws CommandSyntaxException {
        GameProfile target = target(c);
        School school = school(c);
        boolean changed = StudentService.setAdmin(school, target.getId(), add);
        ServerPlayer online = c.getSource().getServer().getPlayerList().getPlayer(target.getId());
        if (online != null) {
            c.getSource().getServer().getCommands().sendCommands(online);
            Views.sendRole(school, online);
            if (changed && add) {
                ItemStack tablet = new ItemStack(Registration.ADMIN_TABLET.get());
                if (!online.getInventory().add(tablet)) online.drop(tablet, false);
            }
        }
        String key = add ? "command.admin_added" : "command.admin_removed";
        return reply(c, changed ? Result.ok(key, target.getName()) : Result.fail("error.admin_unchanged", target.getName()));
    }

    private static int listDuels(CommandContext<CommandSourceStack> c) {
        School school = school(c);
        List<Duel> duels = school.data().activeDuels();
        if (duels.isEmpty()) c.getSource().sendSuccess(() -> Msg.of("command.no_duels").text(), false);
        for (Duel duel : duels) {
            Account a = school.data().account(duel.a()).orElseThrow(), b = school.data().account(duel.b()).orElseThrow();
            c.getSource().sendSuccess(() -> Msg.of("command.duel", duel.id(), a.name(), b.name(), duel.stake()).text(), false);
        }
        return duels.size();
    }

    private static int settle(CommandContext<CommandSourceStack> c, Duel.Status outcome) throws CommandSyntaxException {
        return reply(c, DuelService.settle(school(c), IntegerArgumentType.getInteger(c, "id"), outcome, c.getSource().getPlayer()));
    }
}
