package com.howlingwerewolf.command;

import com.howlingwerewolf.HWServerConfig;
import com.howlingwerewolf.HowlingWerewolf;
import com.howlingwerewolf.WerewolfAbility;
import com.howlingwerewolf.WerewolfTreeSkill;
import com.howlingwerewolf.capability.InstinctState;
import com.howlingwerewolf.capability.InstinctState.Stage;
import com.howlingwerewolf.capability.WerewolfApi;
import com.howlingwerewolf.capability.WerewolfData;
import com.howlingwerewolf.capability.WerewolfPersistence;
import com.howlingwerewolf.form.InstinctService;
import com.howlingwerewolf.form.WerewolfFormService;
import com.howlingwerewolf.network.ModNetwork;
import com.howlingwerewolf.trial.stage.StageTrialType;
import com.howlingwerewolf.hunter.HunterCommands;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.util.Locale;

@EventBusSubscriber(modid = HowlingWerewolf.MOD_ID)
public final class WerewolfCommands {
    public static final String ROOT_COMMAND = "howlingwerewolf";
    public static final String SHORT_ALIAS = "hw";

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    /** Registers the unified /howlingwerewolf and /hw command roots containing werewolf and hunter subtrees. */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        registerRoot(dispatcher, ROOT_COMMAND);
        registerRoot(dispatcher, SHORT_ALIAS);
    }

    private static void registerRoot(CommandDispatcher<CommandSourceStack> dispatcher, String rootLiteral) {
        dispatcher.register(Commands.literal(rootLiteral)
                .then(buildBranch())
                .then(HunterCommands.buildBranch()));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildBranch() {
        return Commands.literal("werewolf")
                .then(admin("infect").then(target(ctx -> infect(ctx, player(ctx)))))
                .then(admin("awaken").then(target(ctx -> awaken(ctx, player(ctx)))))
                .then(admin("cure").then(target(ctx -> cure(ctx, player(ctx)))))
                .then(admin("transform").then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> transform(ctx, player(ctx), null))
                        .then(Commands.argument("state", BoolArgumentType.bool())
                                .executes(ctx -> transform(ctx, player(ctx), BoolArgumentType.getBool(ctx, "state"))))))
                .then(admin("setlevel").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, WerewolfData.MAX_LEVEL_LIMIT))
                                .executes(ctx -> setLevel(ctx, player(ctx), IntegerArgumentType.getInteger(ctx, "level"))))))
                .then(admin("addxp").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
                                .executes(ctx -> addExperience(ctx, player(ctx), IntegerArgumentType.getInteger(ctx, "amount"))))))
                .then(admin("setskillpoints").then(pointsArgument(false)))
                .then(admin("settreepoints").then(pointsArgument(true)))
                .then(admin("settree").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("skill", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(WerewolfTreeSkill.values()).map(WerewolfTreeSkill::id), builder))
                                .then(Commands.argument("rank", IntegerArgumentType.integer(0,
                                                WerewolfTreeSkill.maximumRank()))
                                        .executes(ctx -> setTree(ctx, player(ctx), StringArgumentType.getString(ctx, "skill"),
                                                IntegerArgumentType.getInteger(ctx, "rank")))))))
                .then(admin("setability").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("ability", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(WerewolfAbility.values()).map(WerewolfAbility::id), builder))
                                .then(Commands.argument("unlocked", BoolArgumentType.bool())
                                        .executes(ctx -> setAbility(ctx, player(ctx), StringArgumentType.getString(ctx, "ability"),
                                                BoolArgumentType.getBool(ctx, "unlocked")))))))
                .then(admin("settrial").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("stage", IntegerArgumentType.integer(0, StageTrialType.MAX_STAGE))
                                .executes(ctx -> setTrial(ctx, player(ctx), IntegerArgumentType.getInteger(ctx, "stage"))))))
                .then(admin("unlockalpha").then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> unlockAlpha(ctx, player(ctx), true))
                        .then(Commands.argument("state", BoolArgumentType.bool())
                                .executes(ctx -> unlockAlpha(ctx, player(ctx), BoolArgumentType.getBool(ctx, "state"))))))
                .then(admin("resettree").then(target(ctx ->
                        editProgression(ctx, player(ctx), false, WerewolfData::resetTreeSkills, "tree reset"))))
                .then(admin("resetabilities").then(target(ctx ->
                        editProgression(ctx, player(ctx), false, WerewolfData::resetAbilities, "abilities reset"))))
                .then(admin("reset").then(target(ctx -> reset(ctx, player(ctx)))))
                .then(admin("forcemoon").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("state", BoolArgumentType.bool())
                                .executes(ctx -> forceMoon(ctx, player(ctx), BoolArgumentType.getBool(ctx, "state"))))))
                .then(admin("setinstinct").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0, 100))
                                .executes(ctx -> setInstinct(ctx, player(ctx), DoubleArgumentType.getDouble(ctx, "value"))))))
                .then(admin("nocooldown")
                        .executes(ctx -> setNoCooldown(ctx, ctx.getSource().getPlayerOrException(), null))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> setNoCooldown(ctx, player(ctx), null))
                                .then(Commands.argument("state", BoolArgumentType.bool())
                                        .executes(ctx -> setNoCooldown(ctx, player(ctx), BoolArgumentType.getBool(ctx, "state"))))))
                .then(Commands.literal("status").executes(ctx -> status(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player()).requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                                .executes(ctx -> status(ctx, player(ctx)))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> target(
            com.mojang.brigadier.Command<CommandSourceStack> command) {
        return Commands.argument("target", EntityArgument.player()).executes(command);
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> pointsArgument(boolean tree) {
        return Commands.argument("target", EntityArgument.player())
                .then(Commands.argument("amount", IntegerArgumentType.integer(0, 100))
                        .executes(ctx -> setPoints(ctx, player(ctx), IntegerArgumentType.getInteger(ctx, "amount"), tree)));
    }

    private static ServerPlayer player(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return EntityArgument.getPlayer(ctx, "target");
    }

    private static boolean blocksBloodline(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        if (com.howlingwerewolf.identity.IdentityTransitions.canGainWolfBlood(player)) return false;
        ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.oath_required_potion"));
        return true;
    }

    private static int infect(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        if (blocksBloodline(ctx, player)) return 0;
        return mutate(ctx, player, data -> WerewolfFormService.infect(player, data), "infected");
    }

    private static int awaken(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        if (blocksBloodline(ctx, player)) return 0;
        return mutate(ctx, player, data -> WerewolfFormService.awaken(player, data), "awakened");
    }

    private static int cure(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        return mutate(ctx, player, data -> WerewolfFormService.resetAll(player, data), "cured");
    }

    private static int transform(CommandContext<CommandSourceStack> ctx, ServerPlayer player, Boolean desired) {
        if (!Boolean.FALSE.equals(desired) && blocksBloodline(ctx, player)) return 0;
        return mutate(ctx, player, data -> WerewolfFormService.setTransformed(player, data,
                desired == null ? !data.isTransformed() : desired), "transformation changed");
    }

    private static int setLevel(CommandContext<CommandSourceStack> ctx, ServerPlayer player, int level) {
        if (level > WerewolfData.getMaxLevel()) {
            ctx.getSource().sendFailure(Component.literal("Configured maximum werewolf level is "
                    + WerewolfData.getMaxLevel() + "."));
            return 0;
        }
        return editProgression(ctx, player, true, data -> data.setLevel(level), "level=" + level);
    }

    private static int addExperience(CommandContext<CommandSourceStack> ctx, ServerPlayer player, int amount) {
        return editProgression(ctx, player, true, data -> data.addExperience(amount), "xp+=" + amount);
    }

    private static int setPoints(CommandContext<CommandSourceStack> ctx, ServerPlayer player, int amount, boolean tree) {
        return editProgression(ctx, player, false, data -> { if (tree) data.setAvailableTreePoints(amount); else data.setAvailableSkillPoints(amount); },
                (tree ? "tree points=" : "skill points=") + amount);
    }

    private static int setTree(CommandContext<CommandSourceStack> ctx, ServerPlayer player, String name, int rank) {
        WerewolfTreeSkill skill = WerewolfTreeSkill.byName(name);
        if (skill == null) { ctx.getSource().sendFailure(Component.literal("Unknown tree skill.")); return 0; }
        if (rank > skill.maxRank()) {
            ctx.getSource().sendFailure(Component.literal(skill.id() + " maximum rank is "
                    + skill.maxRank() + "."));
            return 0;
        }
        return editProgression(ctx, player, false, data -> data.setTreeSkillRank(skill, rank), skill.id() + "=" + rank);
    }

    private static int setAbility(CommandContext<CommandSourceStack> ctx, ServerPlayer player, String name, boolean unlocked) {
        WerewolfAbility ability = WerewolfAbility.byName(name);
        if (ability == null) { ctx.getSource().sendFailure(Component.literal("Unknown ability.")); return 0; }
        return editProgression(ctx, player, false, data -> data.setAbility(ability, unlocked), ability.id() + "=" + unlocked);
    }

    private static int setTrial(CommandContext<CommandSourceStack> ctx, ServerPlayer player, int stage) {
        return editProgression(ctx, player, false, data -> data.setTrialStage(stage), "trialStage=" + stage);
    }

    /** Grants the same permanent unlock as a first Alpha victory, without its badge or chat rewards. */
    private static int unlockAlpha(CommandContext<CommandSourceStack> ctx, ServerPlayer player, boolean unlocked) {
        return editProgression(ctx, player, unlocked, data -> data.setAlphaDefeated(unlocked), "alphaDefeated=" + unlocked);
    }

    private static int reset(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        return mutate(ctx, player, data -> WerewolfFormService.resetAll(player, data), "all data reset");
    }

    private static int forceMoon(CommandContext<CommandSourceStack> ctx, ServerPlayer player, boolean state) {
        if (state && blocksBloodline(ctx, player)) return 0;
        return mutate(ctx, player, data -> WerewolfFormService.setMoonForced(player, data, state), "moonForced=" + state);
    }

    private static int setNoCooldown(CommandContext<CommandSourceStack> ctx, ServerPlayer player, Boolean desired) {
        java.util.Optional<WerewolfData> optional = WerewolfApi.get(player);
        if (!optional.isPresent()) {
            ctx.getSource().sendFailure(Component.literal("Werewolf capability is unavailable for "
                    + player.getScoreboardName() + ". Reconnect and check the server log."));
            return 0;
        }
        WerewolfData data = optional.get();
        boolean enabled = desired == null ? !data.isNoCooldown() : desired;
        data.setNoCooldown(enabled);
        if (enabled) data.clearAbilityCooldowns();
        ModNetwork.sync(player, data);
        ctx.getSource().sendSuccess(() -> Component.literal(
                player.getScoreboardName() + ": noCooldown=" + enabled), true);
        return 1;
    }

    private static int setInstinct(CommandContext<CommandSourceStack> ctx, ServerPlayer player, double value) {
        var data = WerewolfApi.get(player).orElse(null);
        if (!HWServerConfig.ENABLE_INSTINCT.get()) {
            ctx.getSource().sendFailure(Component.translatable("command.howlingwerewolf.instinct.disabled"));
            return 0;
        }
        if (data == null || !data.isWerewolf() || !player.isAlive() || player.isSpectator()
                || (value == 100 && !data.isTransformed())) {
            ctx.getSource().sendFailure(Component.translatable("command.howlingwerewolf.instinct.requires_wolf"));
            return 0;
        }
        InstinctService.setForTesting(player, data, value);
        ctx.getSource().sendSuccess(() -> Component.literal(player.getGameProfile().name() + ": ")
                .append(instinctStatus(player, data)), true);
        return 1;
    }

    private static Component instinctStatus(ServerPlayer player, WerewolfData data) {
        // Keep diagnostic output in English regardless of the command sender's language.
        if (!HWServerConfig.ENABLE_INSTINCT.get()) return Component.literal("Instinct is disabled on this server.");
        var state = data.instinct();
        long now = player.level().getGameTime();
        String timer = "";
        Stage stage = state.stageAt(now);
        if (stage.timed()) {
            timer = ", remaining=" + Math.max(0, state.end() - now) / 20.0 + "s";
        } else if (state.protectionEndAt(now) > now) {
            timer = ", protected=" + (state.protectionEndAt(now) - now) / 20.0 + "s";
        }
        boolean beast = stage.timed() ? stage == Stage.PRIMAL_FURY : data.isBeastMode();
        return Component.literal(String.format(Locale.ROOT,
                "Instinct=%.2f/100, stage=%s%s\ngain=%.0f%%, %s=%ds", state.valueAt(now), stage, timer,
                InstinctService.gainMultiplier(player, data) * 100,
                beast ? "primalFuryDuration" : "feralDuration", InstinctState.DURATION_TICKS / 20));
    }

    private static int status(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        java.util.Optional<WerewolfData> optional = WerewolfApi.get(player);
        if (!optional.isPresent()) {
            ctx.getSource().sendFailure(Component.literal("Werewolf capability is unavailable for "
                    + player.getScoreboardName() + ". Reconnect and check the server log."));
            return 0;
        }
        optional.ifPresent(data -> {
            net.minecraft.nbt.CompoundTag mirror = WerewolfPersistence.readSnapshot(player);
            net.minecraft.nbt.CompoundTag liveForCompare = data.serializeNBT();
            // Both fields advance between persistence checkpoints.
            for (String key : new String[]{"TotemExperienceTicks", "Instinct"}) {
                if (mirror != null) mirror.remove(key);
                liveForCompare.remove(key);
            }
            boolean mirrorMatches = mirror != null && mirror.equals(liveForCompare);
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "Werewolf " + player.getScoreboardName() + ": werewolf=" + data.isWerewolf()
                            + ", infected=" + data.isInfected() + ", form=" + data.getForm().id()
                            + ", alphaDefeated=" + data.hasDefeatedAlpha() + ", level=" + data.getLevel()
                            + ", storedLevel=" + data.getRawLevel() + ", suspended=" + data.isSuspended()
                            + ", trialStage=" + data.getTrialStage() + ", title=" + data.getTitle()
                            + ", xp=" + data.getExperience() + "/" + WerewolfData.experienceForNextLevel(data.getLevel())
                            + ", skillPoints=" + data.getAvailableSkillPoints() + ", treePoints=" + data.getAvailableTreePoints()
                            + ", noCooldown=" + data.isNoCooldown()
                            + ", dimension=" + player.level().dimension().identifier()
                            + ", persistedMirror=" + (mirror == null ? "missing" : mirrorMatches ? "match" : "DIFF")), false);
            if (data.isWerewolf()) ctx.getSource().sendSuccess(() -> instinctStatus(player, data), false);
        });
        return 1;
    }

    private static int editProgression(CommandContext<CommandSourceStack> ctx, ServerPlayer player, boolean grantBloodline,
                                       java.util.function.Consumer<WerewolfData> edit, String result) {
        if (blocksBloodline(ctx, player)) return 0;
        return mutate(ctx, player, data -> {
            WerewolfFormService.editProgression(player, data, grantBloodline, edit);
            com.howlingwerewolf.event.WerewolfGuide.checkLastAlpha(player, data);
        }, result);
    }

    private static int mutate(CommandContext<CommandSourceStack> ctx, ServerPlayer player,
                              java.util.function.Consumer<WerewolfData> action, String result) {
        java.util.Optional<WerewolfData> optional = WerewolfApi.get(player);
        if (!optional.isPresent()) {
            ctx.getSource().sendFailure(Component.literal("Werewolf capability is unavailable for "
                    + player.getScoreboardName() + ". Reconnect and check the server log."));
            return 0;
        }
        action.accept(optional.get());
        ctx.getSource().sendSuccess(() -> Component.literal(player.getScoreboardName() + ": " + result), true);
        return 1;
    }

    private WerewolfCommands() {}
}
