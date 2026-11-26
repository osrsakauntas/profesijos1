package com.server.professions.util;

import com.server.professions.ProfessionPlugin;
import lombok.RequiredArgsConstructor;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

@RequiredArgsConstructor
public class ConfigManager {
    private final ProfessionPlugin plugin;
    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        if (!plugin.getConfig().contains("levels.balance-version", true) || plugin.getConfig().getInt("levels.balance-version", 0) < 2) {
            File backup = new File(plugin.getDataFolder(), "config-before-medium-leveling.yml");
            try {
                if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
            } catch (IOException exception) {
                throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš XP balanso atnaujinimą", exception);
            }
            plugin.getConfig().set("levels.formula-enabled", true);
            plugin.getConfig().set("levels.base-xp", 600);
            plugin.getConfig().set("levels.xp-per-level", 90);
            plugin.getConfig().set("levels.quadratic-xp", 9);
            plugin.getConfig().set("levels.work-xp-multiplier", 1.25);
            plugin.getConfig().set("levels.quest-xp-multiplier", 0.75);
            plugin.getConfig().set("levels.balance-version", 2);
            plugin.saveConfig();
        }
        plugin.saveResource("messages.yml", false);
    }
}