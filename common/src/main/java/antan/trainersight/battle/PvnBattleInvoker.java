package antan.trainersight.battle;

import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class PvnBattleInvoker {
    private static final String METHOD_NAME = "pvn$default";

    private PvnBattleInvoker() {
    }

    static BattleStartResult invoke(ServerPlayer player, NPCEntity npc) throws ReflectiveOperationException {
        for (Method method : BattleBuilder.class.getDeclaredMethods()) {
            Class<?>[] types = method.getParameterTypes();
            if (!method.getName().equals(METHOD_NAME) || !Modifier.isStatic(method.getModifiers())
                    || types.length < 5 || !types[1].isInstance(player) || !types[2].isInstance(npc)) {
                continue;
            }
            Object[] arguments = new Object[types.length];
            arguments[0] = BattleBuilder.INSTANCE;
            arguments[1] = player;
            arguments[2] = npc;
            int declared = types.length - 3;
            int mask = 0;
            for (int index = 2; index < declared; index++) {
                mask |= 1 << index;
                Class<?> type = types[index + 1];
                if (type.isPrimitive()) {
                    arguments[index + 1] = Array.get(Array.newInstance(type, 1), 0);
                }
            }
            arguments[types.length - 2] = mask;
            method.setAccessible(true);
            return (BattleStartResult) method.invoke(null, arguments);
        }
        throw new NoSuchMethodException(METHOD_NAME);
    }
}
