package antan.trainersight.debug;

import antan.trainersight.config.TrainerSightConfig;
import antan.trainersight.data.TrainerData;
import antan.trainersight.data.TrainerSetting;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ViewCones {
    private final Map<UUID, UUID> viewers = new HashMap<>();

    public boolean toggle(UUID viewerId, UUID npcId) {
        if (viewers.remove(viewerId, npcId)) {
            return false;
        }
        viewers.put(viewerId, npcId);
        return true;
    }

    public void tick(MinecraftServer server, TrainerData data, TrainerSightConfig config) {
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        viewers.forEach((viewerId, npcId) -> {
            ServerPlayer viewer = server.getPlayerList().getPlayer(viewerId);
            if (viewer != null && viewer.serverLevel().getEntity(npcId) instanceof NPCEntity npc) {
                draw(viewer, npc, data, config);
            }
        });
    }

    private void draw(ServerPlayer viewer, NPCEntity npc, TrainerData data, TrainerSightConfig config) {
        double range = data.number(npc.getUUID(), TrainerSetting.RANGE, config.detectionRange);
        double fov = data.number(npc.getUUID(), TrainerSetting.FOV, config.fieldOfViewDegrees);
        float yaw = config.useHeadYawForFacing ? npc.getYHeadRot() : npc.getYRot();
        double spacing = config.viewConeParticleSpacing;
        for (double distance = spacing; distance <= range; distance += spacing) {
            point(viewer, npc, (float) (yaw - fov / 2.0), distance);
            point(viewer, npc, (float) (yaw + fov / 2.0), distance);
        }
        double step = Math.max(1.0, Math.toDegrees(spacing / range));
        for (double angle = -fov / 2.0; angle <= fov / 2.0; angle += step) {
            point(viewer, npc, (float) (yaw + angle), range);
        }
    }

    private void point(ServerPlayer viewer, NPCEntity npc, float yaw, double distance) {
        Vec3 position = npc.position().add(Vec3.directionFromRotation(0.0F, yaw).scale(distance));
        viewer.serverLevel().sendParticles(viewer, ParticleTypes.END_ROD, true, position.x, npc.getEyeY(), position.z,
                1, 0.0, 0.0, 0.0, 0.0);
    }

    public void forget(UUID viewerId) {
        viewers.remove(viewerId);
    }

    public void clear() {
        viewers.clear();
    }
}
