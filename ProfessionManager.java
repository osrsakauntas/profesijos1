package com.server.professions.profession;

import com.server.professions.ProfessionPlugin;
import com.server.professions.event.ProfessionSelectEvent;
import com.server.professions.storage.YamlProfileStorage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class ProfessionManager {
    private final ProfessionPlugin plugin;
    private final YamlProfileStorage storage;
    private final Map<UUID, PlayerProfessionProfile> profiles = new ConcurrentHashMap<>();

    public ProfessionManager(ProfessionPlugin plugin) {
        this.plugin = plugin;
        this.storage = new YamlProfileStorage(plugin.getDataFolder());
    }

    public void loadPlayer(Player player) {
        UUID uniqueId = player.getUniqueId();
        try {
            profiles.computeIfAbsent(uniqueId, storage::load);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Nepavyko nuskaityti žaidėjo profesijų: " + uniqueId, exception);
            player.kickPlayer("Nepavyko nuskaityti profesijų failo. Pranešk administratoriui.");
            return;
        }
        plugin.updateProfessionSuffix(uniqueId);
    }

    public PlayerProfessionProfile getProfile(UUID uniqueId) {
        return profiles.get(uniqueId);
    }

    public void savePlayer(UUID uniqueId) {
        PlayerProfessionProfile profile = profiles.get(uniqueId);
        if (profile == null) {
            return;
        }
        try {
            storage.save(profile);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Nepavyko išsaugoti žaidėjo profesijų: " + uniqueId, exception);
        }
    }

    public void saveAll() {
        profiles.keySet().forEach(this::savePlayer);
    }

    public boolean select(Player player, ProfessionType type) {
        PlayerProfessionProfile profile = getProfile(player.getUniqueId());
        if (profile == null || profile.getSelectedProfessions().contains(type)) {
            return false;
        }
        if (profile.getSelectedProfessions().size() >= plugin.getConfig().getInt("max-professions", 1)) {
            return false;
        }
        ProfessionSelectEvent event = new ProfessionSelectEvent(player, type);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        profile.getSelectedProfessions().add(type);
        plugin.updateProfessionSuffix(player.getUniqueId());
        savePlayer(player.getUniqueId());
        return true;
    }

    public boolean assign(UUID uniqueId, ProfessionType type) {
        PlayerProfessionProfile profile = getProfile(uniqueId);
        if (profile == null || profile.getSelectedProfessions().contains(type)) {
            return false;
        }
        if (profile.getSelectedProfessions().size() >= plugin.getConfig().getInt("max-professions", 1)) {
            return false;
        }
        profile.getSelectedProfessions().add(type);
        plugin.updateProfessionSuffix(uniqueId);
        savePlayer(uniqueId);
        return true;
    }

    public boolean removeAll(UUID uniqueId) {
        PlayerProfessionProfile profile = getProfile(uniqueId);
        if (profile == null || profile.getSelectedProfessions().isEmpty()) {
            return false;
        }
        profile.getSelectedProfessions().forEach(type -> profile.getProfessions().put(type, new ProfessionData()));
        profile.getSelectedProfessions().clear();
        plugin.updateProfessionSuffix(uniqueId);
        savePlayer(uniqueId);
        return true;
    }

    public boolean hasProfession(UUID uniqueId, ProfessionType type) {
        PlayerProfessionProfile profile = getProfile(uniqueId);
        return profile != null && profile.getSelectedProfessions().contains(type);
    }

    public void reset(UUID uniqueId, ProfessionType type) {
        PlayerProfessionProfile profile = getProfile(uniqueId);
        if (profile != null) {
            profile.getProfessions().put(type, new ProfessionData());
            plugin.updateProfessionSuffix(uniqueId);
            savePlayer(uniqueId);
        }
    }
}