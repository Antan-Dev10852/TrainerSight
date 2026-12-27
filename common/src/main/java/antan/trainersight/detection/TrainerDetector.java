package antan.trainersight.detection;

import antan.trainersight.TrainerSight;
import antan.trainersight.battle.TrainerBattleLauncher;
import antan.trainersight.config.RechallengeMode;
import antan.trainersight.config.TrainerSightConfig;
import antan.trainersight.data.TrainerData;
import antan.trainersight.data.TrainerSetting;
import antan.trainersight.encounter.Effects;
import antan.trainersight.encounter.EncounterManager;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TrainerDetector {
    private TrainerDetector() {
    }

    public static void scan(MinecraftServer server, TrainerData data, EncounterManager encounters, TrainerSightConfig config) {
        data.purgeExpired(TrainerData.now(server));
        int remaining = config.maxChallengesPerScan == 0 ? Integer.MAX_VALUE : config.maxChallengesPerScan;
        for (ServerLevel level : server.getAllLevels()) {
            removeStaleMarkers(level, encounters);
            if (remaining > 0 && isDimensionAllowed(level, config)) {
                remaining -= scanLevel(level, data, encounters, config, remaining);
            }
        }
    }

    private static void removeStaleMarkers(ServerLevel level, EncounterManager encounters) {
        for (ServerPlayer player : level.players()) {
            level.getEntitiesOfClass(Display.TextDisplay.class, player.getBoundingBox().inflate(64.0),
                            display -> display.getTags().contains(Effects.MARKER_TAG) && !encounters.isMarker(display))
                    .forEach(Display.TextDisplay::discard);
        }
    }

    private static int scanLevel(ServerLevel level, TrainerData data, EncounterManager encounters, TrainerSightConfig config, int limit) {
        long now = TrainerData.now(level.getServer());
        long day = TrainerData.day(level.getServer());
        List<ServerPlayer> players = level.players().stream()
                .filter(player -> TrainerBattleLauncher.isPlayerEligible(player, config))
                .filter(player -> !encounters.isPlayerBusy(player.getUUID()))
                .filter(player -> !data.isPlayerOnCooldown(player.getUUID(), now))
                .toList();
        if (players.isEmpty()) {
            return 0;
        }
        double searchRadius = data.largestRange(config.detectionRange)
                * Math.max(1.0, config.sneakingRangeMultiplier)
                * Math.max(1.0, config.sprintingRangeMultiplier)
                * Math.max(1.0, config.invisibleRangeMultiplier);
        Map<UUID, NPCEntity> trainers = new LinkedHashMap<>();
        for (ServerPlayer player : players) {
            for (NPCEntity npc : level.getEntitiesOfClass(NPCEntity.class, player.getBoundingBox().inflate(searchRadius),
                    candidate -> TrainerBattleLauncher.isTrainerEligible(candidate, config))) {
                trainers.putIfAbsent(npc.getUUID(), npc);
            }
        }
        int started = 0;
        for (NPCEntity npc : trainers.values()) {
            if (!encounters.isNpcBusy(npc.getUUID()) && !data.homes().containsKey(npc.getUUID())) {
                data.list(npc.getUUID(), new TrainerData.Listing(npc.getName().getString(),
                        level.dimension().location().toString(), npc.getBlockX(), npc.getBlockY(), npc.getBlockZ()));
            }
            if (started >= limit || encounters.isNpcBusy(npc.getUUID())) {
                continue;
            }
            RechallengeMode mode = data.mode(npc.getUUID(), config);
            ServerPlayer target = players.stream()
                    .filter(player -> !encounters.isPlayerBusy(player.getUUID()))
                    .filter(player -> !data.isBlocked(new TrainerData.Encounter(npc.getUUID(), player.getUUID()), mode, now, day))
                    .filter(player -> canDetect(npc, player, data, config))
                    .min(Comparator.comparingDouble(player -> player.distanceToSqr(npc)))
                    .orElse(null);
            if (target != null) {
                if (config.debugLogging) {
                    TrainerSight.LOGGER.info("{} spotted {}", npc.getName().getString(), target.getName().getString());
                }
                encounters.begin(level, npc, target, data, config);
                started++;
            }
        }
        return started;
    }

    private static boolean isDimensionAllowed(ServerLevel level, TrainerSightConfig config) {
        String id = level.dimension().location().toString();
        if (!config.dimensionWhitelist.isEmpty() && config.dimensionWhitelist.stream().noneMatch(id::equalsIgnoreCase)) {
            return false;
        }
        return config.dimensionBlacklist.stream().noneMatch(id::equalsIgnoreCase);
    }

    private static boolean canDetect(NPCEntity npc, ServerPlayer player, TrainerData data, TrainerSightConfig config) {
        double range = data.number(npc.getUUID(), TrainerSetting.RANGE, config.detectionRange);
        if (player.isShiftKeyDown()) {
            range *= config.sneakingRangeMultiplier;
        }
        if (player.isSprinting()) {
            range *= config.sprintingRangeMultiplier;
        }
        if (player.isInvisible()) {
            range *= config.invisibleRangeMultiplier;
        }
        if (range <= 0.0 || Math.abs(player.getY() - npc.getY()) > config.verticalRange) {
            return false;
        }
        Vec3 from = npc.getEyePosition();
        Vec3 to = player.getEyePosition();
        if (from.distanceToSqr(to) > range * range || !isInFieldOfView(npc, player, data, config)) {
            return false;
        }
        if (!config.requireLineOfSight) {
            return true;
        }
        ClipContext.Block shape = config.seeThroughTransparentBlocks ? ClipContext.Block.VISUAL : ClipContext.Block.COLLIDER;
        return npc.level().clip(new ClipContext(from, to, shape, ClipContext.Fluid.NONE, npc)).getType() == HitResult.Type.MISS;
    }

    private static boolean isInFieldOfView(NPCEntity npc, ServerPlayer player, TrainerData data, TrainerSightConfig config) {
        double dx = player.getX() - npc.getX();
        double dz = player.getZ() - npc.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-3) {
            return true;
        }
        float yaw = config.useHeadYawForFacing ? npc.getYHeadRot() : npc.getYRot();
        Vec3 facing = Vec3.directionFromRotation(0.0F, yaw);
        double dot = (facing.x * dx + facing.z * dz) / horizontal;
        return dot >= Math.cos(Math.toRadians(data.number(npc.getUUID(), TrainerSetting.FOV, config.fieldOfViewDegrees) / 2.0));
    }
}
