package antan.trainersight.encounter;

import antan.trainersight.TrainerSight;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import kotlin.Unit;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

final class BattleOutcomes {
    private static final Map<UUID, Set<UUID>> WINNERS = new HashMap<>();

    private BattleOutcomes() {
    }

    static void subscribe() {
        Object observable = CobblemonEvents.BATTLE_VICTORY;
        try {
            for (Method method : observable.getClass().getMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (!method.getName().equals("subscribe") || types.length != 2 || !types[0].isEnum() || !types[1].isInterface()) {
                    continue;
                }
                Object priority = Arrays.stream(types[0].getEnumConstants())
                        .filter(constant -> ((Enum<?>) constant).name().equals("NORMAL"))
                        .findFirst().orElseThrow();
                Object handler = Proxy.newProxyInstance(types[1].getClassLoader(), new Class<?>[]{types[1]}, (proxy, invoked, arguments) -> {
                    if (invoked.getDeclaringClass() == Object.class) {
                        return switch (invoked.getName()) {
                            case "equals" -> proxy == arguments[0];
                            case "hashCode" -> System.identityHashCode(proxy);
                            default -> "TrainerSightVictoryHandler";
                        };
                    }
                    if (arguments != null && arguments[0] instanceof BattleVictoryEvent event) {
                        WINNERS.put(event.getBattle().getBattleId(), StreamSupport.stream(event.getWinners().spliterator(), false)
                                .map(BattleActor::getUuid).collect(Collectors.toSet()));
                    }
                    return invoked.getReturnType() == void.class ? null : Unit.INSTANCE;
                });
                method.setAccessible(true);
                method.invoke(observable, priority, handler);
                return;
            }
            TrainerSight.LOGGER.warn("Battle results are unavailable, win and loss features are disabled");
        } catch (ReflectiveOperationException | RuntimeException exception) {
            TrainerSight.LOGGER.warn("Could not listen for battle results", exception);
        }
    }

    static Set<UUID> take(UUID battleId) {
        return WINNERS.remove(battleId);
    }

    static void clear() {
        WINNERS.clear();
    }
}
