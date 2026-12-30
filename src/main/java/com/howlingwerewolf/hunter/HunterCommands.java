/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.hunter;

import com.howlingwerewolf.HWConfig;
import com.howlingwerewolf.content.ModBlocks;
import com.howlingwerewolf.content.ModItems;
import com.howlingwerewolf.hunter.ability.HunterSkillRules;
import com.howlingwerewolf.hunter.content.HunterBlocks;
import com.howlingwerewolf.hunter.content.HunterItems;
import com.howlingwerewolf.hunter.forge.SilverForgeBlockEntity;
import com.howlingwerewolf.hunter.network.HunterNetwork;
import com.howlingwerewolf.hunter.siege.VillageSiegeManager;
import com.howlingwerewolf.hunter.trial.HunterAlphaTrialManager;
import com.howlingwerewolf.hunter.trial.HunterTrialManager;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Dedicated hunter admin and debugging sub-branch mounted under /howlingwerewolf hunter and /hw hunter. */
public final class HunterCommands {
    public static LiteralArgumentBuilder<CommandSourceStack> buildBranch() {
        return Commands.literal("hunter")
                .then(admin("join")
                        .executes(ctx -> join(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> join(ctx, EntityArgument.getPlayer(ctx, "target")))))
                .then(admin("leave")
                        .executes(ctx -> leave(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> leave(ctx, EntityArgument.getPlayer(ctx, "target")))))
                .then(admin("settier")
                        .then(Commands.argument("tier", IntegerArgumentType.integer(0, HunterTier.MAX_TIER))
                                .executes(ctx -> setTier(ctx, ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, "tier"))))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("tier", IntegerArgumentType.integer(0, HunterTier.MAX_TIER))
                                        .executes(ctx -> setTier(ctx, EntityArgument.getPlayer(ctx, "target"),
                                                IntegerArgumentType.getInteger(ctx, "tier"))))))
                .then(admin("setskill")
                        .then(skillLiteral("hawkeye", HunterSkill.HAWKEYE))
                        .then(skillLiteral("silver_snare", HunterSkill.SILVER_SNARE))
                        .then(skillLiteral("moon_judgment", HunterSkill.MOON_JUDGMENT))
                        .then(skillLiteral("all", null))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(skillTargetLiteral("hawkeye", HunterSkill.HAWKEYE))
                                .then(skillTargetLiteral("silver_snare", HunterSkill.SILVER_SNARE))
                                .then(skillTargetLiteral("moon_judgment", HunterSkill.MOON_JUDGMENT))
                                .then(skillTargetLiteral("all", null))))
                .then(admin("setreputation")
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, HunterData.MAX_REPUTATION))
                                .executes(ctx -> setReputation(ctx, ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, "level"))))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("level", IntegerArgumentType.integer(0, HunterData.MAX_REPUTATION))
                                        .executes(ctx -> setReputation(ctx, EntityArgument.getPlayer(ctx, "target"),
                                                IntegerArgumentType.getInteger(ctx, "level"))))))
                .then(admin("setwins")
                        .then(Commands.argument("wins", IntegerArgumentType.integer(0, 999))
                                .executes(ctx -> setWins(ctx, ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, "wins"))))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("wins", IntegerArgumentType.integer(0, 999))
                                        .executes(ctx -> setWins(ctx, EntityArgument.getPlayer(ctx, "target"),
                                                IntegerArgumentType.getInteger(ctx, "wins"))))))
                .then(admin("resetcd")
                        .executes(ctx -> resetCooldown(ctx, ctx.getSource().getPlayerOrException(), "all"))
                        .then(Commands.literal("all")
                                .executes(ctx -> resetCooldown(ctx, ctx.getSource().getPlayerOrException(), "all"))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> resetCooldown(ctx, EntityArgument.getPlayer(ctx, "target"), "all"))))
                        .then(Commands.literal("siege")
                                .executes(ctx -> resetCooldown(ctx, ctx.getSource().getPlayerOrException(), "siege"))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> resetCooldown(ctx, EntityArgument.getPlayer(ctx, "target"), "siege"))))
                        .then(Commands.literal("trial")
                                .executes(ctx -> resetCooldown(ctx, ctx.getSource().getPlayerOrException(), "trial"))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> resetCooldown(ctx, EntityArgument.getPlayer(ctx, "target"), "trial"))))
                        .then(Commands.literal("skills")
                                .executes(ctx -> resetCooldown(ctx, ctx.getSource().getPlayerOrException(), "skills"))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> resetCooldown(ctx, EntityArgument.getPlayer(ctx, "target"), "skills"))))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> resetCooldown(ctx, EntityArgument.getPlayer(ctx, "target"), "all"))))
                .then(admin("nocooldown")
                        .executes(ctx -> setNoCooldown(ctx, ctx.getSource().getPlayerOrException(), null))
                        .then(Commands.argument("state", BoolArgumentType.bool())
                                .executes(ctx -> setNoCooldown(ctx, ctx.getSource().getPlayerOrException(),
                                        BoolArgumentType.getBool(ctx, "state"))))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> setNoCooldown(ctx, EntityArgument.getPlayer(ctx, "target"), null))
                                .then(Commands.argument("state", BoolArgumentType.bool())
                                        .executes(ctx -> setNoCooldown(ctx, EntityArgument.getPlayer(ctx, "target"),
                                                BoolArgumentType.getBool(ctx, "state"))))))
                .then(admin("startsiege")
                        .executes(ctx -> startSiege(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> startSiege(ctx, EntityArgument.getPlayer(ctx, "target")))))
                .then(admin("setalpha")
                        .then(Commands.argument("defeated", BoolArgumentType.bool())
                                .executes(ctx -> setAlpha(ctx, ctx.getSource().getPlayerOrException(),
                                        BoolArgumentType.getBool(ctx, "defeated"))))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("defeated", BoolArgumentType.bool())
                                        .executes(ctx -> setAlpha(ctx, EntityArgument.getPlayer(ctx, "target"),
                                                BoolArgumentType.getBool(ctx, "defeated"))))))
                .then(admin("startalpha")
                        .executes(ctx -> startAlpha(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> startAlpha(ctx, EntityArgument.getPlayer(ctx, "target")))))
                .then(admin("starttrial")
                        .then(trialLiteral("forest_purge", HunterTrialType.FOREST_PURGE))
                        .then(trialLiteral("tribe_crackdown", HunterTrialType.TRIBE_CRACKDOWN))
                        .then(trialLiteral("moon_reckoning", HunterTrialType.MOON_RECKONING)))
                .then(admin("givegear")
                        .then(Commands.argument("tier", IntegerArgumentType.integer(0, HunterTier.MAX_WEAPON_TIER))
                                .then(Commands.argument("level", IntegerArgumentType.integer(0, HunterTier.MAX_ENHANCE_PER_TIER))
                                        .executes(ctx -> giveGear(ctx, ctx.getSource().getPlayerOrException(),
                                                IntegerArgumentType.getInteger(ctx, "tier"),
                                                IntegerArgumentType.getInteger(ctx, "level")))))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("tier", IntegerArgumentType.integer(0, HunterTier.MAX_WEAPON_TIER))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(0, HunterTier.MAX_ENHANCE_PER_TIER))
                                                .executes(ctx -> giveGear(ctx, EntityArgument.getPlayer(ctx, "target"),
                                                        IntegerArgumentType.getInteger(ctx, "tier"),
                                                        IntegerArgumentType.getInteger(ctx, "level")))))))
                .then(admin("givemats")
                        .executes(ctx -> giveMats(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> giveMats(ctx, EntityArgument.getPlayer(ctx, "target")))))
                .then(Commands.literal("status")
                        .executes(ctx -> status(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                                .executes(ctx -> status(ctx, EntityArgument.getPlayer(ctx, "target")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> trialLiteral(String name, HunterTrialType type) {
        return Commands.literal(name)
                .executes(ctx -> startTrial(ctx, ctx.getSource().getPlayerOrException(), type))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> startTrial(ctx, EntityArgument.getPlayer(ctx, "target"), type)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> skillLiteral(String name, HunterSkill skill) {
        return Commands.literal(name)
                .then(Commands.argument("level", IntegerArgumentType.integer(HunterSkillRules.MIN_LEVEL, HunterSkillRules.MAX_LEVEL))
                        .executes(ctx -> setSkill(ctx, ctx.getSource().getPlayerOrException(), skill,
                                IntegerArgumentType.getInteger(ctx, "level"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> skillTargetLiteral(String name, HunterSkill skill) {
        return Commands.literal(name)
                .then(Commands.argument("level", IntegerArgumentType.integer(HunterSkillRules.MIN_LEVEL, HunterSkillRules.MAX_LEVEL))
                        .executes(ctx -> setSkill(ctx, EntityArgument.getPlayer(ctx, "target"), skill,
                                IntegerArgumentType.getInteger(ctx, "level"))));
    }

    private static boolean requirePathEnabled(CommandContext<CommandSourceStack> ctx) {
        if (HWConfig.isHunterPathEnabled()) return true;
        ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.path_disabled"));
        return false;
    }

    private static boolean compatibleTarget(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (com.howlingwerewolf.identity.IdentityTransitions.canJoinHunters(target)) return true;
        ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.command.wolf_target"));
        return false;
    }

    private static int join(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (!requirePathEnabled(ctx)) return 0;
        HunterService.joinDirect(target);
        ctx.getSource().sendSuccess(() -> Component.literal("Hunter joined for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        boolean cleared = HunterService.breakOathFromAdmin(target);
        ctx.getSource().sendSuccess(() -> Component.literal((cleared ? "Hunter cleared for " : "Not a Hunter: ")
                + target.getGameProfile().name()), true);
        return cleared ? 1 : 0;
    }

    private static int rejectDemotion(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.no_demotion"));
        return 0;
    }

    private static int setTier(CommandContext<CommandSourceStack> ctx, ServerPlayer target, int tier) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        int maxTier = HWConfig.maxHunterTier();
        if (tier > maxTier) {
            ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.trial.tier_capped", maxTier));
            return 0;
        }
        HunterData data = HunterService.ensureHunter(target);
        if (tier < data.getRawTierLevel()) return rejectDemotion(ctx);
        data.setTier(tier);
        HunterNetwork.sync(target, data);
        ctx.getSource().sendSuccess(() -> Component.literal("Hunter tier set to " + tier + " for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int setSkill(CommandContext<CommandSourceStack> ctx, ServerPlayer target, HunterSkill skill, int level) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        if (!HWConfig.isHunterSkillsEnabled()) {
            ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.skills_disabled"));
            return 0;
        }
        int neededTier = skill == null ? HunterTier.MAX_TIER : skill.requiredTier();
        int maxTier = HWConfig.maxHunterTier();
        if (neededTier > maxTier) {
            ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.trial.tier_capped", maxTier));
            return 0;
        }
        HunterData data = HunterService.ensureHunter(target);
        for (HunterSkill entry : HunterSkill.values()) {
            if ((skill == null || skill == entry) && level < data.getRawSkillLevel(entry)) return rejectDemotion(ctx);
        }
        if (skill == null) {
            if (data.getRawTierLevel() < HunterTier.MAX_TIER) data.setTier(HunterTier.MAX_TIER);
            for (HunterSkill s : HunterSkill.values()) data.setSkillLevel(s, level);
        } else {
            if (data.getRawTierLevel() < skill.requiredTier()) data.setTier(skill.requiredTier());
            data.setSkillLevel(skill, level);
        }
        HunterNetwork.sync(target, data);
        String label = skill == null ? "all" : skill.id();
        ctx.getSource().sendSuccess(() -> Component.literal("Hunter skill [" + label + "] set to Lv." + level
                + " for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int setReputation(CommandContext<CommandSourceStack> ctx, ServerPlayer target, int level) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        HunterData data = HunterService.ensureHunter(target);
        if (level < data.getReputationLevel()) return rejectDemotion(ctx);
        data.setReputationLevel(level);
        HunterNetwork.sync(target, data);
        ctx.getSource().sendSuccess(() -> Component.literal("Hunter reputation set to " + level + " for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int setWins(CommandContext<CommandSourceStack> ctx, ServerPlayer target, int wins) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        HunterData data = HunterService.ensureHunter(target);
        if (wins < data.getVillageSiegeWins()) return rejectDemotion(ctx);
        data.setVillageSiegeWins(wins);
        HunterNetwork.sync(target, data);
        ctx.getSource().sendSuccess(() -> Component.literal("Hunter siege wins set to " + wins + " for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int resetCooldown(CommandContext<CommandSourceStack> ctx, ServerPlayer target, String scope) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        HunterData data = target.getAttachedOrCreate(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        switch (scope) {
            case "siege" -> VillageSiegeManager.clearSiegeCooldowns(target);
            case "trial" -> {
                data.resetContractCooldown();
                HunterNetwork.sync(target, data);
            }
            case "skills" -> {
                data.clearSkillCooldowns();
                HunterNetwork.sync(target, data);
            }
            default -> {
                data.clearCooldowns();
                VillageSiegeManager.clearSiegeCooldowns(target);
                HunterNetwork.sync(target, data);
            }
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Reset Hunter cooldown [" + scope + "] for "
                + target.getGameProfile().name()), true);
        return 1;
    }

    private static int setNoCooldown(CommandContext<CommandSourceStack> ctx, ServerPlayer target, Boolean desired) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        HunterData data = target.getAttachedOrCreate(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        boolean next = desired == null ? !data.isNoCooldown() : desired;
        data.setNoCooldown(next);
        if (next) VillageSiegeManager.clearSiegeCooldowns(target);
        HunterNetwork.sync(target, data);
        ctx.getSource().sendSuccess(() -> Component.literal("Hunter nocooldown=" + next + " for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int startSiege(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        boolean started = VillageSiegeManager.tryStart(target, target.blockPosition(), VillageSiegeManager.TriggerSource.ADMIN);
        if (!started) {
            ctx.getSource().sendFailure(Component.literal("Could not start village siege for " + target.getGameProfile().name()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Started Village Wolf Siege at " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int startTrial(CommandContext<CommandSourceStack> ctx, ServerPlayer target, HunterTrialType trial) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        if (!HunterTrialManager.canStartHere(target, trial, true)) return 0;
        BlockPos found = findNearbyAnvil(target);
        BlockPos anvilPos = found != null ? found : target.blockPosition().relative(target.getDirection(), 2);
        if (found == null) {
            var level = target.level();
            if (!level.isInWorldBounds(anvilPos) || !level.getWorldBorder().isWithinBounds(anvilPos)
                    || !level.isEmptyBlock(anvilPos)
                    || !level.setBlockAndUpdate(anvilPos, HunterBlocks.SILVER_FORGE_ANVIL.get().defaultBlockState())) {
                ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.command.anvil_blocked"));
                return 0;
            }
        }
        if (!(target.level().getBlockEntity(anvilPos) instanceof SilverForgeBlockEntity anvil)) {
            ctx.getSource().sendFailure(Component.literal("No Silver-Oath Tempering Anvil block entity found."));
            return 0;
        }
        boolean started = HunterTrialManager.tryStart(target, anvil, trial, true);
        if (!started) {
            ctx.getSource().sendFailure(Component.literal("Could not start trial " + trial.id() + " for " + target.getGameProfile().name()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Started trial " + trial.id() + " at "
                + anvilPos.toShortString() + " for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int setAlpha(CommandContext<CommandSourceStack> ctx, ServerPlayer target, boolean defeated) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        if (!defeated) return rejectDemotion(ctx);
        if (!HWConfig.isTier4WeaponsEnabled() || HWConfig.maxHunterTier() < HunterTier.MAX_TIER) {
            ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.alpha_trial.disabled"));
            return 0;
        }
        HunterData data = HunterService.ensureHunter(target);
        if (data.getRawTierLevel() < HunterTier.MAX_TIER) {
            data.setTier(HunterTier.MAX_TIER);
        }
        data.setHunterAlphaDefeated(defeated);
        HunterAdvancements.alphaDefeated(target);
        HunterNetwork.sync(target, data);
        ctx.getSource().sendSuccess(() -> Component.literal("Hunter alphaDefeated=" + defeated
                + " for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int startAlpha(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        if (!HunterAlphaTrialManager.canStartHere(target)) return 0;
        BlockPos found = findNearbyAnvil(target);
        BlockPos anvilPos = found != null ? found : target.blockPosition().relative(target.getDirection(), 2);
        if (found == null) {
            var level = target.level();
            if (!level.isInWorldBounds(anvilPos) || !level.getWorldBorder().isWithinBounds(anvilPos)
                    || !level.isEmptyBlock(anvilPos)
                    || !level.setBlockAndUpdate(anvilPos, HunterBlocks.SILVER_FORGE_ANVIL.get().defaultBlockState())) {
                ctx.getSource().sendFailure(Component.translatable("message.howlingwerewolf.hunter.command.anvil_blocked"));
                return 0;
            }
        }
        if (!(target.level().getBlockEntity(anvilPos) instanceof SilverForgeBlockEntity anvil)) {
            ctx.getSource().sendFailure(Component.literal("No Silver-Oath Tempering Anvil block entity found."));
            return 0;
        }
        boolean started = HunterAlphaTrialManager.tryStart(target, anvil, true);
        if (!started) {
            ctx.getSource().sendFailure(Component.literal("Could not start Hunter Alpha Trial for "
                    + target.getGameProfile().name()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Started Hunter Alpha Trial at "
                + anvilPos.toShortString() + " for " + target.getGameProfile().name()), true);
        return 1;
    }

    private static BlockPos findNearbyAnvil(ServerPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, -3, -8), origin.offset(8, 3, 8))) {
            if (player.level().getBlockEntity(pos) instanceof SilverForgeBlockEntity candidate
                    && !candidate.isTrialActive()) {
                double d = pos.distSqr(origin);
                if (d <= 64.0D && d < bestDist) {
                    bestDist = d;
                    best = pos.immutable();
                }
            }
        }
        return best;
    }

    private static int giveGear(CommandContext<CommandSourceStack> ctx, ServerPlayer target, int tier, int level) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        var items = java.util.List.of(
                ModItems.SILVER_SWORD.get(),
                ModItems.HUNTER_CROSSBOW.get(),
                ModItems.SILVERHIDE_HELMET.get(),
                ModItems.SILVERHIDE_CHESTPLATE.get(),
                ModItems.SILVERHIDE_LEGGINGS.get(),
                ModItems.SILVERHIDE_BOOTS.get());
        for (var item : items) {
            ItemStack stack = new ItemStack(item);
            var kind = com.howlingwerewolf.hunter.gear.HunterGearKind.of(stack);
            int itemTier = Math.min(tier, kind.maxTier());
            int itemLevel = Math.min(level, HunterTier.maxEnhanceForTier(itemTier));
            var pool = com.howlingwerewolf.hunter.gear.HunterAffix.poolFor(kind);
            var map = new java.util.EnumMap<com.howlingwerewolf.hunter.gear.HunterAffix, Integer>(com.howlingwerewolf.hunter.gear.HunterAffix.class);
            int totalRolls = HunterTier.cumulativeEnhanceBefore(itemTier) + itemLevel;
            for (int r = 0; r < totalRolls && !pool.isEmpty(); r++) {
                var affix = pool.get(r % pool.size());
                map.put(affix, Math.min(affix.maxRanks(), map.getOrDefault(affix, 0) + 1));
            }
            var data = new com.howlingwerewolf.hunter.gear.HunterGearData(itemTier, itemLevel, map, java.util.List.of());
            stack.set(com.howlingwerewolf.hunter.gear.HunterDataComponents.HUNTER_GEAR.get(), data);
            com.howlingwerewolf.hunter.gear.HunterForgeRules.syncDurabilityForTier(stack, itemTier, true);
            com.howlingwerewolf.hunter.gear.HunterForgeRules.ensurePendingChoices(stack, target.getRandom());
            if (!target.getInventory().add(stack)) target.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Gave Tier " + tier + " +" + level
                + " Hunter gear set (armor capped at T3) to " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int giveMats(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (!requirePathEnabled(ctx) || !compatibleTarget(ctx, target)) return 0;
        ItemStack[] bundle = {
                new ItemStack(ModItems.SILVER_INGOT.get(), 32),
                new ItemStack(ModItems.WEREWOLF_PELT.get(), 16),
                new ItemStack(ModBlocks.WOLFSBANE.get(), 16),
                new ItemStack(HunterItems.WOLF_FANG.get(), 16),
                new ItemStack(HunterItems.ECLIPSE_SILVER_CORE.get(), 12),
                new ItemStack(HunterItems.LUNAR_QUENCH_DUST.get(), 16),
                new ItemStack(HunterItems.SILVER_REPAIR_KIT.get(), 8),
                new ItemStack(ModItems.MOONBANE_PEARL.get(), 8),
                new ItemStack(ModItems.ALPHA_WEREWOLF_BADGE.get(), 1),
                new ItemStack(Items.NETHER_STAR, 4),
                new ItemStack(Items.DIAMOND, 16),
                new ItemStack(Items.AMETHYST_SHARD, 16),
                new ItemStack(Items.GLOWSTONE_DUST, 16),
                new ItemStack(Items.IRON_CHAIN, 16),
                new ItemStack(Items.GLISTERING_MELON_SLICE, 16),
                new ItemStack(Items.SPYGLASS, 1)
        };
        for (ItemStack s : bundle) {
            if (!target.getInventory().add(s)) target.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Gave Hunter debug materials to " + target.getGameProfile().name()), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        HunterData data = target.getAttachedOrCreate(com.howlingwerewolf.capability.ModAttachments.HUNTER);
        long day = target.level().getOverworldClockTime() / 24000L;
        int siegeCdCfg = HWConfig.SPEC.isLoaded() ? HWConfig.VILLAGE_SIEGE_MANUAL_COOLDOWN_DAYS.get() : 1;
        int trialCdCfg = HWConfig.SPEC.isLoaded() ? HWConfig.HUNTER_TRIAL_COOLDOWN_DAYS.get() : 1;
        long siegeRem = data.remainingManualSiegeCooldownDays(day, siegeCdCfg);
        long trialRem = data.remainingContractCooldownDays(day, trialCdCfg);
        ctx.getSource().sendSuccess(() -> Component.literal(target.getGameProfile().name()
                + ": pathEnabled=" + data.hunterPathEnabled()
                + ", hunter=" + data.hasHunterOath() + "(active=" + data.isHunter() + ", suspended=" + data.isSuspended() + ")"
                + ", tier=" + data.getTierLevel() + "/" + data.maxHunterTier()
                + (data.getRawTierLevel() != data.getTierLevel() ? "(saved=" + data.getRawTierLevel() + ")" : "")
                + ", alphaDefeated=" + data.hasDefeatedHunterAlpha()
                + ", skillsEnabled=" + data.skillsEnabled()
                + ", skills=H" + data.getSkillLevel(HunterSkill.HAWKEYE)
                + "/S" + data.getSkillLevel(HunterSkill.SILVER_SNARE)
                + "/J" + data.getSkillLevel(HunterSkill.MOON_JUDGMENT)
                + ", trialsMask=" + data.getClearedTrialsMask()
                + ", siegeWins=" + data.getVillageSiegeWins()
                + ", reputation=" + data.getReputationLevel()
                + ", villagerDiscount=" + Math.round(data.villagerDiscountRate() * 100) + "%"
                + ", wardenDiscount=" + Math.round(data.wardenDiscountRate() * 100) + "%"
                + ", siegeCD=" + siegeRem + "d"
                + ", trialCD=" + trialRem + "d"
                + ", noCooldown=" + data.isNoCooldown()), false);
        return 1;
    }

    private HunterCommands() {}
}
