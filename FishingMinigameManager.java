package com.server.professions.fishing;

import com.cryptomorin.xseries.XMaterial;
import com.cryptomorin.xseries.XSound;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import com.server.professions.quest.QuestType;
import com.server.professions.xp.XPSource;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@RequiredArgsConstructor
public class FishingMinigameManager implements Listener {
    private static final int BAR_CELLS = 32;
    private static final int UPDATE_TICKS = 2;
    private static final Map<String, Double> VANILLA_FISH_WEIGHTS = Map.of(
            "COD", 60.0D, "SALMON", 25.0D, "PUFFERFISH", 13.0D, "TROPICAL_FISH", 2.0D);

    private final ProfessionPlugin plugin;
    private final Map<UUID, ActiveCatch> activeCatches = new HashMap<>();
    private final Map<UUID, FishingBonus> fishingBonuses = new HashMap<>();

    public boolean start(Player player, ItemStack vanillaCatch) {
        if (!plugin.getProfessionManager().hasProfession(player.getUniqueId(), ProfessionType.FISHERMAN)) return false;
        if (activeCatches.containsKey(player.getUniqueId())) return false;

        ItemStack catchItem = selectCatch(player, vanillaCatch);
        FishingBonus bonus = fishingBonuses.get(player.getUniqueId());
        int ease = (int) plugin.getAbilityManager().bestValue(player, ProfessionType.FISHERMAN, "FISH_EASE", XPSource.FISH);
        boolean slowTugs = bonus != null && bonus.slowTugs;
        if (bonus != null && bonus.easyReel) {
            ease++;
        }
        if (bonus != null) bonus.easyReel = false;
        if (slowTugs) bonus.slowTugs = false;
        cleanupBonus(player.getUniqueId());
        CustomFish fish = CustomFish.from(catchItem, plugin).orElse(null);
        String material = XMaterial.matchXMaterial(catchItem.getType()).name();
        String rarity = fish == null ? switch (material) {
            case "SALMON" -> "Neįprasta";
            case "TROPICAL_FISH", "PUFFERFISH" -> "Reta";
            case "ENCHANTED_BOOK", "NAME_TAG", "SADDLE", "NAUTILUS_SHELL" -> "Labai reta";
            default -> "Paprasta";
        } : fish.rarity();
        int tier = switch (rarity) {
            case "Neįprasta" -> 1;
            case "Reta" -> 2;
            case "Labai reta" -> 3;
            case "Epinė" -> 4;
            case "Legendinė" -> 5;
            case "Mistinė" -> 6;
            default -> 0;
        };
        ActiveCatch catchState = new ActiveCatch(catchItem, tier, rarity, Math.max(0, Math.min(4, ease)), slowTugs, player.getWorld().getUID());
        player.sendTitle("§b" + fishName(catchItem), "§eKairiuoju pelės mygtuku §7valdyk žalią zoną", 5, 60, 10);
        begin(player, catchState);
        return true;
    }

    @EventHandler
    public void pull(PlayerInteractEvent event) {
        if (event.getHand() == null || !event.getHand().name().equals("HAND")) return;
        Player player = event.getPlayer();
        ActiveCatch catchState = activeCatches.get(player.getUniqueId());
        if (catchState == null) {
            if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                useCustomFish(event, player);
            }
            return;
        }
        event.setCancelled(true);
        if (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK) {
            moveZone(player, catchState);
        }
    }

    @EventHandler
    public void reel(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        ActiveCatch catchState = activeCatches.get(player.getUniqueId());
        if (catchState == null) return;
        moveZone(player, catchState);
    }

    private void moveZone(Player player, ActiveCatch catchState) {
        if (!holdingRod(player)) return;
        if (catchState.elapsedTicks - catchState.lastInputTick < UPDATE_TICKS) return;
        catchState.lastInputTick = catchState.elapsedTicks;
        catchState.zoneLeft = Math.min(BAR_CELLS - catchState.zoneWidth, catchState.zoneLeft + 1.0D);
    }

    @EventHandler
    public void preventAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && activeCatches.containsKey(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        removeCatch(event.getPlayer().getUniqueId());
        fishingBonuses.remove(event.getPlayer().getUniqueId());
    }

    public void activateSpecialUse(Player player, String specialUse, int amount) {
        UUID uniqueId = player.getUniqueId();
        FishingBonus bonus = fishingBonuses.computeIfAbsent(uniqueId, ignored -> new FishingBonus());
        switch (specialUse) {
            case "LUCKY_BAIT" -> bonus.luckyBaitCatches += amount;
            case "SECOND_CHANCE" -> bonus.secondChances += amount;
            case "DOUBLE_NEXT_CATCH" -> bonus.doubleNextCatch = true;
            case "EASY_REEL" -> bonus.easyReel = true;
            case "SLOW_TUGS" -> bonus.slowTugs = true;
            case "FISHERMAN_XP" -> plugin.getXPManager().addXP(player, ProfessionType.FISHERMAN, amount, XPSource.FISH);
            case "REPAIR_ROD" -> repairRod(player, amount);
            case "ANGLER_SUPPLY" -> giveAnglerSupply(player);
            case "MASTER_CATCH" -> {
                bonus.luckyBaitCatches += 1;
                bonus.secondChances++;
                bonus.doubleNextCatch = true;
                bonus.easyReel = true;
                bonus.slowTugs = true;
            }
            default -> { }
        }
        cleanupBonus(uniqueId);
    }

    private void begin(Player player, ActiveCatch catchState) {
        UUID uniqueId = player.getUniqueId();
        activeCatches.put(uniqueId, catchState);
        render(player, catchState);
        catchState.task = plugin.getServer().getScheduler().runTaskTimer(plugin,
                () -> tick(uniqueId, catchState), UPDATE_TICKS, UPDATE_TICKS);
        XSound.matchXSound("ENTITY_FISHING_BOBBER_SPLASH").ifPresent(sound -> sound.play(player));
    }

    private void tick(UUID uniqueId, ActiveCatch catchState) {
        if (activeCatches.get(uniqueId) != catchState) {
            catchState.task.cancel();
            return;
        }
        Player player = plugin.getServer().getPlayer(uniqueId);
        if (player == null || !player.isOnline() || player.isDead() || !holdingRod(player)
                || !player.getWorld().getUID().equals(catchState.worldId)
                || !plugin.getProfessionManager().hasProfession(uniqueId, ProfessionType.FISHERMAN)) {
            removeCatch(uniqueId);
            if (player != null && player.isOnline()) {
                plugin.getMessageUtil().actionBar(player, "fishing-minigame-failed", Map.of());
            }
            return;
        }
        catchState.elapsedTicks += UPDATE_TICKS;
        if (catchState.elapsedTicks <= 20) {
            render(player, catchState);
            return;
        }

        catchState.zoneLeft = Math.max(0.0D, catchState.zoneLeft - 0.24D);
        catchState.turnInTicks -= UPDATE_TICKS;
        if (catchState.turnInTicks <= 0) {
            double speed = (0.16D + catchState.tier * 0.035D) * (catchState.slowTugs ? 0.65D : 1.0D);
            catchState.fishVelocity = speed * ThreadLocalRandom.current().nextDouble(0.75D, 1.25D)
                    * (ThreadLocalRandom.current().nextBoolean() ? 1 : -1);
            catchState.turnInTicks = ThreadLocalRandom.current().nextInt(20, 45) - catchState.tier * 2;
            if (catchState.slowTugs) catchState.turnInTicks += 12;
        }
        catchState.fishPosition += catchState.fishVelocity;
        if (catchState.fishPosition < 0.0D || catchState.fishPosition >= BAR_CELLS - 1) {
            catchState.fishPosition = Math.max(0.0D, Math.min(BAR_CELLS - 1, catchState.fishPosition));
            catchState.fishVelocity = catchState.fishPosition <= 0.0D
                    ? Math.abs(catchState.fishVelocity) : -Math.abs(catchState.fishVelocity);
        }

        int fishCell = (int) Math.round(catchState.fishPosition);
        int zoneStart = (int) Math.round(catchState.zoneLeft);
        boolean inside = fishCell >= zoneStart && fishCell < zoneStart + catchState.zoneWidth;
        catchState.progressTicks = Math.max(0.0D, catchState.progressTicks
                + (inside ? UPDATE_TICKS : -(0.8D + catchState.tier * 0.12D)));
        if (catchState.progressTicks >= catchState.requiredTicks) {
            removeCatch(uniqueId);
            reward(player, catchState.item);
            Map<String, String> placeholders = Map.of("fish", fishName(catchState.item));
            plugin.getMessageUtil().actionBar(player, "fishing-minigame-success", placeholders);
            plugin.getMessageUtil().message(player, "fishing-minigame-success", placeholders);
            XSound.matchXSound("ENTITY_PLAYER_LEVELUP").ifPresent(sound -> sound.play(player));
            return;
        }
        if (catchState.elapsedTicks >= catchState.timeoutTicks) {
            fail(uniqueId);
            return;
        }
        render(player, catchState);
    }

    private void render(Player player, ActiveCatch catchState) {
        int fishCell = (int) Math.round(catchState.fishPosition);
        int zoneStart = (int) Math.round(catchState.zoneLeft);
        StringBuilder bar = new StringBuilder("&8[");
        for (int cell = 0; cell < BAR_CELLS; cell++) {
            boolean inZone = cell >= zoneStart && cell < zoneStart + catchState.zoneWidth;
            if (cell == fishCell) {
                bar.append(inZone ? "&e◆" : "&c◆");
            } else {
                bar.append(inZone ? "&a■" : "&3■");
            }
        }
        bar.append("&8]");
        int progress = Math.min(100, (int) (100.0D * catchState.progressTicks / catchState.requiredTicks));
        String remaining = String.format(Locale.ROOT, "%.1f", (catchState.timeoutTicks - catchState.elapsedTicks) / 20.0D);
        plugin.getMessageUtil().actionBar(player, "fishing-balance-bar", Map.of(
                "bar", bar.toString(), "progress", String.valueOf(progress),
                "remaining", remaining, "rarity", catchState.rarity
        ));
    }

    private ActiveCatch removeCatch(UUID uniqueId) {
        ActiveCatch catchState = activeCatches.remove(uniqueId);
        if (catchState != null && catchState.task != null) catchState.task.cancel();
        return catchState;
    }

    private boolean holdingRod(Player player) {
        return XMaterial.matchXMaterial(player.getInventory().getItemInMainHand().getType()).name().equals("FISHING_ROD")
                || XMaterial.matchXMaterial(player.getInventory().getItemInOffHand().getType()).name().equals("FISHING_ROD");
    }

    private ItemStack selectCatch(Player player, ItemStack vanillaCatch) {
        String material = XMaterial.matchXMaterial(vanillaCatch.getType()).name();
        if (!isFishMaterial(material)
                && plugin.getAbilityManager().canPerform(player, ProfessionType.FISHERMAN, XPSource.FISH, material)) {
            return vanillaCatch.clone();
        }
        FishingBonus bonus = fishingBonuses.get(player.getUniqueId());
        boolean boostedCatch = bonus != null && bonus.luckyBaitCatches > 0;
        if (boostedCatch) {
            bonus.luckyBaitCatches--;
            cleanupBonus(player.getUniqueId());
        }
        double chance = 35.0D + plugin.getAbilityManager().bestValue(player, ProfessionType.FISHERMAN, "RARE_FISH_CHANCE", XPSource.FISH);
        if (!boostedCatch && ThreadLocalRandom.current().nextDouble(100.0D) >= chance) return selectVanillaCatch(player, vanillaCatch);

        double totalWeight = 0.0D;
        for (CustomFish fish : CustomFish.values()) {
            if (plugin.getAbilityManager().canPerform(player, ProfessionType.FISHERMAN, XPSource.FISH, fish.rarity())) totalWeight += fish.chance();
        }
        if (totalWeight <= 0) return selectVanillaCatch(player, vanillaCatch);
        double roll = ThreadLocalRandom.current().nextDouble(totalWeight);
        for (CustomFish fish : CustomFish.values()) {
            if (!plugin.getAbilityManager().canPerform(player, ProfessionType.FISHERMAN, XPSource.FISH, fish.rarity())) continue;
            roll -= fish.chance();
            if (roll > 0.0D) continue;
            ItemStack customFish = fish.create(plugin);
            return customFish == null ? selectVanillaCatch(player, vanillaCatch) : customFish;
        }
        return selectVanillaCatch(player, vanillaCatch);
    }

    private ItemStack selectVanillaCatch(Player player, ItemStack vanillaCatch) {
        Map<ItemStack, Double> availableFish = new HashMap<>();
        double totalWeight = 0.0D;
        for (Map.Entry<String, Double> entry : VANILLA_FISH_WEIGHTS.entrySet()) {
            if (!plugin.getAbilityManager().canPerform(player, ProfessionType.FISHERMAN, XPSource.FISH, entry.getKey())) continue;
            ItemStack item = XMaterial.matchXMaterial(entry.getKey()).map(XMaterial::parseItem).orElse(null);
            if (item == null) continue;
            availableFish.put(item, entry.getValue());
            totalWeight += entry.getValue();
        }
        if (totalWeight <= 0.0D) return vanillaCatch.clone();
        double roll = ThreadLocalRandom.current().nextDouble(totalWeight);
        for (Map.Entry<ItemStack, Double> entry : availableFish.entrySet()) {
            roll -= entry.getValue();
            if (roll <= 0.0D) return entry.getKey();
        }
        return availableFish.keySet().iterator().next();
    }

    private void reward(Player player, ItemStack item) {
        CustomFish eligibleFish = CustomFish.from(item, plugin).orElse(null);
        if (!plugin.getAbilityManager().canPerform(player, ProfessionType.FISHERMAN, XPSource.FISH,
                eligibleFish == null ? XMaterial.matchXMaterial(item.getType()).name() : eligibleFish.rarity())) return;
        give(player, item);
        int bonusCopies = plugin.getAbilityManager().roll(player, ProfessionType.FISHERMAN, "DOUBLE_DROP_CHANCE", XPSource.FISH) ? 1 : 0;
        FishingBonus fishingBonus = fishingBonuses.get(player.getUniqueId());
        if (fishingBonus != null && fishingBonus.doubleNextCatch) {
            bonusCopies++;
            fishingBonus.doubleNextCatch = false;
            cleanupBonus(player.getUniqueId());
        }
        for (int copy = 0; copy < bonusCopies; copy++) give(player, item.clone());

        CustomFish customFish = CustomFish.from(item, plugin).orElse(null);
        String material = XMaterial.matchXMaterial(item.getType()).name();
        long amount = item.getAmount();
        long xp = customFish == null ? plugin.getConfig().getLong("xp-sources.fisherman.fish." + material, 0L) : Math.max(50L, customFish.xp() * 3L);
        String subject = customFish == null ? material : customFish.id().toUpperCase();
        if (customFish != null && plugin.getProfessionManager().getProfile(player.getUniqueId()).getDiscoveredFish().add(customFish.id())) {
            plugin.getXPManager().addXP(player, ProfessionType.FISHERMAN, customFish.discoveryXp(), XPSource.FISH);
            plugin.getMessageUtil().message(player, "fish-discovered", Map.of(
                    "fish", customFish.displayName(),
                    "rarity", customFish.rarity(),
                    "xp", String.valueOf(customFish.discoveryXp())
            ));
        }
        plugin.getQuestManager().record(player, ProfessionType.FISHERMAN, QuestType.FISH, subject, amount);
        if (isFishMaterial(material) || customFish != null) {
            plugin.getQuestManager().record(player, ProfessionType.FISHERMAN, QuestType.FISH, "FISH", amount);
        }
        if (!isFishMaterial(material) && customFish == null) {
            plugin.getQuestManager().record(player, ProfessionType.FISHERMAN, QuestType.FISH, "LOOT", amount);
        }
        if (xp > 0L) plugin.getXPManager().addXP(player, ProfessionType.FISHERMAN, xp * amount, XPSource.FISH);
    }

    private void fail(UUID uniqueId) {
        ActiveCatch catchState = removeCatch(uniqueId);
        Player player = plugin.getServer().getPlayer(uniqueId);
        if (catchState == null || player == null || !player.isOnline()) return;
        FishingBonus bonus = fishingBonuses.get(uniqueId);
        boolean paidRetry = bonus != null && bonus.secondChances > 0;
        if (!catchState.retryUsed && paidRetry) {
            bonus.secondChances--;
            cleanupBonus(uniqueId);
            ActiveCatch retry = new ActiveCatch(catchState.item, catchState.tier, catchState.rarity,
                    catchState.ease, catchState.slowTugs, catchState.worldId);
            retry.retryUsed = true;
            plugin.getMessageUtil().message(player, "fishing-balance-retry", Map.of());
            begin(player, retry);
            return;
        }
        plugin.getMessageUtil().actionBar(player, "fishing-minigame-failed", Map.of());
        plugin.getMessageUtil().message(player, "fishing-minigame-failed", Map.of());
        XSound.matchXSound("BLOCK_NOTE_BLOCK_BASS").ifPresent(sound -> sound.play(player));
    }

    private void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(overflow -> player.getWorld().dropItemNaturally(player.getLocation(), overflow));
    }

    private void repairRod(Player player, int repairAmount) {
        ItemStack rod = player.getInventory().getItemInOffHand();
        if (!XMaterial.matchXMaterial(rod.getType()).name().equals("FISHING_ROD") || !(rod.getItemMeta() instanceof Damageable meta)) return;
        meta.setDamage(Math.max(0, meta.getDamage() - repairAmount));
        rod.setItemMeta(meta);
    }

    private void giveAnglerSupply(Player player) {
        String[] supplies = {"FISHING_ROD", "STRING", "LILY_PAD"};
        ItemStack supply = XMaterial.matchXMaterial(supplies[ThreadLocalRandom.current().nextInt(supplies.length)])
                .map(XMaterial::parseItem).orElse(null);
        if (supply == null) return;
        if (XMaterial.matchXMaterial(supply.getType()).name().equals("STRING")) supply.setAmount(8);
        if (XMaterial.matchXMaterial(supply.getType()).name().equals("LILY_PAD")) supply.setAmount(4);
        give(player, supply);
    }

    private void cleanupBonus(UUID uniqueId) {
        FishingBonus bonus = fishingBonuses.get(uniqueId);
        if (bonus == null) return;
        if (bonus.luckyBaitCatches <= 0 && bonus.secondChances <= 0 && !bonus.doubleNextCatch && !bonus.easyReel && !bonus.slowTugs) {
            fishingBonuses.remove(uniqueId);
        }
    }

    private void useCustomFish(PlayerInteractEvent event, Player player) {
        ItemStack heldItem = player.getInventory().getItemInMainHand();
        CustomFish.from(heldItem, plugin).ifPresent(fish -> {
            event.setCancelled(true);
            if (fish.use(plugin, player)) {
                heldItem.setAmount(heldItem.getAmount() - 1);
                player.getInventory().setItemInMainHand(heldItem);
                plugin.getMessageUtil().message(player, "custom-fish-consumed", Map.of("fish", fish.displayName()));
            }
        });
    }

    private boolean isFishMaterial(String material) {
        return material.equals("COD") || material.equals("SALMON")
                || material.equals("TROPICAL_FISH") || material.equals("PUFFERFISH");
    }

    private String fishName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) return item.getItemMeta().getDisplayName();
        return switch (XMaterial.matchXMaterial(item.getType()).name()) {
            case "COD" -> "Menkė";
            case "SALMON" -> "Lašiša";
            case "TROPICAL_FISH" -> "Tropinė žuvis";
            case "PUFFERFISH" -> "Pūsliažuvė";
            default -> XMaterial.matchXMaterial(item.getType()).name().toLowerCase(Locale.ROOT).replace('_', ' ');
        };
    }

    @Getter
    private static class ActiveCatch {
        private final ItemStack item;
        private final int tier;
        private final String rarity;
        private final int ease;
        private final boolean slowTugs;
        private final UUID worldId;
        private final int zoneWidth;
        private final int requiredTicks;
        private final int timeoutTicks;
        private double zoneLeft;
        private double fishPosition;
        private double fishVelocity;
        private double progressTicks;
        private int elapsedTicks;
        private int turnInTicks;
        private int lastInputTick = -UPDATE_TICKS;
        private boolean retryUsed;
        private BukkitTask task;

        private ActiveCatch(ItemStack item, int tier, String rarity, int ease, boolean slowTugs, UUID worldId) {
            this.item = item;
            this.tier = tier;
            this.rarity = rarity;
            this.ease = ease;
            this.slowTugs = slowTugs;
            this.worldId = worldId;
            this.zoneWidth = Math.min(13, Math.max(3, 9 - tier + ease));
            this.requiredTicks = Math.max(40, 80 + tier * 8 - ease * 8);
            this.timeoutTicks = 340 + tier * 16;
            this.zoneLeft = (BAR_CELLS - zoneWidth) / 2.0D;
            this.fishPosition = zoneLeft + (zoneWidth - 1) / 2.0D;
        }
    }

    private static class FishingBonus {
        private int luckyBaitCatches;
        private int secondChances;
        private boolean doubleNextCatch;
        private boolean easyReel;
        private boolean slowTugs;
    }
}