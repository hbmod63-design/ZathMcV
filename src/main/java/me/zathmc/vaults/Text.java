package me.zathmc.vaults;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;

final class Text {
    // Supports &a style codes and &#RRGGBB hex colors
    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    static Component c(String s) {
        return LEGACY.deserialize(s);
    }

    static void send(CommandSender to, String s) {
        to.sendMessage(c(s));
    }
}
