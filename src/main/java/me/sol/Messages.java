package me.sol;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class Messages {
    private final Main plugin;
    private YamlConfiguration yaml;

    public Messages(Main plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) plugin.saveResource("messages.yml", false);
        yaml = YamlConfiguration.loadConfiguration(file);
        // Keys added by newer versions come from the copy inside the JAR
        yaml.setDefaults(YamlConfiguration.loadConfiguration(
                new InputStreamReader(plugin.getResource("messages.yml"), StandardCharsets.UTF_8)));
    }

    /** pairs are name, value, name, value... */
    public Component get(String key, Object... pairs) {
        String text = yaml.getString(key);
        if (text == null) text = key;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            text = text.replace("{" + pairs[i] + "}", String.valueOf(pairs[i + 1]));
        }
        return MiniMessage.miniMessage().deserialize(text);
    }

    public void send(CommandSender to, String key, Object... pairs) {
        to.sendMessage(get("prefix").append(get(key, pairs)));
    }
}
