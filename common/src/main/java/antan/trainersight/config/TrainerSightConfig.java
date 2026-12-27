package antan.trainersight.config;

import java.util.List;
import java.util.Objects;

public final class TrainerSightConfig {
    public int configVersion = 4;
    public boolean enabled = true;
    public boolean debugLogging = false;
    public double detectionRange = 16.0;
    public double verticalRange = 6.0;
    public double fieldOfViewDegrees = 90.0;
    public boolean useHeadYawForFacing = false;
    public int detectionIntervalTicks = 10;
    public int maxChallengesPerScan = 0;
    public boolean requireLineOfSight = true;
    public boolean seeThroughTransparentBlocks = false;
    public double sneakingRangeMultiplier = 1.0;
    public double sprintingRangeMultiplier = 1.0;
    public double invisibleRangeMultiplier = 1.0;
    public boolean ignoreCreativePlayers = false;
    public boolean ignoreSneakingPlayers = false;
    public boolean ignoreInvisiblePlayers = false;
    public int challengeDelayTicks = 20;
    public boolean cancelPendingChallengeWhenLost = true;
    public int battleCooldownTicks = 600;
    public int failedAttemptCooldownTicks = 100;
    public int playerCooldownTicks = 0;
    public boolean respectCanChallengeFlag = false;
    public boolean requireTrainerActivation = true;
    public String activationTrainerTag = "trainersight_enabled";
    public String requiredTrainerTag = "";
    public String ignoredTrainerTag = "trainersight_ignore";
    public String ignoredPlayerTag = "trainersight_ignore";
    public List<String> dimensionWhitelist = List.of();
    public List<String> dimensionBlacklist = List.of();
    public List<String> npcClassWhitelist = List.of();
    public List<String> npcClassBlacklist = List.of();
    public String challengeMessage = "&e{trainer}: &fHey! Let's battle!";
    public boolean challengeMessageAsActionBar = false;
    public String challengeSound = "minecraft:block.note_block.bell";
    public double challengeSoundVolume = 1.0;
    public double challengeSoundPitch = 1.0;
    public int commandPermissionLevel = 2;
    public double commandTargetRange = 64.0;
    public String reloadMessage = "Trainer Sight configuration reloaded. Automatic detection range: {range} blocks.";
    public String playerOnlyMessage = "This command must be run by an in-game admin looking at a trainer.";
    public String noTrainerMessage = "No Cobblemon trainer found in your line of sight within {range} blocks.";
    public String activatedMessage = "Trainer {trainer} activated for automatic line-of-sight challenges.";
    public String deactivatedMessage = "Automatic line-of-sight challenges deactivated for trainer {trainer}.";
    public String alreadyActivatedMessage = "Trainer {trainer} is already activated.";
    public String alreadyDeactivatedMessage = "Trainer {trainer} is already deactivated.";

    public RechallengeMode rechallengeMode = RechallengeMode.COOLDOWN;
    public boolean showAlertMarker = true;
    public String alertMarkerText = "&c&l!";
    public double alertMarkerHeight = 0.5;
    public boolean approachPlayer = true;
    public double approachSpeed = 0.6;
    public double approachStopDistance = 2.5;
    public int approachTimeoutTicks = 100;
    public boolean freezePlayer = false;
    public boolean returnAfterBattle = true;
    public int returnTimeoutTicks = 200;
    public String defeatedMessage = "&e{trainer}: &fYou got me!";
    public String victoryMessage = "&e{trainer}: &fBetter luck next time!";
    public List<String> winCommands = List.of();
    public List<String> loseCommands = List.of();
    public double viewConeParticleSpacing = 1.0;

    void sanitize() {
        TrainerSightConfig defaults = new TrainerSightConfig();
        configVersion = defaults.configVersion;
        detectionRange = clamp(detectionRange, 16.0, 1.0, 64.0);
        verticalRange = clamp(verticalRange, 6.0, 0.5, 64.0);
        fieldOfViewDegrees = clamp(fieldOfViewDegrees, 90.0, 10.0, 360.0);
        sneakingRangeMultiplier = clamp(sneakingRangeMultiplier, 1.0, 0.0, 4.0);
        sprintingRangeMultiplier = clamp(sprintingRangeMultiplier, 1.0, 0.0, 4.0);
        invisibleRangeMultiplier = clamp(invisibleRangeMultiplier, 1.0, 0.0, 4.0);
        challengeSoundVolume = clamp(challengeSoundVolume, 1.0, 0.0, 10.0);
        challengeSoundPitch = clamp(challengeSoundPitch, 1.0, 0.5, 2.0);
        commandTargetRange = clamp(commandTargetRange, 64.0, 1.0, 128.0);
        detectionIntervalTicks = Math.clamp(detectionIntervalTicks, 1, 100);
        maxChallengesPerScan = Math.clamp(maxChallengesPerScan, 0, 1000);
        challengeDelayTicks = Math.clamp(challengeDelayTicks, 0, 1200);
        battleCooldownTicks = Math.clamp(battleCooldownTicks, 20, 72000);
        failedAttemptCooldownTicks = Math.clamp(failedAttemptCooldownTicks, 20, 72000);
        playerCooldownTicks = Math.clamp(playerCooldownTicks, 0, 72000);
        commandPermissionLevel = Math.clamp(commandPermissionLevel, 0, 4);
        rechallengeMode = Objects.requireNonNullElse(rechallengeMode, RechallengeMode.COOLDOWN);
        alertMarkerText = Objects.requireNonNullElse(alertMarkerText, defaults.alertMarkerText);
        alertMarkerHeight = clamp(alertMarkerHeight, 0.5, 0.0, 4.0);
        approachSpeed = clamp(approachSpeed, 0.6, 0.1, 2.0);
        approachStopDistance = clamp(approachStopDistance, 2.5, 1.0, 16.0);
        approachTimeoutTicks = Math.clamp(approachTimeoutTicks, 20, 1200);
        returnTimeoutTicks = Math.clamp(returnTimeoutTicks, 20, 2400);
        defeatedMessage = Objects.requireNonNullElse(defeatedMessage, "");
        victoryMessage = Objects.requireNonNullElse(victoryMessage, "");
        winCommands = clean(winCommands);
        loseCommands = clean(loseCommands);
        viewConeParticleSpacing = clamp(viewConeParticleSpacing, 1.0, 0.25, 4.0);
        if (activationTrainerTag == null || activationTrainerTag.isBlank()) {
            activationTrainerTag = "trainersight_enabled";
        }
        requiredTrainerTag = Objects.requireNonNullElse(requiredTrainerTag, "");
        ignoredTrainerTag = Objects.requireNonNullElse(ignoredTrainerTag, "");
        ignoredPlayerTag = Objects.requireNonNullElse(ignoredPlayerTag, "");
        challengeMessage = Objects.requireNonNullElse(challengeMessage, "");
        challengeSound = Objects.requireNonNullElse(challengeSound, "");
        dimensionWhitelist = clean(dimensionWhitelist);
        dimensionBlacklist = clean(dimensionBlacklist);
        npcClassWhitelist = clean(npcClassWhitelist);
        npcClassBlacklist = clean(npcClassBlacklist);
        reloadMessage = Objects.requireNonNullElse(reloadMessage, defaults.reloadMessage);
        playerOnlyMessage = Objects.requireNonNullElse(playerOnlyMessage, defaults.playerOnlyMessage);
        noTrainerMessage = Objects.requireNonNullElse(noTrainerMessage, defaults.noTrainerMessage);
        activatedMessage = Objects.requireNonNullElse(activatedMessage, defaults.activatedMessage);
        deactivatedMessage = Objects.requireNonNullElse(deactivatedMessage, defaults.deactivatedMessage);
        alreadyActivatedMessage = Objects.requireNonNullElse(alreadyActivatedMessage, defaults.alreadyActivatedMessage);
        alreadyDeactivatedMessage = Objects.requireNonNullElse(alreadyDeactivatedMessage, defaults.alreadyDeactivatedMessage);
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream().filter(Objects::nonNull).toList();
    }

    private static double clamp(double value, double fallback, double min, double max) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }
}
