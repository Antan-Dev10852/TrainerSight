package antan.trainersight.fabric;

import antan.trainersight.TrainerSight;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class TrainerSightFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        TrainerSight.init(FabricLoader.getInstance().getConfigDir());
        ServerTickEvents.END_SERVER_TICK.register(TrainerSight::onServerTick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> TrainerSight.onPlayerLeave(handler.getPlayer().getUUID()));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof NPCEntity) {
                TrainerSight.onTrainerUnload(entity);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TrainerSight.onServerStopped());
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> TrainerSight.registerCommands(dispatcher));
    }
}
