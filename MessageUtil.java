package com.server.professions.util;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RequiredArgsConstructor
public class MessageUtil {
    private static final Pattern HEX = Pattern.compile("(?i)#[0-9a-f]{6}");
    private final ProfessionPlugin plugin;
    private YamlConfiguration cachedMessages;
    public void message(Player player, String key) { message(player, key, Map.of()); }
    public void message(Player player, String key, Map<String, String> placeholders) { player.sendMessage(format(Objects.requireNonNullElse(messages().getString(key), "&cTrūksta žinutės: " + key), placeholders)); }
    public void message(CommandSender sender, String key, Map<String, String> placeholders) { sender.sendMessage(format(Objects.requireNonNullElse(messages().getString(key), "&cTrūksta žinutės: " + key), placeholders)); }
    public void actionBar(Player player, String key, Map<String, String> placeholders) { player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(format(Objects.requireNonNullElse(messages().getString(key), ""), placeholders))); }
    public String professionName(ProfessionType type) { return format(plugin.getConfig().getString("professions." + type.key() + ".display-name", type.key())); }
    public String professionName(ProfessionType type, int level) {
        if (level >= 50) {
            String title = plugin.getConfig().getString("professions." + type.key() + ".level-50-title");
            if (title != null && !title.isBlank()) return format(title);
        }
        return professionName(type);
    }
    public String replace(String value, Map<String, String> placeholders) { for (Map.Entry<String, String> entry : placeholders.entrySet()) value = value.replace("%" + entry.getKey() + "%", entry.getValue()); return value; }
    public String format(String value) { return format(value, Map.of()); }
    public String format(String value, Map<String, String> placeholders) {
        String text = replace(value == null ? "" : value, placeholders); Matcher matcher = HEX.matcher(text); StringBuffer output = new StringBuffer();
        while (matcher.find()) matcher.appendReplacement(output, Matcher.quoteReplacement(ChatColor.of(matcher.group()).toString()));
        matcher.appendTail(output); return ChatColor.translateAlternateColorCodes('&', output.toString());
    }
    public void reload() { cachedMessages = null; }
    private YamlConfiguration messages() {
        if (cachedMessages != null) return cachedMessages;
        YamlConfiguration custom = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages.yml"));
        try (InputStreamReader reader = new InputStreamReader(plugin.getResource("messages.yml"), StandardCharsets.UTF_8)) {
            custom.setDefaults(YamlConfiguration.loadConfiguration(reader));
        } catch (java.io.IOException exception) {
            plugin.getLogger().warning("Nepavyko perskaityti numatytųjų žinučių: " + exception.getMessage());
        }
        cachedMessages = custom;
        return cachedMessages;
    }
}