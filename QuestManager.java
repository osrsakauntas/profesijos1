package com.server.professions.quest;

import com.server.professions.ProfessionPlugin;
import com.server.professions.event.QuestCompleteEvent;
import com.server.professions.event.QuestProgressEvent;
import com.server.professions.event.QuestStartEvent;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionData;
import com.server.professions.profession.ProfessionType;
import com.server.professions.xp.XPSource;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import java.time.ZoneId;

public class QuestManager {
    private static final long QUEST_CANCEL_COOLDOWN_MILLIS = 10L * 60L * 1000L;
    private static final long WEEKLY_QUEST_COOLDOWN_MILLIS = 7L * 24L * 60L * 60L * 1000L;
    private final ProfessionPlugin plugin;
    private final Map<String, QuestDefinition> quests = new LinkedHashMap<>();
    public QuestManager(ProfessionPlugin plugin) { this.plugin = plugin; reload(); }

    public void reload() {
        quests.clear();
        loadSection("quests", false); loadSection("daily-quests", true); loadSection("daily-quests-v2", true); loadSection("weekly-quests", false);
    }

    private void loadSection(String path, boolean daily) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(path);
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            ConfigurationSection quest = section.getConfigurationSection(id);
            if (quest == null) continue;
            List<QuestStage> stages = new ArrayList<>();
            for (Map<?, ?> stage : quest.getMapList("stages")) {
                Object targetValue = stage.get("target");
                Object xpRewardValue = stage.get("xp-reward");
                Object descriptionValue = stage.get("target-description");
                long target = targetValue instanceof Number number ? number.longValue() : 1L;
                long xpReward = xpRewardValue instanceof Number number ? number.longValue() : 0L;
                stages.add(new QuestStage(target, balancedQuestXp(xpReward), descriptionValue == null ? "Atlik veiksmus" : String.valueOf(descriptionValue)));
            }
            QuestType.from(quest.getString("type", "")).ifPresent(type -> {
                ProfessionType profession = ProfessionType.from(quest.getString("profession")).orElse(null);
                if (profession == null && !daily) return;

                List<String> materials = quest.getStringList("materials");
                List<String> commands = quest.getStringList("commands");
                String displayName = quest.getString("display.name", "&6&lUžduotis");
                if (daily) displayName = displayName.replace("Kasdienis", "Savaitinis").replace("kasdienis", "savaitinis").replace("KASDIENIS", "SAVAITINIS");
                String description = quest.getString("display.description", "&7Įvykdyk užduoties tikslą ir gauk atlygį.");
                String icon = quest.getString("display.icon", "BOOK");
                String accent = quest.getString("display.accent", "&6");
                String prerequisite = quest.getString("requires", "");

                if (stages.size() > 1) {
                    String previousQuestId = prerequisite;
                    for (int index = 0; index < stages.size(); index++) {
                        QuestStage stage = stages.get(index);
                        String stageId = index == 0 ? id : id + "-" + (index + 1);
                        String stageName = displayName + " &8" + (index + 1) + "/" + stages.size();
                        quests.put(stageId, new QuestDefinition(
                                stageId, profession, type, materials, stage.getTarget(), stage.getXpReward(), commands,
                                stageName, description, stage.getTargetDescription(), icon, accent, previousQuestId, List.of(stage), daily
                        ));
                        previousQuestId = stageId;
                    }
                    return;
                }

                QuestStage stage = stages.isEmpty() ? null : stages.get(0);
                quests.put(id, new QuestDefinition(
                        id, profession, type, materials, stage == null ? quest.getLong("target", 1) : stage.getTarget(),
                        stage == null ? balancedQuestXp(quest.getLong("xp-reward", 0)) : stage.getXpReward(), commands,
                        displayName, description, stage == null ? quest.getString("display.target", "Atlik veiksmus") : stage.getTargetDescription(),
                        icon, accent, prerequisite, stage == null ? List.of() : List.of(stage), daily
                ));
            });
        }
    }

    private long balancedQuestXp(long amount) {
        double multiplier = Math.max(0.0D, plugin.getConfig().getDouble("levels.quest-xp-multiplier", 0.75D));
        return amount <= 0L || multiplier == 0.0D ? 0L : Math.max(1L, Math.round(amount * multiplier));
    }

    public void record(Player player, ProfessionType profession, QuestType activity, String subject, long amount) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null) return;
        if (!profile.getSelectedProfessions().contains(profession)) return;
        if (!plugin.getAbilityManager().canPerform(player, profession, activitySource(activity), subject)) return;
        ProfessionData data = profile.data(profession);
        for (QuestDefinition quest : quests.values()) {
            if (quest.isDaily() || quest.getProfession() != profession || !quest.matches(activity, subject) || !data.getActiveQuests().contains(quest.getId())) continue;
            long previousProgress = data.getQuestProgress().getOrDefault(quest.getId(), 0L);
            long progress = data.getQuestProgress().merge(quest.getId(), amount, Long::sum);
            Bukkit.getPluginManager().callEvent(new QuestProgressEvent(player, quest, progress));
            for (QuestStage stage : quest.getStages()) {
                if (previousProgress < stage.getTarget() && progress >= stage.getTarget()) {
                    completeStage(player, data, quest, stage, stage == quest.getStages().get(quest.getStages().size() - 1));
                }
            }
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof com.server.professions.gui.ProfessionMenuHolder holder) {
                if (holder.type() == com.server.professions.gui.ProfessionMenuHolder.MenuType.QUESTS && holder.profession() == profession) {
                    plugin.getProfessionGui().openQuests(player, profession);
                } else if (holder.type() == com.server.professions.gui.ProfessionMenuHolder.MenuType.ACTIVE_QUESTS) {
                    plugin.getProfessionGui().openActiveQuests(player, holder.page());
                }
            }
        }
    }

    public void recordDaily(Player player, QuestType activity, String subject, long amount) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || profile.getSelectedProfessions().isEmpty()) return;
        DailyQuestData data = prepareDailyQuests(profile);
        boolean changed = false;
        for (QuestDefinition quest : dailyQuests()) {
            if (quest.getProfession() != null && !profile.getSelectedProfessions().contains(quest.getProfession())) continue;
            if (quest.getProfession() != null && !plugin.getAbilityManager().canPerform(player, quest.getProfession(), activitySource(activity), subject)) continue;
            if (!quest.matches(activity, subject) || !data.getActiveQuests().contains(quest.getId())) continue;
            long previousProgress = data.getQuestProgress().getOrDefault(quest.getId(), 0L);
            long progress = data.getQuestProgress().merge(quest.getId(), amount, Long::sum);
            Bukkit.getPluginManager().callEvent(new QuestProgressEvent(player, quest, progress));
            for (QuestStage stage : quest.getStages()) {
                if (previousProgress < stage.getTarget() && progress >= stage.getTarget()) {
                    completeDailyStage(player, data, quest, stage, stage == quest.getStages().get(quest.getStages().size() - 1));
                }
            }
            changed = true;
        }
        if (changed && player.getOpenInventory().getTopInventory().getHolder() instanceof com.server.professions.gui.ProfessionMenuHolder holder) {
            if (holder.type() == com.server.professions.gui.ProfessionMenuHolder.MenuType.DAILY_QUESTS) {
                plugin.getProfessionGui().openDailyQuests(player, holder.page());
            } else if (holder.type() == com.server.professions.gui.ProfessionMenuHolder.MenuType.ACTIVE_QUESTS) {
                plugin.getProfessionGui().openActiveQuests(player, holder.page());
            }
        }
    }

    public boolean start(Player player, ProfessionType profession, String questId) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        QuestDefinition quest = quests.get(questId);
        if (profile == null || quest == null || quest.getProfession() != profession || !profile.getSelectedProfessions().contains(profession)) return false;

        ProfessionData data = profile.data(profession);
        if (data.getActiveQuests().contains(questId)) return false;
        long cooldownUntil = data.getQuestCooldowns().getOrDefault(questId, 0L);
        if (cooldownUntil > System.currentTimeMillis()) return false;
        if (!quest.getPrerequisite().isEmpty() && !data.getCompletedQuests().contains(quest.getPrerequisite())) return false;
        if (data.getActiveQuests().size() >= 3) {
            plugin.getMessageUtil().message(player, "quest-limit", Map.of("amount", "3"));
            return false;
        }

        data.getQuestCooldowns().remove(questId);
        data.getQuestProgress().remove(questId);
        data.getActiveQuests().add(questId);
        Bukkit.getPluginManager().callEvent(new QuestStartEvent(player, profession, quest));
        plugin.getMessageUtil().message(player, "quest-started", Map.of("quest", quest.getDisplayName()));
        return true;
    }

    public boolean cancel(Player player, ProfessionType profession, String questId) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        QuestDefinition quest = quests.get(questId);
        if (profile == null || quest == null || quest.getProfession() != profession || !profile.getSelectedProfessions().contains(profession)) return false;

        ProfessionData data = profile.data(profession);
        if (!data.getActiveQuests().remove(questId)) return false;

        data.getQuestProgress().remove(questId);
        data.getQuestCooldowns().put(questId, System.currentTimeMillis() + QUEST_CANCEL_COOLDOWN_MILLIS);
        plugin.getMessageUtil().message(player, "quest-cancelled", Map.of("quest", quest.getDisplayName()));
        return true;
    }

    public boolean startDaily(Player player, String questId) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        QuestDefinition quest = quests.get(questId);
        if (profile == null || quest == null || !quest.isDaily() || profile.getSelectedProfessions().isEmpty()) return false;
        if (quest.getProfession() != null && !profile.getSelectedProfessions().contains(quest.getProfession())) return false;

        DailyQuestData data = prepareDailyQuests(profile);
        if (data.getActiveQuests().contains(questId) || data.getCompletedQuests().contains(questId)) return false;
        long cooldownUntil = data.getQuestCooldowns().getOrDefault(questId, 0L);
        if (cooldownUntil > System.currentTimeMillis()) return false;
        if (data.getActiveQuests().size() >= 3) {
            plugin.getMessageUtil().message(player, "quest-limit", Map.of("amount", "3"));
            return false;
        }

        data.getQuestProgress().remove(questId);
        data.getQuestCooldowns().remove(questId);
        data.getActiveQuests().add(questId);
        Bukkit.getPluginManager().callEvent(new QuestStartEvent(player, profile.getSelectedProfessions().iterator().next(), quest));
        plugin.getMessageUtil().message(player, "quest-started", Map.of("quest", quest.getDisplayName()));
        return true;
    }

    public boolean cancelDaily(Player player, String questId) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        QuestDefinition quest = quests.get(questId);
        if (profile == null || quest == null || !quest.isDaily()) return false;

        DailyQuestData data = prepareDailyQuests(profile);
        if (!data.getActiveQuests().remove(questId)) return false;
        data.getQuestProgress().remove(questId);
        data.getQuestCooldowns().put(questId, System.currentTimeMillis() + QUEST_CANCEL_COOLDOWN_MILLIS);
        plugin.getMessageUtil().message(player, "quest-cancelled", Map.of("quest", quest.getDisplayName()));
        return true;
    }

    private void completeStage(Player player, ProfessionData data, QuestDefinition quest, QuestStage stage, boolean finalStage) {
        if (finalStage) {
            data.getActiveQuests().remove(quest.getId());
            data.getCompletedQuests().add(quest.getId());
            data.getQuestCooldowns().put(quest.getId(), nextMidnightMillis());
            Bukkit.getPluginManager().callEvent(new QuestCompleteEvent(player, quest));
        }
        plugin.getXPManager().addXP(player, quest.getProfession(), stage.getXpReward(), XPSource.QUEST_REWARD);
        Map<String, String> placeholders = Map.of(
                "quest", quest.getDisplayName(),
                "player", player.getName(),
                "stage", String.valueOf(quest.getStages().indexOf(stage) + 1),
                "stages", String.valueOf(quest.getStages().size()),
                "xp", String.valueOf(stage.getXpReward())
        );
        plugin.getMessageUtil().message(player, "quest-stage-completed", placeholders);
        if (finalStage) {
            quest.getCommands().forEach(command -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), plugin.getMessageUtil().replace(command, placeholders)));
            plugin.getMessageUtil().message(player, "quest-completed", placeholders);
        }
    }

    private void completeDailyStage(Player player, DailyQuestData data, QuestDefinition quest, QuestStage stage, boolean finalStage) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || profile.getSelectedProfessions().isEmpty()) return;
        ProfessionType profession = quest.getProfession() == null ? profile.getSelectedProfessions().iterator().next() : quest.getProfession();
        if (!profile.getSelectedProfessions().contains(profession)) return;
        if (finalStage) {
            data.getActiveQuests().remove(quest.getId());
            data.getCompletedQuests().add(quest.getId());
            data.getQuestCooldowns().put(quest.getId(), System.currentTimeMillis() + WEEKLY_QUEST_COOLDOWN_MILLIS);
            Bukkit.getPluginManager().callEvent(new QuestCompleteEvent(player, quest));
        }
        plugin.getXPManager().addXP(player, profession, stage.getXpReward(), XPSource.QUEST_REWARD);
        Map<String, String> placeholders = Map.of(
                "quest", quest.getDisplayName(),
                "player", player.getName(),
                "stage", String.valueOf(quest.getStages().indexOf(stage) + 1),
                "stages", String.valueOf(quest.getStages().size()),
                "xp", String.valueOf(stage.getXpReward())
        );
        plugin.getMessageUtil().message(player, "quest-stage-completed", placeholders);
        if (finalStage) {
            quest.getCommands().forEach(command -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), plugin.getMessageUtil().replace(command, placeholders)));
            plugin.getMessageUtil().message(player, "quest-completed", placeholders);
        }
    }

    public Collection<QuestDefinition> quests(ProfessionType type) {
        List<QuestDefinition> result = new ArrayList<>();
        quests.values().stream().filter(quest -> !quest.isDaily() && quest.getProfession() == type).forEach(result::add);
        return result;
    }

    private XPSource activitySource(QuestType type) {
        if (type == QuestType.CONVERT_ITEM) return XPSource.CRAFT_ITEM;
        if (type == QuestType.EARN_MONEY) return XPSource.SELL_ITEM;
        return XPSource.valueOf(type.name());
    }

    public Collection<QuestDefinition> dailyQuests() {
        return quests.values().stream().filter(QuestDefinition::isDaily).toList();
    }

    public Collection<QuestDefinition> dailyQuests(ProfessionType profession) {
        return dailyQuests().stream().filter(quest -> quest.getProfession() == profession).toList();
    }

    public QuestDefinition get(String id) {
        return quests.get(id);
    }

    private long nextMidnightMillis() {
        ZoneId zone = ZoneId.systemDefault();
        return LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
    }

    public DailyQuestData prepareDailyQuests(PlayerProfessionProfile profile) {
        DailyQuestData data = profile.getDailyQuests();
        long now = System.currentTimeMillis();
        data.getCompletedQuests().removeIf(questId -> {
            long cooldownUntil = data.getQuestCooldowns().computeIfAbsent(questId, id -> now + WEEKLY_QUEST_COOLDOWN_MILLIS);
            if (cooldownUntil > now) return false;
            data.getQuestProgress().remove(questId);
            data.getQuestCooldowns().remove(questId);
            return true;
        });
        return data;
    }
}