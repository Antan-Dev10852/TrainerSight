package antan.trainersight;

import antan.trainersight.command.TrainerSightCommands;
import antan.trainersight.config.ConfigManager;
import antan.trainersight.config.TrainerSightConfig;
import antan.trainersight.data.TrainerData;
import antan.trainersight.debug.ViewCones;
import antan.trainersight.detection.TrainerDetector;
import antan.trainersight.encounter.EncounterManager;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.UUID;

public final class TrainerSight {
    public static final String MOD_ID = "trainersight";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final EncounterManager ENCOUNTERS = new EncounterManager();
    public static final ViewCones VIEW_CONES = new ViewCones();

    private TrainerSight() {
    }

    public static void init(Path configDirectory) {
        ConfigManager.init(configDirectory);
        EncounterManager.subscribe();
        TrainerSightConfig config = ConfigManager.get();
        LOGGER.info("Trainer Sight loaded: enabled={}, range={}, fieldOfView={}", config.enabled, config.detectionRange, config.fieldOfViewDegrees);
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        TrainerSightCommands.register(dispatcher);
    }

    public static void onServerTick(MinecraftServer server) {
        TrainerSightConfig config = ConfigManager.get();
        TrainerData data = TrainerData.get(server);
        if (!config.enabled) {
            ENCOUNTERS.cancelAll(server, data, config);
        }
        ENCOUNTERS.tick(server, data, config);
        VIEW_CONES.tick(server, data, config);
        if (config.enabled && server.getTickCount() % config.detectionIntervalTicks == 0) {
            TrainerDetector.scan(server, data, ENCOUNTERS, config);
        }
    }

    public static void onPlayerLeave(UUID playerId) {
        VIEW_CONES.forget(playerId);
    }

    public static void onTrainerUnload(Entity entity) {
        Entity.RemovalReason reason = entity.getRemovalReason();
        MinecraftServer server = entity.getServer();
        if (server != null && reason != null && reason.shouldDestroy()) {
            TrainerData.get(server).forgetNpc(entity.getUUID());
        }
    }

    public static void onServerStopped() {
        ENCOUNTERS.clear();
        VIEW_CONES.clear();
    }
}
