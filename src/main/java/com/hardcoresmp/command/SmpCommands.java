package com.hardcoresmp.command;

import com.hardcoresmp.event.WitherGauntletManager;
import com.hardcoresmp.event.WorldEventTicker;
import com.hardcoresmp.life.LifeManager;
import com.hardcoresmp.mob.BastionBruteManager;
import com.hardcoresmp.mob.GolemAndWolfManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public class SmpCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("smpteam")
                .then(Commands.literal("create")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    Scoreboard sb = ctx.getSource().getServer().getScoreboard();
                                    if (sb.getPlayerTeam(name) != null) {
                                        player.sendSystemMessage(Component.literal("§cTeam already exists!"));
                                        return 0;
                                    }
                                    PlayerTeam team = sb.addPlayerTeam(name);
                                    sb.addPlayerToTeam(player.getName().getString(), team);
                                    player.sendSystemMessage(Component.literal("§aCreated and joined team §e" + name + "§a!"));
                                    return 1;
                                })))
                .then(Commands.literal("join")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    Scoreboard sb = ctx.getSource().getServer().getScoreboard();
                                    PlayerTeam team = sb.getPlayerTeam(name);
                                    if (team == null) {
                                        player.sendSystemMessage(Component.literal("§cTeam not found!"));
                                        return 0;
                                    }
                                    if (team.getPlayers().size() >= 5) {
                                        player.sendSystemMessage(Component.literal("§cTeam is full (max 5 players)!"));
                                        return 0;
                                    }
                                    sb.addPlayerToTeam(player.getName().getString(), team);
                                    player.sendSystemMessage(Component.literal("§aJoined team §e" + name + "§a!"));
                                    return 1;
                                })))
                .then(Commands.literal("info")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            int personal = LifeManager.getLives(player.getUUID());
                            PlayerTeam team = player.getTeam();
                            if (team == null) {
                                player.sendSystemMessage(Component.literal("§ePersonal Lives: §a" + personal + " §7(Not in a team — use /smpteam create <name>)"));
                            } else {
                                int combined = LifeManager.getTeamCombinedLives(ctx.getSource().getServer(), team);
                                player.sendSystemMessage(Component.literal("§ePersonal Lives: §a" + personal + " §8| §eTeam (" + team.getName() + ") Combined Lives: §6" + combined));
                            }
                            return 1;
                        }))
        );
        dispatcher.register(Commands.literal("smpadmin")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_MODERATOR)))
                .then(Commands.literal("spawnboss")
                        .then(Commands.argument("type", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    ServerLevel level = (ServerLevel) player.level();
                                    BlockPos pos = player.blockPosition();
                                    String type = StringArgumentType.getString(ctx, "type").toLowerCase();

                                    switch (type) {
                                        case "brute" -> BastionBruteManager.spawnBastionBrute(level, pos);
                                        case "ravager" -> spawnById(level, pos, "ravager");
                                        case "warden" -> spawnById(level, pos, "warden");
                                        case "boss_golem" -> {
                                            Entity e = spawnById(level, pos, "iron_golem");
                                            if (e instanceof IronGolem g) GolemAndWolfManager.promoteToBossGolem(g);
                                        }
                                        case "miniboss_golem" -> {
                                            Entity e = spawnById(level, pos, "iron_golem");
                                            if (e instanceof IronGolem g) GolemAndWolfManager.promoteToMinibossGolem(g);
                                        }
                                        default -> {
                                            player.sendSystemMessage(Component.literal("§cTypes: brute, ravager, warden, boss_golem, miniboss_golem"));
                                            return 0;
                                        }
                                    }
                                    player.sendSystemMessage(Component.literal("§aSpawned custom boss: §e" + type));
                                    return 1;
                                })))
                .then(Commands.literal("event")
                        .then(Commands.literal("siege")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    WorldEventTicker.startZombieSiege((ServerLevel) player.level(), player.blockPosition());
                                    return 1;
                                }))
                        .then(Commands.literal("wardenwave")
                                .then(Commands.argument("team", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String name = StringArgumentType.getString(ctx, "team");
                                            PlayerTeam team = ctx.getSource().getServer().getScoreboard().getPlayerTeam(name);
                                            if (team == null) return 0;
                                            WorldEventTicker.triggerWardenWave(ctx.getSource().getServer(), team, LifeManager.getOnlineTeamMembers(ctx.getSource().getServer(), team));
                                            return 1;
                                        })))
                        .then(Commands.literal("withergauntlet")
                                .then(Commands.argument("team", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String name = StringArgumentType.getString(ctx, "team");
                                            PlayerTeam team = ctx.getSource().getServer().getScoreboard().getPlayerTeam(name);
                                            if (team == null) return 0;
                                            WitherGauntletManager.startGauntlet(ctx.getSource().getServer(), team, LifeManager.getOnlineTeamMembers(ctx.getSource().getServer(), team));
                                            return 1;
                                        }))))
                .then(Commands.literal("lives")
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(-5))
                                                .executes(ctx -> {
                                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                                    int amt = IntegerArgumentType.getInteger(ctx, "amount");
                                                    LifeManager.setLives(target, amt);
                                                    ctx.getSource().sendSuccess(() -> Component.literal("§aSet " + target.getName().getString() + "'s lives to " + amt), true);
                                                    return 1;
                                                })))))
                .then(Commands.literal("givelife")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 64))
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                            int amt = IntegerArgumentType.getInteger(ctx, "amount");
                                            target.getInventory().add(LifeManager.createLifeItem(amt));
                                            return 1;
                                        }))))
        );
    }

    private static Entity spawnById(ServerLevel level, BlockPos pos, String id) {
        var entityType = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(id));
        Entity entity = entityType.create(level, EntitySpawnReason.COMMAND);
        if (entity != null) {
            entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            level.addFreshEntity(entity);
        }
        return entity;
    }
}
