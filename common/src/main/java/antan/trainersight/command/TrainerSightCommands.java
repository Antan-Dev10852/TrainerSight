package antan.trainersight.command;

import antan.trainersight.TrainerSight;
import antan.trainersight.config.ConfigManager;
import antan.trainersight.config.TrainerSightConfig;
import antan.trainersight.data.TrainerData;
import antan.trainersight.data.TrainerSetting;
import antan.trainersight.util.Messages;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntBiFunction;

public final class TrainerSightCommands {
    private TrainerSightCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(TrainerSight.MOD_ID)
                .requires(source -> source.hasPermission(ConfigManager.get().commandPermissionLevel))
                .then(Commands.literal("reload").executes(context -> reload(context.getSource())))
                .then(activation("activate", true))
                .then(activation("enable", true))
                .then(activation("deactivate", false))
                .then(activation("disable", false))
                .then(Commands.literal("info").executes(context -> withTrainer(context.getSource(), TrainerSightCommands::info)))
                .then(Commands.literal("list").executes(context -> list(context.getSource())))
                .then(Commands.literal("cone").executes(context -> withTrainer(context.getSource(), TrainerSightCommands::cone)))
                .then(Commands.literal("reset").executes(context -> withTrainer(context.getSource(), TrainerSightCommands::reset)))
                .then(Commands.literal("set")
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(keys(), builder))
                                .then(Commands.argument("value", StringArgumentType.greedyString())
                                        .executes(context -> withTrainer(context.getSource(), (source, npc) -> set(source, npc,
                                                StringArgumentType.getString(context, "key"),
                                                StringArgumentType.getString(context, "value")))))))
                .then(Commands.literal("unset")
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(keys(), builder))
                                .executes(context -> withTrainer(context.getSource(), (source, npc) -> set(source, npc,
                                        StringArgumentType.getString(context, "key"), null))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> activation(String name, boolean enabled) {
        return Commands.literal(name).executes(context -> setActivation(context.getSource(), enabled));
    }

    private static int reload(CommandSourceStack source) {
        ConfigManager.load();
        TrainerSightConfig config = ConfigManager.get();
        source.sendSuccess(() -> Messages.component(config.reloadMessage.replace("{range}", String.valueOf(config.detectionRange))), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int setActivation(CommandSourceStack source, boolean enabled) {
        TrainerSightConfig config = ConfigManager.get();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Messages.component(config.playerOnlyMessage));
            return 0;
        }
        NPCEntity npc = findLookedAtTrainer(player, config.commandTargetRange);
        if (npc == null) {
            source.sendFailure(Messages.component(config.noTrainerMessage.replace("{range}", String.valueOf(config.commandTargetRange))));
            return 0;
        }
        String tag = config.activationTrainerTag;
        boolean changed = enabled ? npc.addTag(tag) : npc.removeTag(tag);
        String template;
        if (enabled) {
            template = changed ? config.activatedMessage : config.alreadyActivatedMessage;
        } else {
            template = changed ? config.deactivatedMessage : config.alreadyDeactivatedMessage;
        }
        TrainerData data = TrainerData.get(source.getServer());
        if (enabled) {
            data.list(npc.getUUID(), new TrainerData.Listing(npc.getName().getString(),
                    npc.level().dimension().location().toString(), npc.getBlockX(), npc.getBlockY(), npc.getBlockZ()));
        } else {
            data.unlist(npc.getUUID());
        }
        String trainerName = npc.getName().getString();
        if (changed) {
            TrainerSight.LOGGER.info("Automatic challenges {} for trainer {} ({}) by {}",
                    enabled ? "activated" : "deactivated", trainerName, npc.getUUID(), player.getName().getString());
        }
        source.sendSuccess(() -> Messages.component(template.replace("{trainer}", trainerName)), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int withTrainer(CommandSourceStack source, ToIntBiFunction<CommandSourceStack, NPCEntity> action) {
        TrainerSightConfig config = ConfigManager.get();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Messages.component(config.playerOnlyMessage));
            return 0;
        }
        NPCEntity npc = findLookedAtTrainer(player, config.commandTargetRange);
        if (npc == null) {
            source.sendFailure(Messages.component(config.noTrainerMessage.replace("{range}", String.valueOf(config.commandTargetRange))));
            return 0;
        }
        return action.applyAsInt(source, npc);
    }

    private static List<String> keys() {
        return Arrays.stream(TrainerSetting.values()).map(TrainerSetting::key).toList();
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int info(CommandSourceStack source, NPCEntity npc) {
        boolean active = npc.getTags().contains(ConfigManager.get().activationTrainerTag);
        return reply(source, npc.getName().getString() + " (" + npc.getUUID() + ")\nActivated: " + active
                + "\nClass: " + npc.getNpc().getId()
                + "\nOverrides: " + TrainerData.get(source.getServer()).settings(npc.getUUID()));
    }

    private static int list(CommandSourceStack source) {
        StringBuilder text = new StringBuilder("Known trainers:");
        TrainerData.get(source.getServer()).listings().forEach((id, listing) -> text.append('\n')
                .append(listing.name()).append(" - ").append(listing.dimension()).append(' ')
                .append(listing.x()).append(' ').append(listing.y()).append(' ').append(listing.z()));
        return reply(source, text.toString());
    }

    private static int cone(CommandSourceStack source, NPCEntity npc) {
        boolean shown = TrainerSight.VIEW_CONES.toggle(source.getEntity().getUUID(), npc.getUUID());
        return reply(source, "View cone " + (shown ? "shown" : "hidden") + " for " + npc.getName().getString());
    }

    private static int reset(CommandSourceStack source, NPCEntity npc) {
        TrainerData.get(source.getServer()).resetHistory(npc.getUUID());
        return reply(source, "Cooldowns and defeats cleared for " + npc.getName().getString());
    }

    private static int set(CommandSourceStack source, NPCEntity npc, String key, String value) {
        TrainerSetting setting = TrainerSetting.byKey(key).orElse(null);
        if (setting == null || value != null && !setting.accepts(value)) {
            source.sendFailure(Component.literal("Invalid setting or value. Keys: " + String.join(", ", keys())));
            return 0;
        }
        TrainerData data = TrainerData.get(source.getServer());
        if (value == null) {
            data.unset(npc.getUUID(), setting);
        } else {
            data.set(npc.getUUID(), setting, value);
        }
        return reply(source, "Updated " + setting.key() + " for " + npc.getName().getString());
    }

    private static NPCEntity findLookedAtTrainer(ServerPlayer player, double range) {
        Vec3 start = player.getEyePosition();
        Vec3 direction = player.getViewVector(1.0F);
        Vec3 end = start.add(direction.scale(range));
        HitResult blockHit = player.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double limit = blockHit.getType() == HitResult.Type.MISS ? range * range : start.distanceToSqr(blockHit.getLocation()) + 0.01;
        AABB search = player.getBoundingBox().expandTowards(direction.scale(range)).inflate(1.0);
        List<NPCEntity> candidates = player.level().getEntitiesOfClass(NPCEntity.class, search, npc -> npc.isAlive() && !npc.isRemoved());
        return candidates.stream()
                .filter(npc -> distance(npc, start, end) <= Math.min(limit, range * range))
                .min(Comparator.comparingDouble(npc -> distance(npc, start, end)))
                .orElse(null);
    }

    private static double distance(NPCEntity npc, Vec3 start, Vec3 end) {
        return npc.getBoundingBox().inflate(0.3).clip(start, end).map(start::distanceToSqr).orElse(Double.MAX_VALUE);
    }
}
