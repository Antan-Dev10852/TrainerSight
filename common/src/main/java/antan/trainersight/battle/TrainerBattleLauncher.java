package antan.trainersight.battle;

import antan.trainersight.TrainerSight;
import antan.trainersight.config.TrainerSightConfig;
import antan.trainersight.util.Messages;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import kotlin.Unit;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

public final class TrainerBattleLauncher {
    private TrainerBattleLauncher() {
    }

    public static boolean isTrainerEligible(NPCEntity npc, TrainerSightConfig config) {
        if (!npc.isAlive() || npc.isRemoved() || npc.isInBattle()) {
            return false;
        }
        Set<String> tags = npc.getTags();
        if (config.requireTrainerActivation && !tags.contains(config.activationTrainerTag)) {
            return false;
        }
        if (config.respectCanChallengeFlag && !npc.getBattleConfiguration().getCanChallenge()) {
            return false;
        }
        if (!config.ignoredTrainerTag.isEmpty() && tags.contains(config.ignoredTrainerTag)) {
            return false;
        }
        if (!config.requiredTrainerTag.isEmpty() && !tags.contains(config.requiredTrainerTag)) {
            return false;
        }
        String classId = npc.getNpc().getId().toString();
        if (!config.npcClassWhitelist.isEmpty() && config.npcClassWhitelist.stream().noneMatch(classId::equalsIgnoreCase)) {
            return false;
        }
        return config.npcClassBlacklist.stream().noneMatch(classId::equalsIgnoreCase);
    }

    public static boolean isPlayerEligible(ServerPlayer player, TrainerSightConfig config) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator()) {
            return false;
        }
        if (config.ignoreCreativePlayers && player.isCreative()
                || config.ignoreSneakingPlayers && player.isShiftKeyDown()
                || config.ignoreInvisiblePlayers && player.isInvisible()) {
            return false;
        }
        if (!config.ignoredPlayerTag.isEmpty() && player.getTags().contains(config.ignoredPlayerTag)) {
            return false;
        }
        return BattleRegistry.INSTANCE.getBattleByParticipatingPlayer(player) == null;
    }

    public static void notifyChallenge(NPCEntity npc, ServerPlayer player, String message, TrainerSightConfig config) {
        if (!message.isEmpty()) {
            String text = message
                    .replace("{trainer}", npc.getName().getString())
                    .replace("{player}", player.getName().getString());
            player.displayClientMessage(Messages.component(text), config.challengeMessageAsActionBar);
        }
        ResourceLocation id = config.challengeSound.isEmpty() ? null : ResourceLocation.tryParse(config.challengeSound);
        if (id != null) {
            BuiltInRegistries.SOUND_EVENT.getOptional(id).ifPresent(sound -> player.level().playSound(
                    null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.NEUTRAL,
                    (float) config.challengeSoundVolume, (float) config.challengeSoundPitch));
        }
    }

    public static Optional<UUID> start(NPCEntity npc, ServerPlayer player) {
        AtomicReference<UUID> battleId = new AtomicReference<>();
        try {
            PvnBattleInvoker.invoke(player, npc).ifSuccessful(battle -> {
                battleId.set(battle.getBattleId());
                return Unit.INSTANCE;
            });
            if (battleId.get() == null) {
                TrainerSight.LOGGER.warn("Automatic battle was rejected for trainer {} and player {}", npc.getUUID(), player.getName().getString());
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            TrainerSight.LOGGER.warn("Trainer battle could not be started for {}", player.getName().getString(), exception);
        }
        return Optional.ofNullable(battleId.get());
    }
}
