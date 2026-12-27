package antan.trainersight.data;

import antan.trainersight.config.RechallengeMode;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum TrainerSetting {
    RANGE("range", 1.0, 64.0),
    FOV("fov", 10.0, 360.0),
    COOLDOWN("cooldown", 20.0, 72000.0),
    RECHALLENGE("rechallenge"),
    SPOT_MESSAGE("spotMessage"),
    DEFEATED_MESSAGE("defeatedMessage"),
    VICTORY_MESSAGE("victoryMessage"),
    WIN_COMMANDS("winCommands"),
    LOSE_COMMANDS("loseCommands");

    private final String key;
    private final double min;
    private final double max;

    TrainerSetting(String key) {
        this(key, 0.0, 0.0);
    }

    TrainerSetting(String key, double min, double max) {
        this.key = key;
        this.min = min;
        this.max = max;
    }

    public String key() {
        return key;
    }

    public boolean accepts(String value) {
        if (this == RECHALLENGE) {
            return Arrays.stream(RechallengeMode.values()).anyMatch(mode -> mode.name().equals(value.toUpperCase(Locale.ROOT)));
        }
        if (max <= 0.0) {
            return true;
        }
        try {
            double number = Double.parseDouble(value);
            return number >= min && number <= max;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    public static Optional<TrainerSetting> byKey(String key) {
        return Arrays.stream(values()).filter(setting -> setting.key.equalsIgnoreCase(key)).findFirst();
    }
}
