package com.server.professions.disease;

import com.cryptomorin.xseries.XMaterial;
import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.PlayerProfessionProfile;
import com.server.professions.profession.ProfessionType;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RequiredArgsConstructor
public class MedicineManager implements Listener {
    private final ProfessionPlugin plugin;

    public void registerRecipes() {
        for (DiseaseType disease : DiseaseType.values()) {
            NamespacedKey key = recipeKey(disease);
            Bukkit.removeRecipe(key);
            ShapelessRecipe recipe = new ShapelessRecipe(key, createMedicine(disease));
            for (String ingredient : ingredients(disease)) {
                XMaterial.matchXMaterial(materialName(ingredient)).map(XMaterial::parseMaterial).ifPresent(recipe::addIngredient);
            }
            Bukkit.addRecipe(recipe);
        }
    }

    public ItemStack createMedicine(DiseaseType disease) {
        ItemStack item = XMaterial.matchXMaterial(medicineMaterial(disease)).map(XMaterial::parseItem).orElseThrow();
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(plugin.getMessageUtil().format("&a" + disease.getMedicineName()));
        meta.setLore(List.of(
                plugin.getMessageUtil().format("&7Gydo: &f" + disease.getDisplayName()),
                plugin.getMessageUtil().format("&7Reikia dozių: &f" + disease.getRequiredDoses()),
                plugin.getMessageUtil().format("&eIšgerk, kai sergi šia liga.")
        ));
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "medicine"), PersistentDataType.STRING, disease.name());
        item.setItemMeta(meta);
        return item;
    }

    public Optional<DiseaseType> medicineType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return Optional.empty();
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(plugin, "medicine"), PersistentDataType.STRING);
        if (id == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(DiseaseType.valueOf(id));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    public List<String> ingredients(DiseaseType disease) {
        return switch (disease) {
            case COLD -> List.of("WATER_BOTTLE", "SWEET_BERRIES", "BROWN_MUSHROOM");
            case MIGRAINE -> List.of("POPPY", "SUGAR", "COCOA_BEANS");
            case FOOD_POISONING -> List.of("BOWL", "BROWN_MUSHROOM", "APPLE");
            case ALLERGY -> List.of("DANDELION", "SUGAR", "WHEAT");
            case COUGH -> List.of("WATER_BOTTLE", "BROWN_MUSHROOM", "SWEET_BERRIES");
            case FATIGUE -> List.of("CARROT", "APPLE", "SUGAR");
            case SUNSTROKE -> List.of("WATER_BOTTLE", "MELON_SLICE", "SNOWBALL");
        };
    }

    public String recipeText(DiseaseType disease) {
        return ingredients(disease).stream().map(this::displayIngredient).reduce((first, second) -> first + " &7+ &f" + second).orElse("");
    }

    public ItemStack createIngredientDisplay(String ingredient) {
        ItemStack item = XMaterial.matchXMaterial(materialName(ingredient))
                .map(XMaterial::parseItem)
                .orElseGet(() -> XMaterial.matchXMaterial("STONE").map(XMaterial::parseItem).orElseThrow());
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(plugin.getMessageUtil().format("&f" + displayIngredient(ingredient)));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void craftMedicine(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof org.bukkit.entity.Player player) || medicineType(event.getRecipe().getResult()).isEmpty()) {
            return;
        }
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(player.getUniqueId());
        if (profile == null || !profile.getSelectedProfessions().contains(ProfessionType.BAKER)) {
            event.setCancelled(true);
            plugin.getMessageUtil().message(player, "profession-required", Map.of(
                    "profession", plugin.getMessageUtil().professionName(ProfessionType.BAKER)
            ));
        }
    }

    @EventHandler
    public void consumeMedicine(PlayerItemConsumeEvent event) {
        DiseaseType disease = medicineType(event.getItem()).orElse(null);
        if (disease == null) {
            return;
        }

        if (!applyMedicine(event.getPlayer(), disease)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void healPlayer(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player patient)) {
            return;
        }
        Player healer = event.getPlayer();
        DiseaseType disease = medicineType(heldItem(healer, event.getHand())).orElse(null);
        if (disease == null) {
            return;
        }
        PlayerProfessionProfile healerProfile = plugin.getProfessionManager().getProfile(healer.getUniqueId());
        if (healerProfile == null || !healerProfile.getSelectedProfessions().contains(ProfessionType.BAKER)) {
            event.setCancelled(true);
            plugin.getMessageUtil().message(healer, "profession-required", Map.of(
                    "profession", plugin.getMessageUtil().professionName(ProfessionType.BAKER)
            ));
            return;
        }
        event.setCancelled(true);
        if (!applyMedicine(patient, disease)) {
            return;
        }
        consumeHeldItem(healer, event.getHand());
        plugin.getMessageUtil().message(healer, "medicine-given", Map.of("player", patient.getName(), "disease", disease.getDisplayName()));
    }

    private boolean applyMedicine(Player patient, DiseaseType disease) {
        PlayerProfessionProfile profile = plugin.getProfessionManager().getProfile(patient.getUniqueId());
        if (profile == null || !profile.getDiseases().hasDisease(disease)) {
            plugin.getMessageUtil().message(patient, "medicine-not-needed", Map.of("disease", disease.getDisplayName()));
            return false;
        }
        int doses = profile.getDiseases().applyDose(disease);
        if (doses >= disease.getRequiredDoses()) {
            profile.getDiseases().cure(disease);
            plugin.getDiseaseManager().reduceDiseaseEffect(patient, disease);
            plugin.getMessageUtil().message(patient, "disease-cured", Map.of("disease", disease.getDisplayName()));
            return true;
        }
        plugin.getMessageUtil().message(patient, "medicine-dose", Map.of(
                "disease", disease.getDisplayName(),
                "current", String.valueOf(doses),
                "required", String.valueOf(disease.getRequiredDoses())
        ));
        return true;
    }

    private ItemStack heldItem(Player player, EquipmentSlot hand) {
        return hand == EquipmentSlot.HAND ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand();
    }

    private void consumeHeldItem(Player player, EquipmentSlot hand) {
        ItemStack held = heldItem(player, hand);
        held.setAmount(held.getAmount() - 1);
        if (hand == EquipmentSlot.HAND) {
            player.getInventory().setItemInMainHand(held);
        } else {
            player.getInventory().setItemInOffHand(held);
        }
    }

    private NamespacedKey recipeKey(DiseaseType disease) {
        return new NamespacedKey(plugin, "medicine_" + disease.name().toLowerCase());
    }

    private String displayIngredient(String ingredient) {
        return switch (ingredient) {
            case "WATER_BOTTLE" -> "Vandens buteliukas";
            case "SWEET_BERRIES" -> "Saldžios uogos";
            case "BROWN_MUSHROOM" -> "Rudas grybas";
            case "MELON_SLICE" -> "Meliono riekė";
            case "SNOWBALL" -> "Sniego gniūžtė";
            case "POPPY" -> "Aguona";
            case "DANDELION" -> "Kiaulpienė";
            case "LILY_PAD" -> "Vandens lelija";
            case "FERMENTED_SPIDER_EYE" -> "Fermentuota voro akis";
            case "CHARCOAL" -> "Medžio anglis";
            case "APPLE" -> "Obuolys";
            case "SUGAR" -> "Cukrus";
            case "COCOA_BEANS" -> "Kakavos pupelės";
            case "BOWL" -> "Dubuo";
            case "WHEAT" -> "Kviečiai";
            case "CARROT" -> "Morka";
            default -> ingredient;
        };
    }

    private String medicineMaterial(DiseaseType disease) {
        return "POTION";
    }

    private String materialName(String ingredient) {
        return ingredient.equals("WATER_BOTTLE") ? "POTION" : ingredient;
    }
}