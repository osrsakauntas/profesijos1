package com.server.professions.listener;

import com.cryptomorin.xseries.XMaterial;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionType;
import com.server.professions.quest.QuestType;
import com.server.professions.xp.XPSource;
import lombok.RequiredArgsConstructor;
import org.bukkit.NamespacedKey;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.BrewingStand;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor
public class ProfessionActivityListener implements Listener {
    private final ProfessionPlugin plugin;
    private final Map<org.bukkit.Location, UUID> brewingPlayers = new HashMap<>();
    private final Map<UUID, Set<Integer>> pendingTrades = new HashMap<>();
    private final Map<UUID, Set<String>> pendingCrafts = new HashMap<>();
    private final Map<UUID, Double> walkingRemainders = new HashMap<>();
    private final Map<UUID, Double> swimmingRemainders = new HashMap<>();
    private final Map<UUID, Double> boatingRemainders = new HashMap<>();

    @EventHandler(priority = EventPriority.LOWEST)
    public void join(PlayerJoinEvent event) {
        plugin.getProfessionManager().loadPlayer(event.getPlayer());
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        plugin.getProfessionManager().savePlayer(event.getPlayer().getUniqueId());
        walkingRemainders.remove(event.getPlayer().getUniqueId());
        swimmingRemainders.remove(event.getPlayer().getUniqueId());
        boatingRemainders.remove(event.getPlayer().getUniqueId());
        brewingPlayers.values().removeIf(uniqueId -> uniqueId.equals(event.getPlayer().getUniqueId()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void breakBlock(BlockBreakEvent event) {
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        String material = XMaterial.matchXMaterial(event.getBlock().getType()).name();
        boolean treeWood = material.endsWith("_LOG") || material.endsWith("_WOOD")
                || material.endsWith("_HYPHAE") || material.endsWith("CRIMSON_STEM") || material.endsWith("WARPED_STEM");
        boolean oakWood = List.of("OAK_LOG", "OAK_WOOD", "STRIPPED_OAK_LOG", "STRIPPED_OAK_WOOD").contains(material);
        if (treeWood && !oakWood
                && !plugin.getProfessionManager().hasProfession(player.getUniqueId(), ProfessionType.ARCHITECT)) {
            event.setCancelled(true);
            player.sendMessage("§cGali kirsti tik ąžuolo (oak) medieną. Kitoms medienos rūšims reikia Mūrininko / Architekto profesijos.");
            return;
        }
        String cropAbove = XMaterial.matchXMaterial(event.getBlock().getRelative(org.bukkit.block.BlockFace.UP).getType()).name();
        if ((material.equals("DIRT") || material.equals("FARMLAND"))
                && isActivityConfigured(ProfessionType.FARMER, "harvest", cropAbove)
                && !hasProfession(player, ProfessionType.FARMER)) {
            event.setCancelled(true);
            return;
        }
        boolean farmerActivity = isActivityConfigured(ProfessionType.FARMER, "harvest", material);
        if (farmerActivity && !plugin.getAbilityManager().requireAction(player, ProfessionType.FARMER, XPSource.HARVEST_CROP, material)) {
            event.setCancelled(true);
            return;
        }
        boolean allowedToBreak = farmerActivity && plugin.getProfessionManager().hasProfession(player.getUniqueId(), ProfessionType.FARMER);
        if (farmerActivity && !allowedToBreak) {
            event.setCancelled(true);
            plugin.getMessageUtil().message(player, "profession-required",
                    Map.of("profession", plugin.getMessageUtil().professionName(ProfessionType.FARMER)));
            return;
        }
        if ((material.equals("WHEAT") || material.equals("CARROTS") || material.equals("POTATOES")
                || material.equals("BEETROOTS") || material.equals("NETHER_WART") || material.equals("COCOA"))
                && event.getBlock().getBlockData() instanceof Ageable ageable && ageable.getAge() != ageable.getMaximumAge()) return;
        if (isCreative(player)) return;
        Collection<ItemStack> drops = event.getBlock().getDrops(player.getInventory().getItemInMainHand(), player);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            boolean placedFruit = (material.equals("PUMPKIN") || material.equals("MELON"))
                    && event.getBlock().getChunk().getPersistentDataContainer().has(fruitKey(event.getBlock()), PersistentDataType.BYTE);
            if (placedFruit) event.getBlock().getChunk().getPersistentDataContainer().remove(fruitKey(event.getBlock()));
            if (!placedFruit) applyDropAbilities(player, ProfessionType.FARMER, XPSource.HARVEST_CROP, "harvest", material, drops, event);
            if (!wasPlaced(event.getBlock())) {
                applyDropAbilities(player, ProfessionType.BLACKSMITH, XPSource.MINE_ORE, "mine", material, drops, event);
                if (!drops.isEmpty()) reward(player, ProfessionType.BLACKSMITH, "mine", material, XPSource.MINE_ORE, QuestType.MINE_ORE);
            }
            if (farmerActivity) replantCrop(player, event, material);
            if (!placedFruit) reward(player, ProfessionType.FARMER, "harvest", material, XPSource.HARVEST_CROP, QuestType.HARVEST_CROP);
            activity(player, ProfessionType.ARCHITECT, QuestType.BREAK_BLOCK, material, 1);
            String architectBreakCategory = architectBlockCategory(material);
            if (architectBreakCategory != null) plugin.getQuestManager().record(player, ProfessionType.ARCHITECT, QuestType.BREAK_BLOCK, architectBreakCategory, 1);
            plugin.getQuestManager().record(player, ProfessionType.LYDERIS, QuestType.BREAK_BLOCK, leaderBreakMaterial(material), 1);
            plugin.getQuestManager().recordDaily(player, QuestType.BREAK_BLOCK, material, 1);
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void placeBlock(BlockPlaceEvent event) {
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        String material = XMaterial.matchXMaterial(event.getBlockPlaced().getType()).name();
        if (isActivityConfigured(ProfessionType.FARMER, "harvest", material)
                || List.of("MELON_STEM", "PUMPKIN_STEM", "ATTACHED_MELON_STEM", "ATTACHED_PUMPKIN_STEM").contains(material)) {
            if (!plugin.getAbilityManager().requireAction(player, ProfessionType.FARMER, XPSource.HARVEST_CROP, material)) event.setCancelled(true);
            if (!event.isCancelled() && (material.equals("PUMPKIN") || material.equals("MELON"))) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!event.isCancelled()) event.getBlockPlaced().getChunk().getPersistentDataContainer()
                            .set(fruitKey(event.getBlockPlaced()), PersistentDataType.BYTE, (byte) 1);
                });
            }
            return;
        }
        if (plugin.getProfessionManager().hasProfession(player.getUniqueId(), ProfessionType.ARCHITECT)
                && !plugin.getAbilityManager().requireAction(player, ProfessionType.ARCHITECT, XPSource.PLACE_BLOCK, material)) {
            event.setCancelled(true);
            return;
        }
        if (event.isCancelled() || isCreative(player)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            if (isActivityConfigured(ProfessionType.ARCHITECT, "place", material)
                    && plugin.getAbilityManager().roll(player, ProfessionType.ARCHITECT, "BUILD_SATURATION_CHANCE", XPSource.PLACE_BLOCK)) {
                player.setSaturation(Math.min(player.getFoodLevel(), player.getSaturation() + 1.0F));
            }
            if (!wasPlaced(event.getBlockPlaced())) {
                reward(player, ProfessionType.ARCHITECT, "place", material, XPSource.PLACE_BLOCK, QuestType.PLACE_BLOCK);
                String architectPlaceCategory = architectBlockCategory(material);
                if (architectPlaceCategory != null) plugin.getQuestManager().record(player, ProfessionType.ARCHITECT, QuestType.PLACE_BLOCK, architectPlaceCategory, 1);
                plugin.getQuestManager().recordDaily(player, QuestType.PLACE_BLOCK, material, 1);
            }
            markPlaced(event.getBlockPlaced());
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void markCreativePlacement(BlockPlaceEvent event) {
        if (isCreative(event.getPlayer())) markPlaced(event.getBlockPlaced());
    }

    private String blockPosition(org.bukkit.block.Block block) {
        return (block.getX() & 15) + "," + block.getY() + "," + (block.getZ() & 15);
    }

    private NamespacedKey fruitKey(org.bukkit.block.Block block) {
        return new NamespacedKey(plugin, "placed_fruit_" + (block.getX() & 15) + "_" + block.getY() + "_" + (block.getZ() & 15));
    }

    private boolean wasPlaced(org.bukkit.block.Block block) {
        String positions = block.getChunk().getPersistentDataContainer().get(new NamespacedKey(plugin, "worked_blocks"), PersistentDataType.STRING);
        return positions != null && positions.contains(";" + blockPosition(block) + ";");
    }

    private void markPlaced(org.bukkit.block.Block block) {
        if (wasPlaced(block)) return;
        NamespacedKey key = new NamespacedKey(plugin, "worked_blocks");
        String positions = block.getChunk().getPersistentDataContainer().getOrDefault(key, PersistentDataType.STRING, ";");
        block.getChunk().getPersistentDataContainer().set(key, PersistentDataType.STRING, positions + blockPosition(block) + ";");
    }

    @EventHandler(ignoreCancelled = true) public void plantCrop(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null || event.getItem() == null) return;
        String item = XMaterial.matchXMaterial(event.getItem().getType()).name();
        String soil = XMaterial.matchXMaterial(event.getClickedBlock().getType()).name();
        boolean planting = soil.equals("FARMLAND") && List.of("WHEAT_SEEDS", "CARROT", "POTATO", "BEETROOT_SEEDS", "MELON_SEEDS", "PUMPKIN_SEEDS").contains(item)
                || item.equals("NETHER_WART") && soil.equals("SOUL_SAND")
                || item.equals("COCOA_BEANS") && soil.equals("JUNGLE_LOG")
                || item.equals("SUGAR_CANE") && List.of("DIRT", "GRASS_BLOCK", "SAND", "RED_SAND", "SUGAR_CANE", "MUD").contains(soil);
        if (planting && !plugin.getAbilityManager().requireAction(event.getPlayer(), ProfessionType.FARMER, XPSource.HARVEST_CROP, item)) event.setCancelled(true);
    }

    @EventHandler public void trampleFarmland(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL || event.getClickedBlock() == null) return;
        if (!XMaterial.matchXMaterial(event.getClickedBlock().getType()).name().equals("FARMLAND")) return;
        if (!hasProfession(event.getPlayer(), ProfessionType.FARMER)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void enchant(EnchantItemEvent event) {
        if (!hasProfession(event.getEnchanter(), ProfessionType.ENCHANTER)) {
            event.setCancelled(true);
            return;
        }
        if (isCreative(event.getEnchanter())) return;
        int enchantCost = event.getExpLevelCost();
        double reduction = plugin.getAbilityManager().bestValue(event.getEnchanter(), ProfessionType.ENCHANTER, "ENCHANT_COST_REDUCTION", XPSource.ENCHANT_ITEM);
        if (reduction > 0.0D) event.setExpLevelCost(Math.max(1, (int) Math.ceil(event.getExpLevelCost() * (1.0D - reduction / 100.0D))));
        long amount = Math.round(plugin.getConfig().getLong("xp-sources.enchanter.enchant-xp", 30) * (1.0D + enchantCost / 10.0D));
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !event.getEnchanter().isOnline()) return;
            activity(event.getEnchanter(), ProfessionType.ENCHANTER, QuestType.ENCHANT_ITEM, "ENCHANT", 1, XPSource.ENCHANT_ITEM, amount);
            plugin.getQuestManager().recordDaily(event.getEnchanter(), QuestType.ENCHANT_ITEM, "ENCHANT", 1);
        });
    }
    @EventHandler public void useBrewingStand(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || !(event.getClickedBlock().getState() instanceof BrewingStand)) return;
        if (!hasProfession(event.getPlayer(), ProfessionType.ENCHANTER)) {
            event.setCancelled(true);
            return;
        }
        brewingPlayers.put(event.getClickedBlock().getLocation(), event.getPlayer().getUniqueId());
    }
    @EventHandler public void brew(BrewEvent event) {
        if (event.isCancelled()) return;
        UUID uniqueId = brewingPlayers.get(event.getBlock().getLocation());
        if (uniqueId == null) return;
        Player player = plugin.getServer().getPlayer(uniqueId);
        if (player == null || isCreative(player) || !plugin.getProfessionManager().hasProfession(uniqueId, ProfessionType.ENCHANTER)) return;
        for (ItemStack result : event.getResults()) {
            if (result != null && !result.getType().isAir() && !plugin.getAbilityManager().requireAction(player, ProfessionType.ENCHANTER,
                    XPSource.BREW_POTION, XMaterial.matchXMaterial(result.getType()).name())) {
                event.setCancelled(true);
                return;
            }
        }
        List<ItemStack> results = event.getResults().stream().filter(item -> item != null && !item.getType().isAir()).map(ItemStack::clone).toList();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            for (ItemStack result : results) {
                if (!(result.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta meta) || meta.getBasePotionType() == null
                        || java.util.Set.of("WATER", "AWKWARD", "MUNDANE", "THICK").contains(meta.getBasePotionType().name())) continue;
                String material = XMaterial.matchXMaterial(result.getType()).name();
                if (isActivityConfigured(ProfessionType.ENCHANTER, "brew", material)) applyExtraBrew(player, result);
                reward(player, ProfessionType.ENCHANTER, "brew", material, XPSource.BREW_POTION, QuestType.BREW_POTION, result.getAmount());
                plugin.getQuestManager().recordDaily(player, QuestType.BREW_POTION, material, result.getAmount());
            }
        });
    }
    @EventHandler public void craft(CraftItemEvent event) {
        if (event.isCancelled()) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String material = XMaterial.matchXMaterial(event.getRecipe().getResult().getType()).name();
        if (material.equals("FISHING_ROD") && !hasProfession(player, ProfessionType.FISHERMAN)) {
            event.setCancelled(true);
            return;
        }
        if (isArmorOrTool(material) && !material.equals("FISHING_ROD")
                && (!hasProfession(player, ProfessionType.BLACKSMITH)
                || !plugin.getAbilityManager().requireAction(player, ProfessionType.BLACKSMITH, XPSource.CRAFT_ITEM, toolTier(material)))) {
            event.setCancelled(true);
            return;
        }
        if (isActivityConfigured(ProfessionType.BAKER, "craft", material)
                && !plugin.getAbilityManager().requireAction(player, ProfessionType.BAKER, XPSource.CRAFT_ITEM, material)) {
            event.setCancelled(true);
            return;
        }
        if (isCreative(player)) return;
        ItemStack result = event.getRecipe().getResult().clone();
        Set<String> pending = pendingCrafts.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>());
        if (!pending.add(material)) return;
        long beforeAmount = playerItemAmount(player, result);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pending.remove(material);
            if (pending.isEmpty()) pendingCrafts.remove(player.getUniqueId(), pending);
            if (event.isCancelled() || !player.isOnline()) return;
            long craftedAmount = playerItemAmount(player, result) - beforeAmount;
            if (craftedAmount > 0) recordCraft(player, material, result, craftedAmount);
        });
    }

    private void recordCraft(Player player, String material, ItemStack result, long craftedAmount) {
        if (isActivityConfigured(ProfessionType.BAKER, "craft", material)) applyExtraCraft(player, result);
        reward(player, ProfessionType.BAKER, "craft", material, XPSource.CRAFT_ITEM, QuestType.CRAFT_ITEM, craftedAmount);
        activity(player, ProfessionType.BLACKSMITH, QuestType.CRAFT_ITEM, material, craftedAmount);
        plugin.getQuestManager().record(player, ProfessionType.FARMER, QuestType.CRAFT_ITEM, material, craftedAmount);
        plugin.getQuestManager().record(player, ProfessionType.ENCHANTER, QuestType.CRAFT_ITEM, material, craftedAmount);
        activity(player, ProfessionType.FISHERMAN, QuestType.CRAFT_ITEM, material, craftedAmount);
        activity(player, ProfessionType.ARCHITECT, QuestType.CRAFT_ITEM, material, craftedAmount);
        String architectCraftCategory = architectBlockCategory(material);
        if (architectCraftCategory != null) plugin.getQuestManager().record(player, ProfessionType.ARCHITECT, QuestType.CRAFT_ITEM, architectCraftCategory, craftedAmount);
        activity(player, ProfessionType.LYDERIS, QuestType.CRAFT_ITEM, material, craftedAmount);
        if (material.equals("IRON_NUGGET") || material.equals("GOLD_NUGGET")) {
            plugin.getQuestManager().record(player, ProfessionType.LYDERIS, QuestType.CONVERT_ITEM,
                    material.replace("_NUGGET", "_INGOT"), craftedAmount / result.getAmount());
        }
        plugin.getQuestManager().recordDaily(player, QuestType.CRAFT_ITEM, material, craftedAmount);
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void fish(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.FISHING && !hasProfession(event.getPlayer(), ProfessionType.FISHERMAN)) {
            event.setCancelled(true);
            return;
        }
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(event.getCaught() instanceof Item item)) return;
        if (isCreative(event.getPlayer())) return;
        event.setCancelled(true);
        ItemStack caughtItem = item.getItemStack().clone();
        item.remove();
        plugin.getFishingMinigameManager().start(event.getPlayer(), caughtItem);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void dropItem(PlayerDropItemEvent event) {
        event.getItemDrop().getPersistentDataContainer().set(new NamespacedKey(plugin, "player_dropped"), PersistentDataType.BYTE, (byte) 1);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void mergeItem(ItemMergeEvent event) {
        NamespacedKey key = new NamespacedKey(plugin, "player_dropped");
        if (event.getEntity().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) {
            event.getTarget().getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        }
    }
    @EventHandler public void collectItem(EntityPickupItemEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Player player) || isCreative(player)) return;
        if (event.getItem().getPersistentDataContainer().has(new NamespacedKey(plugin, "player_dropped"), PersistentDataType.BYTE)) return;
        ItemStack item = event.getItem().getItemStack();
        if (item == null || item.getType().isAir()) return;
        String material = XMaterial.matchXMaterial(item.getType()).name();
        plugin.getQuestManager().record(player, ProfessionType.FARMER, QuestType.COLLECT_ITEM, material, item.getAmount());
        plugin.getQuestManager().record(player, ProfessionType.ENCHANTER, QuestType.COLLECT_ITEM, material, item.getAmount());
        plugin.getQuestManager().record(player, ProfessionType.ARCHITECT, QuestType.COLLECT_ITEM, material, item.getAmount());
        plugin.getQuestManager().record(player, ProfessionType.LYDERIS, QuestType.COLLECT_ITEM, material, item.getAmount());
    }
    @EventHandler public void breedAnimal(EntityBreedEvent event) {
        if (event.isCancelled() || !(event.getBreeder() instanceof Player player) || isCreative(player)) return;
        String animal = farmAnimal(event.getEntity());
        if (animal != null) activity(player, ProfessionType.FARMER, QuestType.BREED_ENTITY, animal, 1);
        if (event.getEntity().getType().name().equals("HORSE")) activity(player, ProfessionType.LYDERIS, QuestType.BREED_ENTITY, "HORSE", 1);
    }
    @EventHandler public void killAnimal(EntityDeathEvent event) {
        Player player = event.getEntity().getKiller();
        if (player == null || isCreative(player)) return;
        String animal = farmAnimal(event.getEntity());
        if (animal != null) plugin.getQuestManager().record(player, ProfessionType.FARMER, QuestType.KILL_ENTITY, animal, 1);
        activity(player, ProfessionType.FISHERMAN, QuestType.KILL_ENTITY, event.getEntity().getType().name(), 1);
        activity(player, ProfessionType.ENCHANTER, QuestType.KILL_ENTITY, event.getEntity().getType().name(), 1);
        if (event.getEntity() instanceof org.bukkit.entity.Monster) activity(player, ProfessionType.LYDERIS, QuestType.KILL_ENTITY, event.getEntity().getType().name(), 1);
    }
    @EventHandler(ignoreCancelled = true) public void eatFood(PlayerItemConsumeEvent event) {
        if (isCreative(event.getPlayer()) || !event.getItem().getType().isEdible()) return;
        activity(event.getPlayer(), ProfessionType.FARMER, QuestType.EAT_FOOD, "FOOD", 1);
        activity(event.getPlayer(), ProfessionType.BAKER, QuestType.EAT_FOOD, "FOOD", 1);
        activity(event.getPlayer(), ProfessionType.MERCHANT, QuestType.EAT_FOOD, "FOOD", 1);
        activity(event.getPlayer(), ProfessionType.FISHERMAN, QuestType.EAT_FOOD, "FOOD", 1);
        plugin.getQuestManager().record(event.getPlayer(), ProfessionType.FISHERMAN, QuestType.EAT_FOOD, XMaterial.matchXMaterial(event.getItem().getType()).name(), 1);
        activity(event.getPlayer(), ProfessionType.ARCHITECT, QuestType.EAT_FOOD, "FOOD", 1);
        activity(event.getPlayer(), ProfessionType.LYDERIS, QuestType.EAT_FOOD, "FOOD", 1);
        plugin.getQuestManager().record(event.getPlayer(), ProfessionType.LYDERIS, QuestType.EAT_FOOD, XMaterial.matchXMaterial(event.getItem().getType()).name(), 1);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void collectHoneyBottle(PlayerInteractEvent event) {
        if (event.isCancelled() || event.getClickedBlock() == null || event.getItem() == null || event.getHand() == null || !event.getHand().name().equals("HAND")) return;
        String itemMaterial = XMaterial.matchXMaterial(event.getItem().getType()).name();
        String blockMaterial = XMaterial.matchXMaterial(event.getClickedBlock().getType()).name();
        if (!itemMaterial.equals("GLASS_BOTTLE") || (!blockMaterial.equals("BEEHIVE") && !blockMaterial.equals("BEE_NEST"))) return;
        Player player = event.getPlayer();
        long beforeAmount = playerItemAmount(player, XMaterial.matchXMaterial("HONEY_BOTTLE").map(XMaterial::parseItem).orElse(null));
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack honeyBottle = XMaterial.matchXMaterial("HONEY_BOTTLE").map(XMaterial::parseItem).orElse(null);
            if (honeyBottle == null) return;
            long gainedAmount = playerItemAmount(player, honeyBottle) - beforeAmount;
            if (gainedAmount > 0) {
                plugin.getQuestManager().record(player, ProfessionType.FARMER, QuestType.COLLECT_ITEM, "HONEY_BOTTLE", gainedAmount);
                plugin.getQuestManager().record(player, ProfessionType.LYDERIS, QuestType.COLLECT_ITEM, "HONEY_BOTTLE", gainedAmount);
            }
        });
    }
    @EventHandler public void move(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getWorld() == null || !event.getFrom().getWorld().equals(event.getTo().getWorld())) return;
        Player player = event.getPlayer();
        if (isCreative(player)) return;
        double x = event.getTo().getX() - event.getFrom().getX();
        double z = event.getTo().getZ() - event.getFrom().getZ();
        double distance = Math.sqrt(x * x + z * z);
        if (distance <= 0.0D) return;
        if (player.getVehicle() instanceof org.bukkit.entity.Boat boat && isBoatOnWater(boat)) {
            recordDistance(player, ProfessionType.FISHERMAN, QuestType.BOAT_DISTANCE, "BOAT", distance, boatingRemainders);
        } else if (player.isInWater() && player.getVehicle() == null) {
            recordDistance(player, ProfessionType.LYDERIS, QuestType.SWIM_DISTANCE, "SWIM", distance, swimmingRemainders);
        } else {
            recordDistance(player, ProfessionType.LYDERIS, QuestType.WALK_DISTANCE, "WALK", distance, walkingRemainders);
        }
    }
    @EventHandler public void fillMilkBucket(PlayerBucketFillEvent event) {
        if (event.isCancelled() || isCreative(event.getPlayer())) return;
        String material = XMaterial.matchXMaterial(event.getItemStack().getType()).name();
        activity(event.getPlayer(), ProfessionType.FARMER, QuestType.COLLECT_ITEM, material, event.getItemStack().getAmount());
    }
    @EventHandler public void tameWolf(EntityTameEvent event) {
        if (event.isCancelled() || !(event.getOwner() instanceof Player player) || isCreative(player) || !(event.getEntity() instanceof Wolf)) return;
        activity(player, ProfessionType.FARMER, QuestType.TAME_ENTITY, "WOLF", 1);
    }
    @EventHandler public void tradeWithVillager(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof Villager && !hasProfession(event.getPlayer(), ProfessionType.MERCHANT)) {
            event.setCancelled(true);
        }
    }
    @EventHandler public void completeMerchantTrade(InventoryClickEvent event) {
        if (event.isCancelled() || !(event.getWhoClicked() instanceof Player player) || isCreative(player)) return;
        if (event.getView().getTopInventory().getType() != InventoryType.MERCHANT || event.getSlotType() != InventoryType.SlotType.RESULT) return;
        if (!(event.getView().getTopInventory() instanceof MerchantInventory merchantInventory)) return;
        MerchantRecipe recipe = merchantInventory.getSelectedRecipe();
        if (recipe == null) return;
        if (!plugin.getAbilityManager().requireAction(player, ProfessionType.MERCHANT, XPSource.TRADE,
                XMaterial.matchXMaterial(recipe.getResult().getType()).name())) {
            event.setCancelled(true);
            return;
        }
        int recipeIndex = merchantInventory.getSelectedRecipeIndex();
        Set<Integer> pending = pendingTrades.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>());
        if (!pending.add(recipeIndex)) return;
        ItemStack result = recipe.getResult();
        if (result == null || result.getType().isAir()) {
            pending.remove(recipeIndex);
            return;
        }
        String material = XMaterial.matchXMaterial(result.getType()).name();
        long beforeAmount = playerItemAmount(player, result);
        List<ItemStack> ingredients = new ArrayList<>();
        for (ItemStack ingredient : recipe.getIngredients()) {
            if (ingredient != null && !ingredient.getType().isAir()) ingredients.add(ingredient.clone());
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pending.remove(recipeIndex);
            if (pending.isEmpty()) pendingTrades.remove(player.getUniqueId(), pending);
            if (event.isCancelled() || !player.isOnline()
                    || !plugin.getAbilityManager().canPerform(player, ProfessionType.MERCHANT, XPSource.TRADE, material)) return;
            long gainedAmount = playerItemAmount(player, result) - beforeAmount;
            if (gainedAmount <= 0) return;

            long trades = gainedAmount / result.getAmount();
            if (trades <= 0) return;
            if (plugin.getAbilityManager().roll(player, ProfessionType.MERCHANT, "BONUS_DROP_CHANCE", XPSource.TRADE)) {
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(result.clone());
                overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
            }
            activity(player, ProfessionType.MERCHANT, QuestType.TRADE, "VILLAGER", trades);
            double healing = plugin.getAbilityManager().bestValue(player, ProfessionType.MERCHANT, "TRADE_HEAL", XPSource.TRADE);
            if (healing > 0) player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + healing));
            plugin.getQuestManager().record(player, ProfessionType.MERCHANT, QuestType.BUY_ITEM, material, gainedAmount);
            plugin.getQuestManager().recordDaily(player, QuestType.BUY_ITEM, material, gainedAmount);
            if (material.equals("EMERALD")) {
                plugin.getQuestManager().record(player, ProfessionType.MERCHANT, QuestType.SELL_ITEM, material, gainedAmount);
            }
            for (ItemStack ingredient : ingredients) {
                String ingredientMaterial = XMaterial.matchXMaterial(ingredient.getType()).name();
                long ingredientAmount = (long) ingredient.getAmount() * trades;
                if (!ingredientMaterial.equals("EMERALD")) {
                    plugin.getQuestManager().record(player, ProfessionType.MERCHANT, QuestType.SELL_ITEM, ingredientMaterial, ingredientAmount);
                } else {
                    plugin.getQuestManager().record(player, ProfessionType.MERCHANT, QuestType.BUY_ITEM, ingredientMaterial, ingredientAmount);
                }
            }
        });
    }
    @EventHandler public void takeSmeltedItem(FurnaceExtractEvent event) {
        Player player = event.getPlayer();
        if (isCreative(player)) return;
        String material = XMaterial.matchXMaterial(event.getItemType()).name();
        long amount = event.getItemAmount();
        if (isActivityConfigured(ProfessionType.BLACKSMITH, "smelt", material)
                && plugin.getAbilityManager().canPerform(player, ProfessionType.BLACKSMITH, XPSource.SMELT_ITEM, material)
                && plugin.getAbilityManager().roll(player, ProfessionType.BLACKSMITH, "BONUS_DROP_CHANCE", XPSource.SMELT_ITEM)) {
            player.getWorld().dropItemNaturally(player.getLocation(), new ItemStack(event.getItemType(), 1));
        }
        if (isActivityConfigured(ProfessionType.BLACKSMITH, "smelt", material)
                && plugin.getAbilityManager().roll(player, ProfessionType.BLACKSMITH, "DOUBLE_DROP_CHANCE", XPSource.SMELT_ITEM)) {
            player.getWorld().dropItemNaturally(player.getLocation(), new ItemStack(event.getItemType(), 1));
        }
        reward(player, ProfessionType.BLACKSMITH, "smelt", material, XPSource.SMELT_ITEM, QuestType.SMELT_ITEM, amount);
        if (isActivityConfigured(ProfessionType.BAKER, "smelt", material)
                && plugin.getAbilityManager().roll(player, ProfessionType.BAKER, "BONUS_DROP_CHANCE", XPSource.SMELT_ITEM)) {
            player.getWorld().dropItemNaturally(player.getLocation(), new ItemStack(event.getItemType(), 1));
        }
        reward(player, ProfessionType.BAKER, "smelt", material, XPSource.SMELT_ITEM, QuestType.SMELT_ITEM, amount);
        activity(player, ProfessionType.ARCHITECT, QuestType.SMELT_ITEM, material, amount);
        activity(player, ProfessionType.LYDERIS, QuestType.SMELT_ITEM, material, amount);
        plugin.getQuestManager().recordDaily(player, QuestType.SMELT_ITEM, material, amount);
    }
    private void reward(Player player, ProfessionType profession, String group, String material, XPSource source, QuestType questType) {
        reward(player, profession, group, material, source, questType, 1);
    }

    private void reward(Player player, ProfessionType profession, String group, String material, XPSource source, QuestType questType, long questAmount) {
        if (!isActivityConfigured(profession, group, material)) return;
        long amount = plugin.getConfig().getLong("xp-sources." + profession.key() + "." + group + "." + material, 0);
        activity(player, profession, questType, material, questAmount, source, amount);
        if (questType == QuestType.HARVEST_CROP || questType == QuestType.MINE_ORE) {
            plugin.getQuestManager().recordDaily(player, questType, material, questAmount);
        }
    }

    private void activity(Player player, ProfessionType profession, QuestType questType, String subject, long amount) {
        long xp = plugin.getConfig().getLong("activity-xp." + profession.key() + "." + questType.name(), 0L);
        String group = switch (questType) {
            case CRAFT_ITEM -> "craft";
            case SMELT_ITEM -> "smelt";
            case KILL_ENTITY -> "kill";
            default -> null;
        };
        if (group != null) xp = plugin.getConfig().getLong("xp-sources." + profession.key() + "." + group + "." + subject, xp);
        activity(player, profession, questType, subject, amount, sourceFor(questType), xp);
    }

    private void activity(Player player, ProfessionType profession, QuestType questType, String subject, long amount, XPSource source, long xpPerAction) {
        if (amount <= 0) return;
        if (!plugin.getAbilityManager().canPerform(player, profession, source,
                profession == ProfessionType.BLACKSMITH && source == XPSource.CRAFT_ITEM ? toolTier(subject) : subject)) return;
        plugin.getQuestManager().record(player, profession, questType, subject, amount);
        if (xpPerAction > 0 && plugin.getXPManager().acceptsActivity(profession, source, subject)) {
            plugin.getXPManager().addXP(player, profession, xpPerAction * amount, source);
        }
    }

    private XPSource sourceFor(QuestType questType) {
        return switch (questType) {
            case BREAK_BLOCK -> XPSource.BREAK_BLOCK;
            case BREED_ENTITY -> XPSource.BREED_ENTITY;
            case KILL_ENTITY -> XPSource.KILL_ENTITY;
            case COLLECT_ITEM -> XPSource.COLLECT_ITEM;
            case EAT_FOOD -> XPSource.EAT_FOOD;
            case TAME_ENTITY -> XPSource.TAME_ENTITY;
            case WALK_DISTANCE -> XPSource.WALK_DISTANCE;
            case SWIM_DISTANCE -> XPSource.SWIM_DISTANCE;
            case BOAT_DISTANCE -> XPSource.BOAT_DISTANCE;
            case TRADE -> XPSource.TRADE;
            case SELL_ITEM -> XPSource.SELL_ITEM;
            case BUY_ITEM -> XPSource.BUY_ITEM;
            case CRAFT_ITEM, CONVERT_ITEM -> XPSource.CRAFT_ITEM;
            case SMELT_ITEM -> XPSource.SMELT_ITEM;
            case FISH -> XPSource.FISH;
            case ENCHANT_ITEM -> XPSource.ENCHANT_ITEM;
            case BREW_POTION -> XPSource.BREW_POTION;
            case HARVEST_CROP -> XPSource.HARVEST_CROP;
            case MINE_ORE -> XPSource.MINE_ORE;
            case PLACE_BLOCK -> XPSource.PLACE_BLOCK;
            case HEAL_PLAYER -> XPSource.HEAL_PLAYER;
            case EARN_MONEY -> XPSource.SELL_ITEM;
        };
    }

    private long playerItemAmount(Player player, ItemStack target) {
        if (target == null) return 0;
        long amount = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.isSimilar(target)) amount += item.getAmount();
        }
        ItemStack cursor = player.getItemOnCursor();
        if (cursor != null && cursor.isSimilar(target)) amount += cursor.getAmount();
        return amount;
    }

    private void recordDistance(Player player, ProfessionType profession, QuestType type, String subject, double distance, Map<UUID, Double> remainders) {
        UUID uniqueId = player.getUniqueId();
        double total = remainders.getOrDefault(uniqueId, 0.0D) + distance;
        long wholeBlocks = (long) total;
        remainders.put(uniqueId, total - wholeBlocks);
        if (wholeBlocks > 0) activity(player, profession, type, subject, wholeBlocks);
    }

    private boolean isBoatOnWater(org.bukkit.entity.Boat boat) {
        return boat.getLocation().getBlock().isLiquid()
                || boat.getLocation().subtract(0.0D, 1.0D, 0.0D).getBlock().isLiquid();
    }

    private boolean isLeaderRestrictedBreakMaterial(String material) {
        return material.equals("COBBLESTONE")
                || material.equals("IRON_ORE") || material.equals("DEEPSLATE_IRON_ORE")
                || material.equals("COAL_ORE") || material.equals("DEEPSLATE_COAL_ORE")
                || material.equals("GOLD_ORE") || material.equals("DEEPSLATE_GOLD_ORE");
    }

    private String leaderBreakMaterial(String material) {
        return material.endsWith("_LOG") || material.equals("LOG") || material.equals("LOG_2")
                || material.equals("CRIMSON_STEM") || material.equals("WARPED_STEM") ? "LOG" : material;
    }

    private boolean isLeaderCraftMaterial(String material) {
        return material.equals("STICK") || material.equals("CHEST") || material.equals("LANTERN")
                || material.equals("CAKE") || material.equals("GOLDEN_CARROT") || material.equals("GOLDEN_APPLE")
                || material.equals("IRON_NUGGET") || material.equals("GOLD_NUGGET");
    }

    private String architectBlockCategory(String material) {
        if (material.endsWith("_LOG") || material.equals("LOG") || material.equals("LOG_2")) return "LOGS";
        if (material.endsWith("_PLANKS")) return "PLANKS";
        if (material.endsWith("_STAIRS")) return "STAIRS";
        if (material.endsWith("_SLAB")) return "SLABS";
        if (material.endsWith("_DOOR")) return "DOORS";
        return null;
    }

    private boolean isFishMaterial(String material) {
        return material.equals("COD") || material.equals("SALMON")
                || material.equals("TROPICAL_FISH") || material.equals("PUFFERFISH");
    }

    private boolean isActivityConfigured(ProfessionType profession, String group, String material) {
        return plugin.getConfig().getLong("xp-sources." + profession.key() + "." + group + "." + material, 0L) > 0L;
    }

    private boolean isArmorOrTool(String material) {
        return material.endsWith("_HELMET")
                || material.endsWith("_CHESTPLATE")
                || material.endsWith("_LEGGINGS")
                || material.endsWith("_BOOTS")
                || material.endsWith("_SWORD")
                || material.endsWith("_PICKAXE")
                || material.endsWith("_AXE")
                || material.endsWith("_SHOVEL")
                || material.endsWith("_HOE")
                || material.equals("BOW")
                || material.equals("CROSSBOW")
                || material.equals("TRIDENT")
                || material.equals("MACE")
                || material.equals("SHEARS")
                || material.equals("FLINT_AND_STEEL")
                || material.equals("FISHING_ROD")
                || material.equals("BRUSH")
                || material.equals("SHIELD")
                || material.equals("ELYTRA");
    }

    private String toolTier(String material) {
        if (material.equals("SHIELD") || material.equals("SHEARS")) return "IRON";
        int separator = material.indexOf('_');
        return separator < 0 ? material : material.substring(0, separator);
    }

    private boolean hasProfession(Player player, ProfessionType profession) {
        if (plugin.getProfessionManager().hasProfession(player.getUniqueId(), profession)) return true;
        plugin.getMessageUtil().message(player, "profession-required", Map.of("profession", plugin.getMessageUtil().professionName(profession)));
        return false;
    }

    private boolean isCreative(Player player) {
        return "CREATIVE".equals(player.getGameMode().name());
    }

    private String farmAnimal(org.bukkit.entity.Entity entity) {
        if (entity instanceof Chicken) return "CHICKEN";
        if (entity instanceof Sheep) return "SHEEP";
        if (entity instanceof Cow) return "COW";
        if (entity instanceof Pig) return "PIG";
        return null;
    }

    private void applyDropAbilities(Player player, ProfessionType profession, XPSource source, String group, String material, Collection<ItemStack> drops, BlockBreakEvent event) {
        if (!isActivityConfigured(profession, group, material)) return;
        int copies = 0;
        if (plugin.getAbilityManager().roll(player, profession, "BONUS_DROP_CHANCE", source)) copies++;
        if (plugin.getAbilityManager().roll(player, profession, "DOUBLE_DROP_CHANCE", source)) copies++;
        if (plugin.getAbilityManager().roll(player, profession, "TRIPLE_DROP_CHANCE", source)) copies += 2;
        for (int copy = 0; copy < copies; copy++) {
            for (ItemStack drop : drops) event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), drop.clone());
        }
    }

    private void replantCrop(Player player, BlockBreakEvent event, String material) {
        if (!List.of("WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "NETHER_WART").contains(material)
                || !(event.getBlock().getBlockData() instanceof Ageable)) return;
        boolean grown = plugin.getAbilityManager().roll(player, ProfessionType.FARMER, "CROP_GROW_CHANCE", XPSource.HARVEST_CROP);
        if (!grown && !plugin.getAbilityManager().roll(player, ProfessionType.FARMER, "AUTO_REPLANT_CHANCE", XPSource.HARVEST_CROP)) return;
        org.bukkit.Location location = event.getBlock().getLocation();
        String seedName = switch (material) {
            case "WHEAT" -> "WHEAT_SEEDS";
            case "CARROTS" -> "CARROT";
            case "POTATOES" -> "POTATO";
            case "BEETROOTS" -> "BEETROOT_SEEDS";
            default -> "NETHER_WART";
        };
        XMaterial.matchXMaterial(material).map(XMaterial::parseMaterial).ifPresent(crop -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline() || !location.getBlock().getType().isAir()
                    || !plugin.getAbilityManager().canPerform(player, ProfessionType.FARMER, XPSource.HARVEST_CROP, material)) return;
            ItemStack seed = XMaterial.matchXMaterial(seedName).map(XMaterial::parseItem).orElse(null);
            if (seed == null || !player.getInventory().containsAtLeast(seed, 1)) return;
            player.getInventory().removeItem(seed);
            location.getBlock().setType(crop);
            if (grown && location.getBlock().getBlockData() instanceof Ageable ageable) {
                ageable.setAge(Math.min(1, ageable.getMaximumAge()));
                location.getBlock().setBlockData(ageable);
            }
        }));
    }

    private void applyExtraCraft(Player player, ItemStack result) {
        if (!plugin.getAbilityManager().roll(player, ProfessionType.BAKER, "BONUS_DROP_CHANCE", XPSource.CRAFT_ITEM)) return;
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(result.clone());
        overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
    }

    private void applyExtraBrew(Player player, ItemStack result) {
        if (!plugin.getAbilityManager().roll(player, ProfessionType.ENCHANTER, "BONUS_DROP_CHANCE", XPSource.BREW_POTION)) return;
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(result.clone());
        overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
    }

}