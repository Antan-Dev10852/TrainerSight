package antan.trainersight.data;

import antan.trainersight.config.RechallengeMode;
import antan.trainersight.config.TrainerSightConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class TrainerData extends SavedData {
    public record Encounter(UUID npcId, UUID playerId) {
    }

    public record Home(String dimension, double x, double y, double z, float yaw) {
    }

    public record Listing(String name, String dimension, int x, int y, int z) {
    }

    private final Map<Encounter, Long> cooldowns = new HashMap<>();
    private final Map<Encounter, Long> defeats = new HashMap<>();
    private final Map<UUID, Long> playerCooldowns = new HashMap<>();
    private final Map<UUID, Map<String, String>> settings = new HashMap<>();
    private final Map<UUID, Home> homes = new HashMap<>();
    private final Map<UUID, Listing> listings = new LinkedHashMap<>();

    public static TrainerData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(TrainerData::new, TrainerData::load, null), "trainersight");
    }

    public static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    public static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    public boolean isBlocked(Encounter key, RechallengeMode mode, long now, long day) {
        if (cooldowns.getOrDefault(key, 0L) > now) {
            return true;
        }
        Long defeatDay = defeats.get(key);
        if (defeatDay == null) {
            return false;
        }
        return mode == RechallengeMode.NEVER || mode == RechallengeMode.DAILY && defeatDay == day;
    }

    public boolean isPlayerOnCooldown(UUID playerId, long now) {
        return playerCooldowns.getOrDefault(playerId, 0L) > now;
    }

    public void setCooldown(Encounter key, long expiry) {
        cooldowns.put(key, expiry);
        setDirty();
    }

    public void setPlayerCooldown(UUID playerId, long expiry) {
        playerCooldowns.put(playerId, expiry);
        setDirty();
    }

    public void recordDefeat(Encounter key, long day) {
        defeats.put(key, day);
        setDirty();
    }

    public void purgeExpired(long now) {
        boolean removed = cooldowns.values().removeIf(expiry -> expiry <= now);
        removed |= playerCooldowns.values().removeIf(expiry -> expiry <= now);
        if (removed) {
            setDirty();
        }
    }

    public String setting(UUID npcId, TrainerSetting setting, String fallback) {
        return settings.getOrDefault(npcId, Map.of()).getOrDefault(setting.key(), fallback);
    }

    public double number(UUID npcId, TrainerSetting setting, double fallback) {
        String value = setting(npcId, setting, null);
        return value == null ? fallback : Double.parseDouble(value);
    }

    public RechallengeMode mode(UUID npcId, TrainerSightConfig config) {
        String value = setting(npcId, TrainerSetting.RECHALLENGE, config.rechallengeMode.name());
        return RechallengeMode.valueOf(value.toUpperCase(Locale.ROOT));
    }

    public List<String> commands(UUID npcId, TrainerSetting setting, List<String> fallback) {
        String value = setting(npcId, setting, null);
        return value == null ? fallback : List.of(value.split(";"));
    }

    public Map<String, String> settings(UUID npcId) {
        return Map.copyOf(settings.getOrDefault(npcId, Map.of()));
    }

    public double largestRange(double fallback) {
        return settings.keySet().stream().mapToDouble(id -> number(id, TrainerSetting.RANGE, fallback)).reduce(fallback, Math::max);
    }

    public void set(UUID npcId, TrainerSetting setting, String value) {
        settings.computeIfAbsent(npcId, id -> new HashMap<>()).put(setting.key(), value);
        setDirty();
    }

    public void unset(UUID npcId, TrainerSetting setting) {
        Map<String, String> values = settings.get(npcId);
        if (values != null && values.remove(setting.key()) != null) {
            setDirty();
        }
    }

    public Map<UUID, Home> homes() {
        return Map.copyOf(homes);
    }

    public void rememberHome(UUID npcId, Home home) {
        if (homes.putIfAbsent(npcId, home) == null) {
            setDirty();
        }
    }

    public void forgetHome(UUID npcId) {
        if (homes.remove(npcId) != null) {
            setDirty();
        }
    }

    public Map<UUID, Listing> listings() {
        return listings;
    }

    public void list(UUID npcId, Listing listing) {
        if (!listing.equals(listings.put(npcId, listing))) {
            setDirty();
        }
    }

    public void unlist(UUID npcId) {
        if (listings.remove(npcId) != null) {
            setDirty();
        }
    }

    public void resetHistory(UUID npcId) {
        cooldowns.keySet().removeIf(key -> key.npcId().equals(npcId));
        defeats.keySet().removeIf(key -> key.npcId().equals(npcId));
        setDirty();
    }

    public void forgetNpc(UUID npcId) {
        resetHistory(npcId);
        settings.remove(npcId);
        homes.remove(npcId);
        listings.remove(npcId);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("cooldowns", writeEncounters(cooldowns));
        tag.put("defeats", writeEncounters(defeats));
        ListTag players = new ListTag();
        playerCooldowns.forEach((id, expiry) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("player", id);
            entry.putLong("value", expiry);
            players.add(entry);
        });
        tag.put("players", players);
        ListTag trainers = new ListTag();
        settings.forEach((id, values) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("npc", id);
            CompoundTag stored = new CompoundTag();
            values.forEach(stored::putString);
            entry.put("values", stored);
            trainers.add(entry);
        });
        tag.put("settings", trainers);
        ListTag homeList = new ListTag();
        homes.forEach((id, home) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("npc", id);
            entry.putString("dimension", home.dimension());
            entry.putDouble("x", home.x());
            entry.putDouble("y", home.y());
            entry.putDouble("z", home.z());
            entry.putFloat("yaw", home.yaw());
            homeList.add(entry);
        });
        tag.put("homes", homeList);
        ListTag listed = new ListTag();
        listings.forEach((id, listing) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("npc", id);
            entry.putString("name", listing.name());
            entry.putString("dimension", listing.dimension());
            entry.putInt("x", listing.x());
            entry.putInt("y", listing.y());
            entry.putInt("z", listing.z());
            listed.add(entry);
        });
        tag.put("listings", listed);
        return tag;
    }

    private static TrainerData load(CompoundTag tag, HolderLookup.Provider registries) {
        TrainerData data = new TrainerData();
        readEncounters(tag, "cooldowns", data.cooldowns);
        readEncounters(tag, "defeats", data.defeats);
        for (Tag raw : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            data.playerCooldowns.put(entry.getUUID("player"), entry.getLong("value"));
        }
        for (Tag raw : tag.getList("settings", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            CompoundTag stored = entry.getCompound("values");
            Map<String, String> values = new HashMap<>();
            for (String key : stored.getAllKeys()) {
                String value = stored.getString(key);
                if (TrainerSetting.byKey(key).filter(setting -> setting.accepts(value)).isPresent()) {
                    values.put(key, value);
                }
            }
            data.settings.put(entry.getUUID("npc"), values);
        }
        for (Tag raw : tag.getList("homes", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            data.homes.put(entry.getUUID("npc"), new Home(entry.getString("dimension"), entry.getDouble("x"),
                    entry.getDouble("y"), entry.getDouble("z"), entry.getFloat("yaw")));
        }
        for (Tag raw : tag.getList("listings", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            data.listings.put(entry.getUUID("npc"), new Listing(entry.getString("name"), entry.getString("dimension"),
                    entry.getInt("x"), entry.getInt("y"), entry.getInt("z")));
        }
        return data;
    }

    private static ListTag writeEncounters(Map<Encounter, Long> source) {
        ListTag list = new ListTag();
        source.forEach((key, value) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("npc", key.npcId());
            entry.putUUID("player", key.playerId());
            entry.putLong("value", value);
            list.add(entry);
        });
        return list;
    }

    private static void readEncounters(CompoundTag tag, String name, Map<Encounter, Long> target) {
        for (Tag raw : tag.getList(name, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            target.put(new Encounter(entry.getUUID("npc"), entry.getUUID("player")), entry.getLong("value"));
        }
    }
}
