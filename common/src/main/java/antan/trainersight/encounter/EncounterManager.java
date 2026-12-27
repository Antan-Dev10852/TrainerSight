package antan.trainersight.encounter;

import antan.trainersight.battle.TrainerBattleLauncher;
import antan.trainersight.config.TrainerSightConfig;
import antan.trainersight.data.TrainerData;
import antan.trainersight.data.TrainerSetting;
import antan.trainersight.util.Messages;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class EncounterManager {
    private static final class Session {
        private final TrainerData.Encounter key;
        private int alertTicks;
        private int approachTicks;
        private Entity marker;

        private Session(TrainerData.Encounter key, int alertTicks, int approachTicks) {
            this.key = key;
            this.alertTicks = alertTicks;
            this.approachTicks = approachTicks;
        }
    }

    private record Battle(TrainerData.Encounter key, String trainerName) {
    }

    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, Battle> battles = new HashMap<>();
    private final Map<UUID, Long> returning = new HashMap<>();

    public static void subscribe() {
        BattleOutcomes.subscribe();
    }

    public boolean isNpcBusy(UUID npcId) {
        return sessions.containsKey(npcId) || battles.values().stream().anyMatch(battle -> battle.key().npcId().equals(npcId));
    }

    public boolean isPlayerBusy(UUID playerId) {
        return sessions.values().stream().anyMatch(session -> session.key.playerId().equals(playerId));
    }

    public boolean isMarker(Entity entity) {
        return sessions.values().stream().anyMatch(session -> session.marker == entity);
    }

    public void begin(ServerLevel level, NPCEntity npc, ServerPlayer player, TrainerData data, TrainerSightConfig config) {
        Session session = new Session(new TrainerData.Encounter(npc.getUUID(), player.getUUID()),
                config.challengeDelayTicks, config.approachTimeoutTicks);
        sessions.put(npc.getUUID(), session);
        returning.remove(npc.getUUID());
        if (config.approachPlayer && config.returnAfterBattle) {
            data.rememberHome(npc.getUUID(), new TrainerData.Home(level.dimension().location().toString(),
                    npc.getX(), npc.getY(), npc.getZ(), npc.getYRot()));
        }
        if (config.showAlertMarker) {
            session.marker = Effects.spawnMarker(level, npc, config);
        }
        if (config.freezePlayer) {
            Effects.freeze(player);
        }
        TrainerBattleLauncher.notifyChallenge(npc, player,
                data.setting(npc.getUUID(), TrainerSetting.SPOT_MESSAGE, config.challengeMessage), config);
    }

    public void tick(MinecraftServer server, TrainerData data, TrainerSightConfig config) {
        finishBattles(server, data, config);
        for (Session session : List.copyOf(sessions.values())) {
            tickSession(server, session, data, config);
        }
        tickReturns(server, data, config);
    }

    private void tickSession(MinecraftServer server, Session session, TrainerData data, TrainerSightConfig config) {
        ServerPlayer player = server.getPlayerList().getPlayer(session.key.playerId());
        if (player == null || !(player.serverLevel().getEntity(session.key.npcId()) instanceof NPCEntity npc)) {
            cancel(server, session, data, config);
            return;
        }
        double range = data.number(npc.getUUID(), TrainerSetting.RANGE, config.detectionRange) + config.approachStopDistance;
        boolean lost = config.cancelPendingChallengeWhenLost && (npc.distanceToSqr(player) > range * range
                || config.requireLineOfSight && !config.seeThroughTransparentBlocks && !npc.hasLineOfSight(player));
        if (lost || !TrainerBattleLauncher.isTrainerEligible(npc, config) || !TrainerBattleLauncher.isPlayerEligible(player, config)) {
            cancel(server, session, data, config);
            return;
        }
        npc.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
        if (session.marker != null) {
            session.marker.teleportTo(npc.getX(), npc.getY() + npc.getBbHeight() + config.alertMarkerHeight, npc.getZ());
        }
        if (session.alertTicks > 0) {
            session.alertTicks--;
            return;
        }
        discardMarker(session);
        double stop = config.approachStopDistance;
        if (config.approachPlayer && npc.distanceToSqr(player) > stop * stop && session.approachTicks-- > 0) {
            if (session.approachTicks % 5 == 0) {
                npc.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), config.approachSpeed);
            }
            return;
        }
        npc.getNavigation().stop();
        sessions.remove(npc.getUUID());
        Effects.unfreeze(player);
        long now = TrainerData.now(server);
        TrainerBattleLauncher.start(npc, player).ifPresentOrElse(
                battleId -> battles.put(battleId, new Battle(session.key, npc.getName().getString())),
                () -> data.setCooldown(session.key, now + config.failedAttemptCooldownTicks));
    }

    private void finishBattles(MinecraftServer server, TrainerData data, TrainerSightConfig config) {
        Iterator<Map.Entry<UUID, Battle>> iterator = battles.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Battle> entry = iterator.next();
            if (BattleRegistry.INSTANCE.getBattle(entry.getKey()) != null) {
                continue;
            }
            iterator.remove();
            Battle battle = entry.getValue();
            TrainerData.Encounter key = battle.key();
            long now = TrainerData.now(server);
            data.setCooldown(key, now + (long) data.number(key.npcId(), TrainerSetting.COOLDOWN, config.battleCooldownTicks));
            if (config.playerCooldownTicks > 0) {
                data.setPlayerCooldown(key.playerId(), now + config.playerCooldownTicks);
            }
            Set<UUID> winners = BattleOutcomes.take(entry.getKey());
            if (winners != null) {
                applyResult(server, data, config, battle, winners.contains(key.playerId()));
            }
        }
    }

    private void applyResult(MinecraftServer server, TrainerData data, TrainerSightConfig config, Battle battle, boolean playerWon) {
        TrainerData.Encounter key = battle.key();
        if (playerWon) {
            data.recordDefeat(key, TrainerData.day(server));
        }
        ServerPlayer player = server.getPlayerList().getPlayer(key.playerId());
        if (player == null) {
            return;
        }
        String message = playerWon
                ? data.setting(key.npcId(), TrainerSetting.DEFEATED_MESSAGE, config.defeatedMessage)
                : data.setting(key.npcId(), TrainerSetting.VICTORY_MESSAGE, config.victoryMessage);
        if (!message.isEmpty()) {
            player.sendSystemMessage(Messages.component(fill(message, battle, player)));
        }
        List<String> commands = playerWon
                ? data.commands(key.npcId(), TrainerSetting.WIN_COMMANDS, config.winCommands)
                : data.commands(key.npcId(), TrainerSetting.LOSE_COMMANDS, config.loseCommands);
        for (String command : commands) {
            if (!command.isBlank()) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                        fill(command.trim(), battle, player));
            }
        }
    }

    private static String fill(String template, Battle battle, ServerPlayer player) {
        return template.replace("{trainer_uuid}", battle.key().npcId().toString())
                .replace("{trainer}", battle.trainerName())
                .replace("{player}", player.getGameProfile().getName());
    }

    private void tickReturns(MinecraftServer server, TrainerData data, TrainerSightConfig config) {
        long now = TrainerData.now(server);
        data.homes().forEach((npcId, home) -> {
            if (isNpcBusy(npcId)) {
                return;
            }
            for (ServerLevel level : server.getAllLevels()) {
                if (!level.dimension().location().toString().equals(home.dimension())
                        || !(level.getEntity(npcId) instanceof NPCEntity npc) || npc.isInBattle()) {
                    continue;
                }
                long started = returning.computeIfAbsent(npcId, id -> now);
                boolean arrived = npc.distanceToSqr(home.x(), home.y(), home.z()) < 1.0;
                if (arrived || now - started > config.returnTimeoutTicks) {
                    npc.getNavigation().stop();
                    npc.teleportTo(home.x(), home.y(), home.z());
                    npc.setYRot(home.yaw());
                    npc.setYHeadRot(home.yaw());
                    npc.setYBodyRot(home.yaw());
                    returning.remove(npcId);
                    data.forgetHome(npcId);
                } else if ((now - started) % 10 == 0) {
                    npc.getNavigation().moveTo(home.x(), home.y(), home.z(), config.approachSpeed);
                }
            }
        });
    }

    private void cancel(MinecraftServer server, Session session, TrainerData data, TrainerSightConfig config) {
        sessions.remove(session.key.npcId());
        discardMarker(session);
        ServerPlayer player = server.getPlayerList().getPlayer(session.key.playerId());
        if (player != null) {
            Effects.unfreeze(player);
        }
        data.setCooldown(session.key, TrainerData.now(server) + config.failedAttemptCooldownTicks);
    }

    public void cancelAll(MinecraftServer server, TrainerData data, TrainerSightConfig config) {
        for (Session session : List.copyOf(sessions.values())) {
            cancel(server, session, data, config);
        }
    }

    private static void discardMarker(Session session) {
        if (session.marker != null) {
            session.marker.discard();
            session.marker = null;
        }
    }

    public void clear() {
        sessions.clear();
        battles.clear();
        returning.clear();
        BattleOutcomes.clear();
    }
}
