package antan.trainersight.util;

import net.minecraft.network.chat.Component;

public final class Messages {
    private Messages() {
    }

    public static Component component(String text) {
        return Component.literal(text.replace('&', '\u00A7'));
    }
}
