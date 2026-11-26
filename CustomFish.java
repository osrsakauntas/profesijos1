package com.server.professions.fishing;

import com.cryptomorin.xseries.XMaterial;
import com.cryptomorin.xseries.XPotion;
import com.server.professions.ProfessionPlugin;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Optional;

public enum CustomFish {
    TIDAL_SALMON("tidal_salmon", "SALMON", "&bPotvynio lašiša", "&7Panaudojus: &bKvėpavimas vandenyje I &735 sek.", 8.0D, 15L, 25L, "Neįprasta", "WATER_BREATHING", 700, null, 0),
    SWIFTFIN("swiftfin", "COD", "&eSparnapelekis", "&7Panaudojus: &eGreitis I &722 sek.", 6.0D, 28L, 50L, "Reta", "SPEED", 440, null, 0),
    REEF_PERCH("reef_perch", "TROPICAL_FISH", "&aKoralinis ešerys", "&7Išmainyk į &b2 prizmarino skeveldras&7.", 7.0D, 20L, 35L, "Neįprasta", null, 0, "PRISMARINE_SHARD", 2),
    GOLDEN_CARP("golden_carp", "COD", "&6Auksinis karpis", "&7Išmainyk į &e4 aukso grynuolius&7.", 4.5D, 35L, 60L, "Reta", null, 0, "GOLD_NUGGET", 4),
    STORM_EEL("storm_eel", "PUFFERFISH", "&9Audros ungurys", "&7Panaudojus: &9Atsparumas I &725 sek.", 4.0D, 32L, 55L, "Reta", "DAMAGE_RESISTANCE", 500, null, 0),
    MOON_CARP("moon_carp", "SALMON", "&dMėnulio karpis", "&7Panaudojus: &dNaktinis matymas I &760 sek.", 3.0D, 40L, 70L, "Reta", "NIGHT_VISION", 1200, null, 0),
    CRYSTAL_TROUT("crystal_trout", "COD", "&bKrištolinis upėtakis", "&7Išmainyk į &b3 ametisto skeveldras&7.", 2.5D, 48L, 85L, "Labai reta", null, 0, "AMETHYST_SHARD", 3),
    VOLCANIC_BASS("volcanic_bass", "SALMON", "&cVulkaninis ešerys", "&7Panaudojus: &cAtsparumas ugniai I &745 sek.", 2.0D, 55L, 100L, "Labai reta", "FIRE_RESISTANCE", 900, null, 0),
    PEARLFIN("pearlfin", "TROPICAL_FISH", "&fPerlinis pelekas", "&7Išmainyk į &f1 nautilo kriauklę&7.", 1.5D, 65L, 125L, "Labai reta", null, 0, "NAUTILUS_SHELL", 1),
    FROST_PIKE("frost_pike", "COD", "&bŠalčio lydeka", "&7Panaudojus: &bRegeneracija I &715 sek.", 1.0D, 75L, 150L, "Epinė", "REGENERATION", 300, null, 0),
    SUNKEN_KOI("sunken_koi", "TROPICAL_FISH", "&6Nuskendęs koi", "&7Išmainyk į &62 aukso luitus&7.", 0.5D, 100L, 225L, "Legendinė", null, 0, "GOLD_INGOT", 2),
    ABYSSAL_FISH("abyssal_fish", "PUFFERFISH", "&5Bedugnės žuvis", "&7Panaudojus: &5Jėga I &730 sek.", 0.25D, 150L, 350L, "Mistinė", "INCREASE_DAMAGE", 600, null, 0),
    RIVER_TROUT("river_trout", "COD", "&aUpės upėtakis", "&7Išmainyk į &f8 geležies grynuolius&7.", 10.0D, 10L, 15L, "Paprasta", null, 0, "IRON_NUGGET", 8),
    MOSSY_CATFISH("mossy_catfish", "SALMON", "&2Samaninis šamas", "&7Panaudojus: &aSėkmė I &720 sek.", 7.5D, 18L, 30L, "Neįprasta", "LUCK", 400, null, 0),
    SILVER_BREAM("silver_bream", "COD", "&7Sidabrinis karšis", "&7Išmainyk į &71 geležies luitą&7.", 6.5D, 22L, 35L, "Neįprasta", null, 0, "IRON_INGOT", 1),
    GLOW_GUPPY("glow_guppy", "TROPICAL_FISH", "&eŠvytinti gupija", "&7Panaudojus: &eŠvytėjimas &730 sek.", 5.5D, 26L, 40L, "Neįprasta", "GLOWING", 600, null, 0),
    MANGROVE_SNAPPER("mangrove_snapper", "TROPICAL_FISH", "&6Mangrovių snapperis", "&7Išmainyk į &64 molio kamuoliukus&7.", 5.0D, 30L, 45L, "Neįprasta", null, 0, "CLAY_BALL", 4),
    INKFIN("inkfin", "COD", "&8Rašalinis pelekas", "&7Išmainyk į &81 rašalo maišelį&7.", 4.5D, 34L, 55L, "Reta", null, 0, "INK_SAC", 1),
    LILY_KOI("lily_koi", "TROPICAL_FISH", "&dLelijų koi", "&7Panaudojus: &dLėtas kritimas I &725 sek.", 4.0D, 38L, 60L, "Reta", "SLOW_FALLING", 500, null, 0),
    DEEP_COD("deep_cod", "COD", "&1Gelmių menkė", "&7Panaudojus: &bVandens kvėpavimas I &760 sek.", 3.5D, 42L, 65L, "Reta", "WATER_BREATHING", 1200, null, 0),
    SUNSPOT_DACE("sunspot_dace", "TROPICAL_FISH", "&eSaulėtoji aukšlė", "&7Išmainyk į &e12 aukso grynuolių&7.", 3.0D, 46L, 70L, "Reta", null, 0, "GOLD_NUGGET", 12),
    THUNDERFIN("thunderfin", "SALMON", "&9Griausmapelkis", "&7Panaudojus: &eGreitis II &715 sek.", 2.5D, 55L, 85L, "Labai reta", "SPEED", 300, null, 0),
    AMETHYST_MINNOW("amethyst_minnow", "TROPICAL_FISH", "&5Ametistinė rainė", "&7Išmainyk į &53 ametisto skeveldras&7.", 2.0D, 62L, 100L, "Labai reta", null, 0, "AMETHYST_SHARD", 3),
    MIRE_EEL("mire_eel", "PUFFERFISH", "&2Pelkės ungurys", "&7Panaudojus: &aSkubėjimas I &730 sek.", 1.8D, 68L, 110L, "Labai reta", "FAST_DIGGING", 600, null, 0),
    OBSIDIAN_CARP("obsidian_carp", "SALMON", "&8Obsidianinis karpis", "&7Išmainyk į &81 obsidianą&7.", 1.5D, 75L, 125L, "Labai reta", null, 0, "OBSIDIAN", 1),
    STARLIGHT_TETRA("starlight_tetra", "TROPICAL_FISH", "&bŽvaigždžių tetra", "&7Panaudojus: &bNaktinis matymas I &790 sek.", 1.2D, 85L, 145L, "Epinė", "NIGHT_VISION", 1800, null, 0),
    PRISMATIC_RAY("prismatic_ray", "TROPICAL_FISH", "&dPrizminė raja", "&7Išmainyk į &d2 prizmarino kristalus&7.", 1.0D, 95L, 165L, "Epinė", null, 0, "PRISMARINE_CRYSTALS", 2),
    LAVA_LOACH("lava_loach", "SALMON", "&cLavinis vijūnas", "&7Panaudojus: &cAtsparumas ugniai I &790 sek.", 0.8D, 110L, 190L, "Epinė", "FIRE_RESISTANCE", 1800, null, 0),
    ANCIENT_STURGEON("ancient_sturgeon", "COD", "&6Senovinis eršketas", "&7Išmainyk į &62 aukso luitus&7.", 0.6D, 130L, 230L, "Legendinė", null, 0, "GOLD_INGOT", 2),
    FROSTFIN_TUNA("frostfin_tuna", "COD", "&bŠalnapelekis tunas", "&7Panaudojus: &bRegeneracija I &725 sek.", 0.45D, 155L, 275L, "Legendinė", "REGENERATION", 500, null, 0),
    VOID_ANGLER("void_angler", "PUFFERFISH", "&5Tuštumos meškeržuvė", "&7Išmainyk į &51 enderio perlą&7.", 0.3D, 185L, 325L, "Mistinė", null, 0, "ENDER_PEARL", 1),
    CELESTIAL_KOI("celestial_koi", "TROPICAL_FISH", "&fDangiškasis koi", "&7Panaudojus: &fAbsorbcija I &730 sek.", 0.15D, 240L, 450L, "Mistinė", "ABSORPTION", 600, null, 0);

    private final String id;
    private final String material;
    private final String displayName;
    private final String description;
    private final double chance;
    private final long xp;
    private final long discoveryXp;
    private final String rarity;
    private final String effect;
    private final int effectDuration;
    private final String rewardMaterial;
    private final int rewardAmount;
    private final String specialUse;
    private final int specialAmount;

    CustomFish(String id, String material, String displayName, String description, double chance, long xp, long discoveryXp, String rarity, String effect, int effectDuration, String rewardMaterial, int rewardAmount) {
        this(id, material, displayName, description, chance, xp, discoveryXp, rarity, effect, effectDuration, rewardMaterial, rewardAmount, (String) null, 0);
    }

    CustomFish(String id, String material, String displayName, String description, double chance, long xp, long discoveryXp, String rarity, String effect, int effectDuration, String rewardMaterial, int rewardAmount, String specialUse, int specialAmount) {
        this.id = id;
        this.material = material;
        this.displayName = displayName;
        this.description = description;
        this.chance = chance;
        this.xp = xp;
        this.discoveryXp = discoveryXp;
        this.rarity = rarity;
        this.effect = effect;
        this.effectDuration = effectDuration;
        this.rewardMaterial = rewardMaterial;
        this.rewardAmount = rewardAmount;
        this.specialUse = specialUse;
        this.specialAmount = specialAmount;
    }

    public String id() {
        return id;
    }

    public String material() {
        return material;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }

    public double chance() {
        return chance;
    }

    public long xp() {
        return xp;
    }

    public long discoveryXp() {
        return discoveryXp;
    }

    public String rarity() {
        return rarity;
    }

    public ItemStack create(ProfessionPlugin plugin) {
        ItemStack item = XMaterial.matchXMaterial(material).map(XMaterial::parseItem).orElse(null);
        if (item == null) return null;
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(plugin.getMessageUtil().format(displayName));
        meta.setLore(List.of(
                plugin.getMessageUtil().format(description),
                plugin.getMessageUtil().format("&7Retumas: &f" + rarity),
                plugin.getMessageUtil().format("&7Vertė: &a" + xp + " Žvejo XP")
        ));
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "custom_fish"), PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    public boolean use(ProfessionPlugin plugin, org.bukkit.entity.Player player) {
        if (effect != null) {
            XPotion.matchXPotion(effect)
                    .map(potion -> potion.buildPotionEffect(effectDuration, 0))
                    .ifPresent(player::addPotionEffect);
        }
        if (rewardMaterial != null) {
            ItemStack reward = XMaterial.matchXMaterial(rewardMaterial).map(XMaterial::parseItem).orElse(null);
            if (reward == null) return false;
            reward.setAmount(rewardAmount);
            player.getInventory().addItem(reward).values()
                    .forEach(overflow -> player.getWorld().dropItemNaturally(player.getLocation(), overflow));
        }
        if (specialUse != null) plugin.getFishingMinigameManager().activateSpecialUse(player, specialUse, specialAmount);
        return true;
    }

    public static Optional<CustomFish> from(ItemStack item, ProfessionPlugin plugin) {
        if (item == null || !item.hasItemMeta()) return Optional.empty();
        String id = item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(plugin, "custom_fish"), PersistentDataType.STRING);
        if (id == null) return Optional.empty();
        for (CustomFish fish : values()) {
            if (fish.id.equals(id)) return Optional.of(fish);
        }
        return Optional.empty();
    }
}