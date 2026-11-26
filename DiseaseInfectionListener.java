package com.server.professions.listener;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DiseaseInfectionListener implements Listener {
    private final ProfessionPlugin plugin;
    private final Map<UUID, Map<UUID, HitProgress>> hitProgress = new HashMap<>();

    public DiseaseInfectionListener(ProfessionPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player source) || !(event.getEntity() instanceof Player target)) {
            return;
        }
        PlayerProfessionProfile sourceProfile = plugin.getProfessionManager().getProfile(source.getUniqueId());
        if (sourceProfile == null || sourceProfile.getDiseases().getActiveDiseases().isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        long resetMillis = Math.max(1L, plugin.getConfig().getLong("diseases.contagious-hit-window-seconds", 60L)) * 1000L;
        int requiredHits = Math.max(1, plugin.getConfig().getInt("diseases.contagious-required-hits", 5));
        Map<UUID, HitProgress> sourceProgress = hitProgress.computeIfAbsent(source.getUniqueId(), ignored -> new HashMap<>());
        HitProgress progress = sourceProgress.get(target.getUniqueId());
        if (progress == null || now - progress.lastHit > resetMillis) {
            progress = new HitProgress(0, now);
        }
        progress.hits++;
        progress.lastHit = now;
        sourceProgress.put(target.getUniqueId(), progress);
        if (progress.hits >= requiredHits) {
            plugin.getDiseaseManager().spreadDisease(source, target);
            sourceProgress.remove(target.getUniqueId());
            if (sourceProgress.isEmpty()) {
                hitProgress.remove(source.getUniqueId());
            }
        }
    }

    private static class HitProgress {
        private int hits;
        private long lastHit;

        private HitProgress(int hits, long lastHit) {
            this.hits = hits;
            this.lastHit = lastHit;
        }
    }
}