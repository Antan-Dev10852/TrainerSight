package antan.trainersight.detection;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

public final class DetectionState {
    public record Encounter(UUID npcId, UUID playerId) {
    }

    private final Map<Encounter, Long> cooldowns = new HashMap<>();
    private final Map<Encounter, UUID> activeBattles = new HashMap<>();
    private final Map<Encounter, Long> pending = new HashMap<>();
    private final Map<UUID, Long> playerCooldowns = new HashMap<>();

    public boolean isOnCooldown(UUID npcId, UUID playerId, long now) {
        return cooldowns.getOrDefault(new Encounter(npcId, playerId), 0L) > now;
    }

    public boolean isPlayerOnCooldown(UUID playerId, long now) {
        return playerCooldowns.getOrDefault(playerId, 0L) > now;
    }

    public boolean isPlayerPending(UUID playerId) {
        return pending.keySet().stream().anyMatch(key -> key.playerId().equals(playerId));
    }

    public boolean isNpcPending(UUID npcId) {
        return pending.keySet().stream().anyMatch(key -> key.npcId().equals(npcId));
    }

    public void queue(Encounter key, long dueTick) {
        pending.put(key, dueTick);
        cooldowns.put(key, Long.MAX_VALUE);
    }

    public List<Encounter> duePending(long now) {
        return pending.entrySet().stream().filter(entry -> entry.getValue() <= now).map(Map.Entry::getKey).toList();
    }

    public void abort(Encounter key, long now, int cooldownTicks) {
        pending.remove(key);
        cooldowns.put(key, now + cooldownTicks);
    }

    public void abortAllPending(long now, int cooldownTicks) {
        for (Encounter key : List.copyOf(pending.keySet())) {
            abort(key, now, cooldownTicks);
        }
    }

    public void registerBattle(Encounter key, UUID battleId) {
        pending.remove(key);
        activeBattles.put(key, battleId);
        cooldowns.put(key, Long.MAX_VALUE);
    }

    public void releaseFinishedBattles(long now, int cooldownTicks, int playerCooldownTicks, Predicate<UUID> isActive) {
        activeBattles.entrySet().removeIf(entry -> {
            if (isActive.test(entry.getValue())) {
                return false;
            }
            cooldowns.put(entry.getKey(), now + cooldownTicks);
            if (playerCooldownTicks > 0) {
                playerCooldowns.put(entry.getKey().playerId(), now + playerCooldownTicks);
            }
            return true;
        });
    }

    public void purgeExpired(long now) {
        cooldowns.values().removeIf(expiry -> expiry <= now);
        playerCooldowns.values().removeIf(expiry -> expiry <= now);
    }

    public void forgetPlayer(UUID playerId) {
        cooldowns.keySet().removeIf(key -> key.playerId().equals(playerId));
        activeBattles.keySet().removeIf(key -> key.playerId().equals(playerId));
        pending.keySet().removeIf(key -> key.playerId().equals(playerId));
        playerCooldowns.remove(playerId);
    }

    public void forgetNpc(UUID npcId) {
        cooldowns.keySet().removeIf(key -> key.npcId().equals(npcId));
        activeBattles.keySet().removeIf(key -> key.npcId().equals(npcId));
        pending.keySet().removeIf(key -> key.npcId().equals(npcId));
    }

    public void clear() {
        cooldowns.clear();
        activeBattles.clear();
        pending.clear();
        playerCooldowns.clear();
    }
}
