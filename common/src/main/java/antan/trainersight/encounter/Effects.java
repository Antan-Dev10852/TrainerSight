package antan.trainersight.encounter;

import antan.trainersight.config.TrainerSightConfig;
import antan.trainersight.util.Messages;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.stream.Stream;

public final class Effects {
    public static final String MARKER_TAG = "trainersight_marker";
    private static final ResourceLocation FREEZE = ResourceLocation.fromNamespaceAndPath("trainersight", "freeze");

    private Effects() {
    }

    static Entity spawnMarker(ServerLevel level, NPCEntity npc, TrainerSightConfig config) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:text_display");
        tag.putString("billboard", "center");
        tag.putString("text", Component.Serializer.toJson(Messages.component(config.alertMarkerText), level.registryAccess()));
        Entity marker = EntityType.loadEntityRecursive(tag, level, entity -> entity);
        if (marker != null) {
            marker.addTag(MARKER_TAG);
            marker.moveTo(npc.getX(), npc.getY() + npc.getBbHeight() + config.alertMarkerHeight, npc.getZ(), 0.0F, 0.0F);
            level.addFreshEntity(marker);
        }
        return marker;
    }

    static void freeze(ServerPlayer player) {
        attributes(player).forEach(attribute -> attribute.addOrUpdateTransientModifier(
                new AttributeModifier(FREEZE, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)));
    }

    static void unfreeze(ServerPlayer player) {
        attributes(player).forEach(attribute -> attribute.removeModifier(FREEZE));
    }

    private static Stream<AttributeInstance> attributes(ServerPlayer player) {
        return Stream.of(player.getAttribute(Attributes.MOVEMENT_SPEED), player.getAttribute(Attributes.JUMP_STRENGTH))
                .filter(attribute -> attribute != null);
    }
}
