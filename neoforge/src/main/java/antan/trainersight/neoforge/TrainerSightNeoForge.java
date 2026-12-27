package antan.trainersight.neoforge;

import antan.trainersight.TrainerSight;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(TrainerSight.MOD_ID)
public final class TrainerSightNeoForge {
    public TrainerSightNeoForge() {
        TrainerSight.init(FMLPaths.CONFIGDIR.get());
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> TrainerSight.onServerTick(event.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> TrainerSight.onPlayerLeave(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent event) -> {
            if (!event.getLevel().isClientSide() && event.getEntity() instanceof NPCEntity) {
                TrainerSight.onTrainerUnload(event.getEntity());
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> TrainerSight.onServerStopped());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> TrainerSight.registerCommands(event.getDispatcher()));
    }
}
