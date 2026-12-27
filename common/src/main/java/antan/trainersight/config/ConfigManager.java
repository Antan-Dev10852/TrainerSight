package antan.trainersight.config;

import antan.trainersight.TrainerSight;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Path path;
    private static volatile TrainerSightConfig config = new TrainerSightConfig();

    private ConfigManager() {
    }

    public static void init(Path directory) {
        path = directory.resolve(TrainerSight.MOD_ID + ".json");
        load();
    }

    public static TrainerSightConfig get() {
        return config;
    }

    public static void load() {
        TrainerSightConfig loaded = new TrainerSightConfig();
        boolean writable = true;
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                JsonObject source = JsonParser.parseReader(reader).getAsJsonObject();
                loaded = GSON.fromJson(source, TrainerSightConfig.class);
                int version = source.has("configVersion") ? source.get("configVersion").getAsInt() : 1;
                if (version < 2 && loaded.detectionRange == 8.0) {
                    loaded.detectionRange = 16.0;
                }
                if (version < 4) {
                    TrainerSightConfig defaults = new TrainerSightConfig();
                    if (loaded.challengeDelayTicks == 0) {
                        loaded.challengeDelayTicks = defaults.challengeDelayTicks;
                    }
                    if (loaded.challengeMessage == null || loaded.challengeMessage.isEmpty()) {
                        loaded.challengeMessage = defaults.challengeMessage;
                    }
                    if (loaded.challengeSound == null || loaded.challengeSound.isEmpty()) {
                        loaded.challengeSound = defaults.challengeSound;
                    }
                }
            } catch (IOException | RuntimeException exception) {
                TrainerSight.LOGGER.warn("Could not read {}, using defaults without overwriting it", path, exception);
                loaded = new TrainerSightConfig();
                writable = false;
            }
        }
        loaded.sanitize();
        config = loaded;
        if (writable) {
            save();
        }
    }

    private static void save() {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(config));
        } catch (IOException exception) {
            TrainerSight.LOGGER.warn("Could not write {}", path, exception);
        }
    }
}
