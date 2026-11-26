package com.server.professions.disease;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.cryptomorin.xseries.XPotion;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class DiseaseManager {
    private final ProfessionPlugin plugin;
    private final Map<UUID, Integer> travelledChecks = new HashMap<>();
    private final Map<UUID, Map<DiseaseType, BukkitTask>> pendingInfections = new HashMap<>();
    private final Map<UUID, Map<UUID, Integer>> proximityChecks = new HashMap<>();
    private BukkitTask exposureTask;

    public DiseaseManager(ProfessionPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        long intervalTicks = Math.max(20L, plugin.getConfig().getLong("diseases.check-interval-seconds", 60L) * 20L);
        exposureTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkExposures, intervalTicks, intervalTicks);
    }

    public void stop() {
        if (exposureTask != null) {
            exposureTask.cancel();
            exposureTask = null;
        }
        pendingInfections.values().forEach(diseases -> diseases.values().forEach(BukkitTask::cancel));
        pendingInfections.clear();
        proximityChecks.clear();
    }

    public boolean infect(Player player, DiseaseType disease) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || !profile.getDiseases().infect(disease)) {
            return false;
        }
        plugin.getMessageUtil().message(player, "disease-infected", Map.of(
                "disease", disease.getDisplayName(),
                "cause", disease.getInfectionCause()
        ));
        applyDiseaseEffects(player);
        return true;
    }

    public boolean clearDiseases(Player player) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) {
            return false;
        }
        Map<DiseaseType, BukkitTask> pending = pendingInfections.remove(player.getUniqueId());
        if (pending != null) {
            pending.values().forEach(BukkitTask::cancel);
        }
        profile.getDiseases().getActiveDiseases().clear();
        profile.getDiseases().getMedicineDoses().clear();
        return true;
    }

    public void reduceDiseaseEffect(Player player, DiseaseType disease) {
        XPotion.matchXPotion(disease.getEffectType())
                .map(effect -> effect.buildPotionEffect(60, disease.getEffectAmplifier()))
                .ifPresent(effect -> {
                    player.removePotionEffect(effect.getType());
                    player.addPotionEffect(effect);
                });
    }

    private void checkExposures() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isDead() || player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            applyDiseaseEffects(player);
            checkNearbyInfections(player);
            DiseaseType exposure = exposureFor(player);
            if (exposure != null && ThreadLocalRandom.current().nextDouble() < plugin.getConfig().getDouble("diseases.infection-chance", 0.08D)) {
                warnAboutSymptoms(player, exposure);
            }
            if (player.isSprinting()) {
                int checks = travelledChecks.merge(player.getUniqueId(), 1, Integer::sum);
                int requiredChecks = Math.max(1, plugin.getConfig().getInt("diseases.exhaustion-sprint-minutes", 10));
                if (checks >= requiredChecks && ThreadLocalRandom.current().nextDouble() < plugin.getConfig().getDouble("diseases.infection-chance", 0.08D)) {
                    warnAboutSymptoms(player, DiseaseType.FATIGUE);
                    travelledChecks.put(player.getUniqueId(), 0);
                }
            } else {
                travelledChecks.remove(player.getUniqueId());
            }
        }
    }

    public void spreadDisease(Player source, Player target) {
        if (source.equals(target) || target.isDead() || target.getGameMode() == GameMode.CREATIVE || target.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        PlayerProfessionProfile sourceProfile = plugin.getProfessionManager().getProfile(source.getUniqueId());
        if (sourceProfile == null) {
            return;
        }
        sourceProfile.getDiseases().getActiveDiseases().keySet().stream()
                .filter(DiseaseType::isContagious)
                .findFirst()
                .ifPresent(disease -> warnAboutSymptoms(target, disease));
    }

    private void checkNearbyInfections(Player target) {
        double radius = plugin.getConfig().getDouble("diseases.contagious-radius", 3.0D);
        double radiusSquared = radius * radius;
        int requiredChecks = Math.max(1, plugin.getConfig().getInt("diseases.contagious-proximity-minutes", 3));
        Map<UUID, Integer> targetChecks = proximityChecks.computeIfAbsent(target.getUniqueId(), ignored -> new HashMap<>());
        for (Player source : Bukkit.getOnlinePlayers()) {
            if (source.equals(target) || !source.getWorld().equals(target.getWorld())
                    || source.getLocation().distanceSquared(target.getLocation()) > radiusSquared) {
                targetChecks.remove(source.getUniqueId());
                continue;
            }
            PlayerProfessionProfile sourceProfile = plugin.getProfessionManager().getProfile(source.getUniqueId());
            if (sourceProfile == null || sourceProfile.getDiseases().getActiveDiseases().keySet().stream().noneMatch(DiseaseType::isContagious)) {
                targetChecks.remove(source.getUniqueId());
                continue;
            }
            int checks = targetChecks.merge(source.getUniqueId(), 1, Integer::sum);
            if (checks >= requiredChecks) {
                spreadDisease(source, target);
                targetChecks.put(source.getUniqueId(), 0);
            }
        }
        if (targetChecks.isEmpty()) {
            proximityChecks.remove(target.getUniqueId());
        }
    }

    private void applyDiseaseEffects(Player player) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) {
            return;
        }
        int durationTicks = Math.max(20, plugin.getConfig().getInt("diseases.effect-duration-seconds", 75) * 20);
        for (DiseaseType disease : profile.getDiseases().getActiveDiseases().keySet()) {
            XPotion.matchXPotion(disease.getEffectType())
                    .map(effect -> effect.buildPotionEffect(durationTicks, disease.getEffectAmplifier()))
                    .ifPresent(player::addPotionEffect);
        }
    }

    private void warnAboutSymptoms(Player player, DiseaseType disease) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || profile.getDiseases().hasDisease(disease)
                || pendingInfections.getOrDefault(player.getUniqueId(), Map.of()).containsKey(disease)) {
            return;
        }
        plugin.getMessageUtil().message(player, "disease-symptoms", Map.of(
                "disease", disease.getDisplayName(),
                "symptoms", disease.getSymptoms()
        ));
        long delayTicks = Math.max(20L, plugin.getConfig().getLong("diseases.symptom-delay-minutes", 10L) * 60L * 20L);
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Map<DiseaseType, BukkitTask> diseases = pendingInfections.get(player.getUniqueId());
            if (diseases != null) {
                diseases.remove(disease);
                if (diseases.isEmpty()) {
                    pendingInfections.remove(player.getUniqueId());
                }
            }
            if (player.isOnline()) {
                infect(player, disease);
            }
        }, delayTicks);
        pendingInfections.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>()).put(disease, task);
    }

    private DiseaseType exposureFor(Player player) {
        double temperature = player.getLocation().getBlock().getTemperature();
        boolean storming = player.getWorld().hasStorm();
        int height = player.getLocation().getBlockY();
        String biome = player.getLocation().getBlock().getBiome().name();
        if (temperature <= plugin.getConfig().getDouble("diseases.cold-temperature", 0.25D) && (storming || height > 100)) {
            return DiseaseType.COLD;
        }
        if (temperature >= plugin.getConfig().getDouble("diseases.hot-temperature", 1.5D)) {
            return DiseaseType.SUNSTROKE;
        }
        if (height >= 120 && !storming) {
            return DiseaseType.MIGRAINE;
        }
        if (biome.contains("FLOWER_FOREST") || biome.contains("SUNFLOWER_PLAINS")) {
            return DiseaseType.ALLERGY;
        }
        if (height <= plugin.getConfig().getInt("diseases.cave-y-level", 30)) {
            return DiseaseType.COUGH;
        }
        if (storming && temperature >= 0.8D && temperature <= 1.0D) {
            return DiseaseType.FOOD_POISONING;
        }
        return null;
    }
}