package com.server.professions.ability;

import com.server.professions.ProfessionPlugin;
import com.server.professions.profession.ProfessionType;
import com.server.professions.xp.XPSource;
import org.bukkit.configuration.ConfigurationSection;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

public final class ProfessionProgression {
    private ProfessionProgression() { }

    public static void install(ProfessionPlugin plugin) {
        boolean fishingProgressionChanged = false;
        ConfigurationSection fishingAbilities = plugin.getConfig().getConfigurationSection("abilities.fisherman");
        if (fishingAbilities != null) {
            for (String key : fishingAbilities.getKeys(false)) {
                ConfigurationSection ability = fishingAbilities.getConfigurationSection(key);
                if (ability == null) continue;
                if (ability.getString("type", "").equals("ACTION_UNLOCK")
                        && ability.getStringList("sources").contains(XPSource.FISH.name())
                        && ability.getStringList("subjects").equals(List.of("Paprasta", "Neįprasta"))) {
                    ability.set("subjects", List.of("Neįprasta"));
                    ability.set("description", List.of("&7Gali pagauti neįprastas unikalias žuvis; paprastos prieinamos nuo 1 lygio."));
                    fishingProgressionChanged = true;
                }
                if (!ability.getString("type", "").equals("FISH_EASE")) continue;
                List<String> description = ability.getStringList("description");
                if (description.size() != 1) continue;
                String updated = switch (description.getFirst()) {
                    case "&7Žvejybos minižaidime reikia vienu patraukimu mažiau." -> "&7Žvejybos minižaidimo žalia zona platesnė 1 langeliu, išlaikymo trukmė trumpesnė 0,4 sek.";
                    case "&7Minižaidime reikia dviem patraukimais mažiau, bent vieno." -> "&7Žvejybos minižaidimo žalia zona platesnė 2 langeliais, išlaikymo trukmė trumpesnė 0,8 sek.";
                    default -> null;
                };
                if (updated == null) continue;
                ability.set("description", List.of(updated));
                fishingProgressionChanged = true;
            }
        }
        List<String> fishingDescription = plugin.getConfig().getStringList("professions.fisherman.description");
        if (fishingDescription.contains("&7Unikalios žuvys nuo 10 lygio; jų retumas auga su lygiu.")) {
            fishingDescription.replaceAll(line -> line.equals("&7Unikalios žuvys nuo 10 lygio; jų retumas auga su lygiu.")
                    ? "&7Paprastos unikalios žuvys nuo 1 lygio, neįprastos nuo 10; retesnės vėliau." : line);
            plugin.getConfig().set("professions.fisherman.description", fishingDescription);
            fishingProgressionChanged = true;
        }
        if (fishingProgressionChanged) plugin.saveConfig();
        if (plugin.getConfig().getInt("progression-version", 0) >= 2) {
            rebalanceWorkXP(plugin);
            updateMerchantProgression(plugin);
            return;
        }
        try {
            plugin.getConfig().save(new File(plugin.getDataFolder(), "config-before-progression.yml"));
        } catch (IOException exception) {
            throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš lygių atnaujinimą", exception);
        }
        plugin.getConfig().set("abilities", null);
        ProfessionType p = ProfessionType.FARMER;
        unlock(plugin, p, 5, "Morkų lysvė", XPSource.HARVEST_CROP, "CARROTS,CARROT", "Gali sodinti ir rinkti morkas.");
        unlock(plugin, p, 10, "Bulvių ūkis", XPSource.HARVEST_CROP, "POTATOES,POTATO", "Gali sodinti ir rinkti bulves.");
        unlock(plugin, p, 15, "Burokėlių lysvė", XPSource.HARVEST_CROP, "BEETROOTS,BEETROOT_SEEDS", "Gali sodinti ir rinkti burokėlius.");
        effect(plugin, p, 20, "Derliaus sėkmė I", "BONUS_DROP_CHANCE", 5, "5% tikimybė gauti papildomą derliaus kopiją.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 25, "Cukraus plantacija", XPSource.HARVEST_CROP, "SUGAR_CANE", "Gali sodinti ir rinkti cukranendres.");
        effect(plugin, p, 30, "Sėjėjo ranka I", "AUTO_REPLANT_CHANCE", 20, "20% tikimybė atsodinti pasėlį sunaudojant sėklą.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 35, "Moliūgų laukas", XPSource.HARVEST_CROP, "PUMPKIN,PUMPKIN_STEM,ATTACHED_PUMPKIN_STEM,PUMPKIN_SEEDS", "Gali sodinti ir rinkti moliūgus.");
        effect(plugin, p, 40, "Ūkio išmintis I", "XP_MULTIPLIER", 10, "+10% profesijos veiksmų XP.", XPSource.HARVEST_CROP, XPSource.BREED_ENTITY);
        unlock(plugin, p, 45, "Melionų plantacija", XPSource.HARVEST_CROP, "MELON,MELON_STEM,ATTACHED_MELON_STEM,MELON_SEEDS", "Gali sodinti ir rinkti melionus.");
        effect(plugin, p, 50, "Derliaus sėkmė II", "BONUS_DROP_CHANCE", 10, "Papildomo derliaus tikimybė padidėja iki 10%.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 55, "Kakavos sodas", XPSource.HARVEST_CROP, "COCOA,COCOA_BEANS", "Gali sodinti ir rinkti kakavą.");
        effect(plugin, p, 60, "Sėjėjo ranka II", "AUTO_REPLANT_CHANCE", 40, "40% tikimybė atsodinti pasėlį sunaudojant sėklą.", XPSource.HARVEST_CROP);
        unlock(plugin, p, 65, "Nether sodas", XPSource.HARVEST_CROP, "NETHER_WART", "Gali sodinti ir rinkti Nether karpas.");
        effect(plugin, p, 70, "Dvigubas derlius", "DOUBLE_DROP_CHANCE", 8, "Atskira 8% tikimybė gauti dar vieną derliaus kopiją.", XPSource.HARVEST_CROP);
        effect(plugin, p, 75, "Ūkio išmintis II", "XP_MULTIPLIER", 20, "+20% derliaus ir gyvulių veisimo XP.", XPSource.HARVEST_CROP, XPSource.BREED_ENTITY);
        effect(plugin, p, 80, "Žaliasis prisilietimas", "CROP_GROW_CHANCE", 30, "30% tikimybė atsodinti pasėlį su vienu augimo etapu.", XPSource.HARVEST_CROP);
        effect(plugin, p, 85, "Derliaus sėkmė III", "BONUS_DROP_CHANCE", 15, "Papildomo derliaus tikimybė padidėja iki 15%.", XPSource.HARVEST_CROP);
        effect(plugin, p, 90, "Sėjėjo ranka III", "AUTO_REPLANT_CHANCE", 75, "75% tikimybė atsodinti pasėlį sunaudojant sėklą.", XPSource.HARVEST_CROP);
        effect(plugin, p, 95, "Trigubas derlius", "TRIPLE_DROP_CHANCE", 5, "5% tikimybė gauti dvi papildomas derliaus kopijas.", XPSource.HARVEST_CROP);
        effect(plugin, p, 100, "Žemvaldžio meistrystė", "AUTO_REPLANT_CHANCE", 100, "Visada atsodini tinkamą pasėlį, jei inventoriuje turi sėklą.", XPSource.HARVEST_CROP);

        p = ProfessionType.BLACKSMITH;
        unlock(plugin, p, 5, "Vario gyslos", XPSource.MINE_ORE, "COPPER_ORE,DEEPSLATE_COPPER_ORE", "Atrakinamas vario rūdos kasimas su XP.");
        unlock(plugin, p, 10, "Geležies gyslos", XPSource.MINE_ORE, "IRON_ORE,DEEPSLATE_IRON_ORE", "Atrakinamas geležies rūdos kasimas su XP.");
        unlock(plugin, p, 15, "Geležies kalvė", XPSource.CRAFT_ITEM, "IRON", "Gali gaminti geležinius įrankius, šarvus ir skydus.");
        effect(plugin, p, 20, "Taupus įrankis I", "DURABILITY_SAVE", 5, "5% tikimybė neprarasti daikto patvarumo.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 25, "Aukso gyslos", XPSource.MINE_ORE, "GOLD_ORE,DEEPSLATE_GOLD_ORE,NETHER_GOLD_ORE", "Atrakinamas aukso rūdos kasimas su XP.");
        unlock(plugin, p, 30, "Auksakalystė", XPSource.CRAFT_ITEM, "GOLDEN", "Gali gaminti auksinius įrankius ir šarvus.");
        unlock(plugin, p, 35, "Lazurito gyslos", XPSource.MINE_ORE, "LAPIS_ORE,DEEPSLATE_LAPIS_ORE", "Atrakinamas lazurito rūdos kasimas su XP.");
        effect(plugin, p, 40, "Rūdos sėkmė I", "BONUS_DROP_CHANCE", 8, "8% tikimybė gauti papildomą rūdos laimikį.", XPSource.MINE_ORE);
        unlock(plugin, p, 45, "Raudonųjų dulkių gyslos", XPSource.MINE_ORE, "REDSTONE_ORE,DEEPSLATE_REDSTONE_ORE", "Atrakinamas redstone rūdos kasimas su XP.");
        effect(plugin, p, 50, "Kalvio išmintis I", "XP_MULTIPLIER", 15, "+15% kasimo ir lydymo XP.", XPSource.MINE_ORE, XPSource.SMELT_ITEM);
        unlock(plugin, p, 55, "Deimantų gyslos", XPSource.MINE_ORE, "DIAMOND_ORE,DEEPSLATE_DIAMOND_ORE", "Atrakinamas deimantų rūdos kasimas su XP.");
        unlock(plugin, p, 60, "Deimantinė kalvė", XPSource.CRAFT_ITEM, "DIAMOND", "Gali gaminti deimantinius įrankius ir šarvus.");
        unlock(plugin, p, 65, "Smaragdų gyslos", XPSource.MINE_ORE, "EMERALD_ORE,DEEPSLATE_EMERALD_ORE", "Atrakinamas smaragdų rūdos kasimas su XP.");
        effect(plugin, p, 70, "Taupus įrankis II", "DURABILITY_SAVE", 15, "Patvarumo išsaugojimo tikimybė padidėja iki 15%.", XPSource.CRAFT_ITEM);
        effect(plugin, p, 75, "Lydymo sėkmė", "BONUS_DROP_CHANCE", 15, "15% tikimybė gauti papildomą luitą iš krosnies.", XPSource.SMELT_ITEM);
        unlock(plugin, p, 80, "Senovinės liekanos", XPSource.MINE_ORE, "ANCIENT_DEBRIS", "Atrakinamas senovinių liekanų kasimas su XP.");
        effect(plugin, p, 85, "Rūdos sėkmė II", "BONUS_DROP_CHANCE", 18, "Papildomo rūdos laimikio tikimybė: 18%.", XPSource.MINE_ORE);
        effect(plugin, p, 90, "Dviguba gysla", "DOUBLE_DROP_CHANCE", 10, "Atskira 10% tikimybė gauti dar vieną rūdos laimikį.", XPSource.MINE_ORE);
        effect(plugin, p, 95, "Taupus įrankis III", "DURABILITY_SAVE", 25, "Patvarumo išsaugojimo tikimybė padidėja iki 25%.", XPSource.CRAFT_ITEM);
        effect(plugin, p, 100, "Runakalio meistrystė", "DURABILITY_SAVE", 35, "Patvarumo išsaugojimo tikimybė padidėja iki 35%.", XPSource.CRAFT_ITEM);

        p = ProfessionType.ENCHANTER;
        effect(plugin, p, 5, "Arkaninės žinios I", "XP_MULTIPLIER", 5, "+5% užbūrimo, alchemijos ir ritualų XP.", XPSource.ENCHANT_ITEM, XPSource.BREW_POTION);
        unlock(plugin, p, 10, "Alchemijos pradžia", XPSource.BREW_POTION, "POTION", "Gali virti paprastus eliksyrus.");
        effect(plugin, p, 15, "Taupūs burtai I", "ENCHANT_COST_REDUCTION", 5, "Užbūrimo stalo reikalaujamas XP lygis sumažėja 5%.", XPSource.ENCHANT_ITEM);
        unlock(plugin, p, 20, "Runų ritualai", XPSource.ENCHANT_ITEM, "RITUAL", "Prie pulto (lectern) gali pradėti runų minižaidimą.");
        effect(plugin, p, 25, "Magiškas skydas I", "MAGIC_REDUCTION", 10, "Gauni 10% mažiau magijos ir nuodų žalos.", XPSource.ENCHANT_ITEM);
        unlock(plugin, p, 30, "Metamoji alchemija", XPSource.BREW_POTION, "SPLASH_POTION", "Gali virti sprogstamuosius eliksyrus.");
        effect(plugin, p, 35, "Alchemiko sėkmė I", "BONUS_DROP_CHANCE", 5, "5% tikimybė gauti papildomą išvirtą eliksyrą.", XPSource.BREW_POTION);
        effect(plugin, p, 40, "Arkaninės žinios II", "XP_MULTIPLIER", 10, "+10% užbūrimo, alchemijos ir ritualų XP.", XPSource.ENCHANT_ITEM, XPSource.BREW_POTION);
        effect(plugin, p, 45, "Taupūs burtai II", "ENCHANT_COST_REDUCTION", 10, "Užbūrimo stalo reikalaujamas XP lygis sumažėja 10%.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 50, "Magiškas skydas II", "MAGIC_REDUCTION", 20, "Gauni 20% mažiau magijos ir nuodų žalos.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 55, "Alchemiko sėkmė II", "BONUS_DROP_CHANCE", 10, "Papildomo eliksyro tikimybė: 10%.", XPSource.BREW_POTION);
        unlock(plugin, p, 60, "Ilgalaikė alchemija", XPSource.BREW_POTION, "LINGERING_POTION", "Gali virti ilgai išliekančius eliksyrus.");
        effect(plugin, p, 65, "Arkaninės žinios III", "XP_MULTIPLIER", 20, "+20% užbūrimo, alchemijos ir ritualų XP.", XPSource.ENCHANT_ITEM, XPSource.BREW_POTION);
        effect(plugin, p, 70, "Taupūs burtai III", "ENCHANT_COST_REDUCTION", 15, "Užbūrimo stalo reikalaujamas XP lygis sumažėja 15%.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 75, "Magiškas skydas III", "MAGIC_REDUCTION", 30, "Gauni 30% mažiau magijos ir nuodų žalos.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 80, "Alchemiko sėkmė III", "BONUS_DROP_CHANCE", 15, "Papildomo eliksyro tikimybė: 15%.", XPSource.BREW_POTION);
        effect(plugin, p, 85, "Arkaninės žinios IV", "XP_MULTIPLIER", 25, "+25% užbūrimo, alchemijos ir ritualų XP.", XPSource.ENCHANT_ITEM, XPSource.BREW_POTION);
        effect(plugin, p, 90, "Taupūs burtai IV", "ENCHANT_COST_REDUCTION", 20, "Užbūrimo stalo reikalaujamas XP lygis sumažėja 20%.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 95, "Magiškas skydas IV", "MAGIC_REDUCTION", 40, "Gauni 40% mažiau magijos ir nuodų žalos.", XPSource.ENCHANT_ITEM);
        effect(plugin, p, 100, "Orakulo laboratorija", "BONUS_DROP_CHANCE", 25, "Papildomo išvirto eliksyro tikimybė: 25%.", XPSource.BREW_POTION);

        p = ProfessionType.BAKER;
        unlock(plugin, p, 5, "Sausainių receptas", XPSource.CRAFT_ITEM, "COOKIE", "Gali gaminti sausainius.");
        unlock(plugin, p, 10, "Moliūgų pyragas", XPSource.CRAFT_ITEM, "PUMPKIN_PIE", "Gali gaminti moliūgų pyragus.");
        effect(plugin, p, 15, "Virtuvės sėkmė I", "BONUS_DROP_CHANCE", 5, "5% tikimybė gauti papildomą pagamintą ar iškeptą maistą.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        unlock(plugin, p, 20, "Šventinis tortas", XPSource.CRAFT_ITEM, "CAKE", "Gali gaminti tortus.");
        effect(plugin, p, 25, "Sotus patiekalas I", "MEAL_SATURATION", 1, "Suvalgęs maistą atgauni papildomą 1 sotumo tašką.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 30, "Burokėlių sriuba", XPSource.CRAFT_ITEM, "BEETROOT_SOUP", "Gali gaminti burokėlių sriubą.");
        effect(plugin, p, 35, "Gydantis kąsnis I", "MEAL_HEAL", 1, "Suvalgęs maistą atgauni papildomą pusę širdelės.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 40, "Triušienos troškinys", XPSource.CRAFT_ITEM, "RABBIT_STEW", "Gali gaminti triušienos troškinį.");
        effect(plugin, p, 45, "Virtuvės išmintis I", "XP_MULTIPLIER", 10, "+10% maisto gaminimo ir kepimo XP.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        unlock(plugin, p, 50, "Auksinės morkos", XPSource.CRAFT_ITEM, "GOLDEN_CARROT", "Gali gaminti auksines morkas.");
        effect(plugin, p, 55, "Virtuvės sėkmė II", "BONUS_DROP_CHANCE", 10, "Papildomo pagaminto ar iškepto maisto tikimybė: 10%.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        unlock(plugin, p, 60, "Auksiniai obuoliai", XPSource.CRAFT_ITEM, "GOLDEN_APPLE", "Gali gaminti auksinius obuolius.");
        effect(plugin, p, 65, "Sotus patiekalas II", "MEAL_SATURATION", 2, "Suvalgęs maistą atgauni papildomus 2 sotumo taškus.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 70, "Žvilgantys melionai", XPSource.CRAFT_ITEM, "GLISTERING_MELON_SLICE", "Gali gaminti žvilgančius melionų griežinėlius.");
        effect(plugin, p, 75, "Gydantis kąsnis II", "MEAL_HEAL", 2, "Suvalgęs maistą atgauni papildomą širdelę.", XPSource.CRAFT_ITEM);
        unlock(plugin, p, 80, "Paslaptingas troškinys", XPSource.CRAFT_ITEM, "SUSPICIOUS_STEW", "Gali gaminti paslaptingą troškinį.");
        effect(plugin, p, 85, "Virtuvės išmintis II", "XP_MULTIPLIER", 25, "+25% maisto gaminimo ir kepimo XP.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        effect(plugin, p, 90, "Virtuvės sėkmė III", "BONUS_DROP_CHANCE", 20, "Papildomo maisto tikimybė: 20%.", XPSource.CRAFT_ITEM, XPSource.SMELT_ITEM);
        effect(plugin, p, 95, "Sotus patiekalas III", "MEAL_SATURATION", 4, "Suvalgęs maistą atgauni papildomus 4 sotumo taškus.", XPSource.CRAFT_ITEM);
        effect(plugin, p, 100, "Gyduonio puota", "MEAL_HEAL", 4, "Suvalgęs maistą atgauni papildomas 2 širdeles.", XPSource.CRAFT_ITEM);

        p = ProfessionType.MERCHANT;
        effect(plugin, p, 5, "Derybų žinios I", "XP_MULTIPLIER", 5, "+5% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 10, "Sėkmingas sandoris I", "BONUS_DROP_CHANCE", 3, "3% tikimybė gauti papildomą nupirktą prekę.", XPSource.TRADE);
        unlock(plugin, p, 15, "Knygų prekyba", XPSource.TRADE, "BOOK,BOOKSHELF", "Gali pirkti knygas ir knygų lentynas iš kaimiečių.");
        effect(plugin, p, 20, "Prekybininko poilsis I", "TRADE_HEAL", 1, "Po sėkmingos prekybos atgauni pusę širdelės.", XPSource.TRADE);
        effect(plugin, p, 25, "Derybų žinios II", "XP_MULTIPLIER", 10, "+10% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 30, "Sėkmingas sandoris II", "BONUS_DROP_CHANCE", 5, "Papildomos nupirktos prekės tikimybė: 5%.", XPSource.TRADE);
        unlock(plugin, p, 35, "Magijos prekių prekyba", XPSource.TRADE, "REDSTONE,LAPIS_LAZULI", "Gali pirkti redstone ir lazuritą iš kaimiečių.");
        effect(plugin, p, 40, "Prekybininko poilsis II", "TRADE_HEAL", 2, "Po sėkmingos prekybos atgauni širdelę.", XPSource.TRADE);
        effect(plugin, p, 45, "Derybų žinios III", "XP_MULTIPLIER", 15, "+15% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 50, "Sėkmingas sandoris III", "BONUS_DROP_CHANCE", 8, "Papildomos nupirktos prekės tikimybė: 8%.", XPSource.TRADE);
        unlock(plugin, p, 55, "Keliautojų prekyba", XPSource.TRADE, "ENDER_PEARL,GLOWSTONE", "Gali pirkti enderio perlus ir švytakmenį iš kaimiečių.");
        effect(plugin, p, 60, "Prekybininko poilsis III", "TRADE_HEAL", 3, "Po sėkmingos prekybos atgauni pusantros širdelės.", XPSource.TRADE);
        effect(plugin, p, 65, "Derybų žinios IV", "XP_MULTIPLIER", 20, "+20% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 70, "Sėkmingas sandoris IV", "BONUS_DROP_CHANCE", 10, "Papildomos nupirktos prekės tikimybė: 10%.", XPSource.TRADE);
        effect(plugin, p, 75, "Patyrusio pirklio įžvalga", "XP_MULTIPLIER", 22, "Sėkmingos prekybos profesijos XP priedas padidėja nuo 20% iki 22%.", XPSource.TRADE);
        effect(plugin, p, 80, "Prekybininko poilsis IV", "TRADE_HEAL", 4, "Po sėkmingos prekybos atgauni 2 širdeles.", XPSource.TRADE);
        effect(plugin, p, 85, "Derybų žinios V", "XP_MULTIPLIER", 25, "+25% sėkmingos prekybos XP.", XPSource.TRADE);
        effect(plugin, p, 90, "Sėkmingas sandoris V", "BONUS_DROP_CHANCE", 15, "Papildomos nupirktos prekės tikimybė: 15%.", XPSource.TRADE);
        effect(plugin, p, 95, "Prekybininko poilsis V", "TRADE_HEAL", 5, "Po sėkmingos prekybos atgauni pustrečios širdelės.", XPSource.TRADE);
        effect(plugin, p, 100, "Magnato meistrystė", "BONUS_DROP_CHANCE", 20, "Papildomos nupirktos prekės tikimybė: 20%.", XPSource.TRADE);

        p = ProfessionType.ARCHITECT;
        effect(plugin, p, 5, "Statybų žinios I", "XP_MULTIPLIER", 5, "+5% statybinių blokų dėjimo XP.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 10, "Stiklo fasadai", XPSource.PLACE_BLOCK, "GLASS,GLASS_PANE", "Atrakinamas stiklo dėjimas su profesijos XP.");
        effect(plugin, p, 15, "Saugi statyba I", "FALL_REDUCTION", 10, "Kritimo žala sumažėja 10%.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 20, "Plytų mūras", XPSource.PLACE_BLOCK, "BRICKS", "Atrakinamas plytų blokų dėjimas su profesijos XP.");
        effect(plugin, p, 25, "Statytojo ištvermė I", "BUILD_SATURATION_CHANCE", 3, "Dedant statybinį bloką: 3% tikimybė atgauti 1 sotumo tašką.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 30, "Akmens apdaila", XPSource.PLACE_BLOCK, "STONE_BRICKS,MOSSY_STONE_BRICKS", "Atrakinamas akmens plytų dėjimas su profesijos XP.");
        effect(plugin, p, 35, "Statybų žinios II", "XP_MULTIPLIER", 10, "+10% statybinių blokų dėjimo XP.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 40, "Kvarco rūmai", XPSource.PLACE_BLOCK, "QUARTZ_BLOCK,QUARTZ_PILLAR", "Atrakinamas kvarco dėjimas su profesijos XP.");
        effect(plugin, p, 45, "Saugi statyba II", "FALL_REDUCTION", 20, "Kritimo žala sumažėja 20%.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 50, "Nether tvirtovė", XPSource.PLACE_BLOCK, "NETHER_BRICKS,RED_NETHER_BRICKS", "Atrakinamas Nether plytų dėjimas su profesijos XP.");
        effect(plugin, p, 55, "Statytojo ištvermė II", "BUILD_SATURATION_CHANCE", 6, "Dedant statybinį bloką: 6% tikimybė atgauti 1 sotumo tašką.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 60, "Vandenyno rūmai", XPSource.PLACE_BLOCK, "PRISMARINE,PRISMARINE_BRICKS,DARK_PRISMARINE", "Atrakinamas prizmarino dėjimas su profesijos XP.");
        effect(plugin, p, 65, "Statybų žinios III", "XP_MULTIPLIER", 20, "+20% statybinių blokų dėjimo XP.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 70, "End miesto apdaila", XPSource.PLACE_BLOCK, "PURPUR_BLOCK,END_STONE_BRICKS", "Atrakinamas End apdailos dėjimas su profesijos XP.");
        effect(plugin, p, 75, "Saugi statyba III", "FALL_REDUCTION", 35, "Kritimo žala sumažėja 35%.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 80, "Šviesos architektūra", XPSource.PLACE_BLOCK, "SEA_LANTERN,GLOWSTONE", "Atrakinamas švytinčių blokų dėjimas su profesijos XP.");
        effect(plugin, p, 85, "Statytojo ištvermė III", "BUILD_SATURATION_CHANCE", 10, "Dedant statybinį bloką: 10% tikimybė atgauti 1 sotumo tašką.", XPSource.PLACE_BLOCK);
        unlock(plugin, p, 90, "Deimantų paminklas", XPSource.PLACE_BLOCK, "DIAMOND_BLOCK", "Atrakinamas deimantų blokų dėjimas su profesijos XP.");
        effect(plugin, p, 95, "Saugi statyba IV", "FALL_REDUCTION", 50, "Kritimo žala sumažėja 50%.", XPSource.PLACE_BLOCK);
        effect(plugin, p, 100, "Architekto meistrystė", "BUILD_SATURATION_CHANCE", 15, "Dedant statybinį bloką: 15% tikimybė atgauti 1 sotumo tašką.", XPSource.PLACE_BLOCK);

        p = ProfessionType.FISHERMAN;
        unlock(plugin, p, 5, "Lašišų vandenys", XPSource.FISH, "SALMON", "Laimikio lentelėje atsiranda lašišos.");
        unlock(plugin, p, 10, "Upės retenybės", XPSource.FISH, "Neįprasta", "Gali pagauti neįprastas unikalias žuvis; paprastos prieinamos nuo 1 lygio.");
        effect(plugin, p, 15, "Žūklės žinios I", "XP_MULTIPLIER", 10, "+10% žvejybos XP.", XPSource.FISH);
        unlock(plugin, p, 20, "Dygliuotas laimikis", XPSource.FISH, "PUFFERFISH", "Laimikio lentelėje atsiranda pūsliažuvės.");
        effect(plugin, p, 25, "Dvigubas laimikis I", "DOUBLE_DROP_CHANCE", 5, "5% tikimybė gauti papildomą laimikį.", XPSource.FISH);
        unlock(plugin, p, 30, "Tropikų žūklė", XPSource.FISH, "TROPICAL_FISH", "Laimikio lentelėje atsiranda tropinės žuvys.");
        effect(plugin, p, 35, "Patogi ritė I", "FISH_EASE", 1, "Žvejybos minižaidimo žalia zona platesnė 1 langeliu, išlaikymo trukmė trumpesnė 0,4 sek.", XPSource.FISH);
        unlock(plugin, p, 40, "Retų žuvų medžiotojas", XPSource.FISH, "Reta", "Gali pagauti retos kategorijos unikalias žuvis.");
        effect(plugin, p, 45, "Žūklės žinios II", "XP_MULTIPLIER", 20, "+20% žvejybos XP.", XPSource.FISH);
        unlock(plugin, p, 50, "Vandens lobiai", XPSource.FISH, "ENCHANTED_BOOK,BOW,NAME_TAG,SADDLE,NAUTILUS_SHELL,FISHING_ROD", "Gali ištraukti vertingus vanilla žvejybos lobius.");
        effect(plugin, p, 55, "Dvigubas laimikis II", "DOUBLE_DROP_CHANCE", 10, "Papildomo laimikio tikimybė: 10%.", XPSource.FISH);
        unlock(plugin, p, 60, "Labai retos gelmių žuvys", XPSource.FISH, "Labai reta", "Gali pagauti labai retos kategorijos unikalias žuvis.");
        effect(plugin, p, 65, "Retenybių uoslė I", "RARE_FISH_CHANCE", 10, "Unikalios žuvies tikimybė padidėja nuo 35% iki 45%.", XPSource.FISH);
        unlock(plugin, p, 70, "Epinė ekspedicija", XPSource.FISH, "Epinė", "Gali pagauti epinės kategorijos unikalias žuvis.");
        effect(plugin, p, 75, "Patogi ritė II", "FISH_EASE", 2, "Žvejybos minižaidimo žalia zona platesnė 2 langeliais, išlaikymo trukmė trumpesnė 0,8 sek.", XPSource.FISH);
        unlock(plugin, p, 80, "Legendų žūklė", XPSource.FISH, "Legendinė", "Gali pagauti legendinės kategorijos unikalias žuvis.");
        effect(plugin, p, 85, "Dvigubas laimikis III", "DOUBLE_DROP_CHANCE", 15, "Papildomo laimikio tikimybė: 15%.", XPSource.FISH);
        unlock(plugin, p, 90, "Bedugnės paslaptys", XPSource.FISH, "Mistinė", "Gali pagauti mistinės kategorijos unikalias žuvis.");
        effect(plugin, p, 95, "Retenybių uoslė II", "RARE_FISH_CHANCE", 25, "Unikalios žuvies tikimybė padidėja iki 60%.", XPSource.FISH);
        effect(plugin, p, 100, "Gelmėno meistrystė", "DOUBLE_DROP_CHANCE", 25, "Papildomo laimikio tikimybė: 25%.", XPSource.FISH);

        p = ProfessionType.LYDERIS;
        effect(plugin, p, 5, "Valdovo drąsa I", "MONSTER_DAMAGE", 5, "+5% artimos ir nuotolinės žalos monstrams.", XPSource.KILL_ENTITY);
        effect(plugin, p, 10, "Tvirtas šarvas I", "MONSTER_REDUCTION", 5, "Gauni 5% mažiau monstrų ir jų sviedinių žalos.", XPSource.KILL_ENTITY);
        effect(plugin, p, 15, "Karo mokykla I", "XP_MULTIPLIER", 5, "+5% monstrų įveikimo XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 20, "Pergalės atokvėpis I", "KILL_HEAL", 0.5, "Įveikęs monstrą atgauni ketvirtį širdelės.", XPSource.KILL_ENTITY);
        effect(plugin, p, 25, "Valdovo drąsa II", "MONSTER_DAMAGE", 10, "+10% žalos monstrams.", XPSource.KILL_ENTITY);
        effect(plugin, p, 30, "Tvirtas šarvas II", "MONSTER_REDUCTION", 10, "Gauni 10% mažiau monstrų žalos.", XPSource.KILL_ENTITY);
        effect(plugin, p, 35, "Karo mokykla II", "XP_MULTIPLIER", 10, "+10% monstrų įveikimo XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 40, "Pergalės atokvėpis II", "KILL_HEAL", 1, "Įveikęs monstrą atgauni pusę širdelės.", XPSource.KILL_ENTITY);
        effect(plugin, p, 45, "Valdovo drąsa III", "MONSTER_DAMAGE", 15, "+15% žalos monstrams.", XPSource.KILL_ENTITY);
        effect(plugin, p, 50, "Tvirtas šarvas III", "MONSTER_REDUCTION", 15, "Gauni 15% mažiau monstrų žalos.", XPSource.KILL_ENTITY);
        effect(plugin, p, 55, "Karo mokykla III", "XP_MULTIPLIER", 15, "+15% monstrų įveikimo XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 60, "Pergalės atokvėpis III", "KILL_HEAL", 1.5, "Įveikęs monstrą atgauni tris ketvirčius širdelės.", XPSource.KILL_ENTITY);
        effect(plugin, p, 65, "Valdovo drąsa IV", "MONSTER_DAMAGE", 20, "+20% žalos monstrams.", XPSource.KILL_ENTITY);
        effect(plugin, p, 70, "Tvirtas šarvas IV", "MONSTER_REDUCTION", 20, "Gauni 20% mažiau monstrų žalos.", XPSource.KILL_ENTITY);
        effect(plugin, p, 75, "Karo mokykla IV", "XP_MULTIPLIER", 25, "+25% monstrų įveikimo XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 80, "Pergalės atokvėpis IV", "KILL_HEAL", 2, "Įveikęs monstrą atgauni širdelę.", XPSource.KILL_ENTITY);
        effect(plugin, p, 85, "Valdovo drąsa V", "MONSTER_DAMAGE", 30, "+30% žalos monstrams.", XPSource.KILL_ENTITY);
        effect(plugin, p, 90, "Tvirtas šarvas V", "MONSTER_REDUCTION", 25, "Gauni 25% mažiau monstrų žalos.", XPSource.KILL_ENTITY);
        effect(plugin, p, 95, "Karo mokykla V", "XP_MULTIPLIER", 35, "+35% monstrų įveikimo XP.", XPSource.KILL_ENTITY);
        effect(plugin, p, 100, "Archono pergalė", "KILL_HEAL", 3, "Įveikęs monstrą atgauni pusantros širdelės.", XPSource.KILL_ENTITY);
        plugin.getConfig().set("xp-sources.farmer.harvest.NETHER_WART", 10);
        plugin.getConfig().set("xp-sources.blacksmith.mine.NETHER_GOLD_ORE", 12);
        for (String material : List.of("GLASS", "GLASS_PANE", "STONE_BRICKS", "MOSSY_STONE_BRICKS", "QUARTZ_PILLAR", "NETHER_BRICKS", "RED_NETHER_BRICKS", "PRISMARINE", "PRISMARINE_BRICKS", "DARK_PRISMARINE", "PURPUR_BLOCK", "END_STONE_BRICKS", "SEA_LANTERN", "GLOWSTONE")) {
            plugin.getConfig().set("xp-sources.architect.place." + material, 3);
        }
        for (String material : List.of("SUGAR", "MUSHROOM_STEW", "BEETROOT_SOUP", "RABBIT_STEW", "GOLDEN_CARROT", "GOLDEN_APPLE", "GLISTERING_MELON_SLICE", "SUSPICIOUS_STEW")) {
            plugin.getConfig().set("xp-sources.baker.craft." + material, material.equals("SUGAR") ? 1 : 12);
        }
        for (String material : List.of("IRON_INGOT", "GOLD_INGOT", "COPPER_INGOT", "NETHERITE_SCRAP")) plugin.getConfig().set("xp-sources.blacksmith.smelt." + material, 4);
        for (String material : List.of("COOKED_BEEF", "COOKED_PORKCHOP", "COOKED_CHICKEN", "COOKED_MUTTON", "COOKED_RABBIT", "COOKED_COD", "COOKED_SALMON", "BAKED_POTATO")) plugin.getConfig().set("xp-sources.baker.smelt." + material, 5);
        plugin.getConfig().set("activity-xp.blacksmith.CRAFT_ITEM", 8);
        plugin.getConfig().set("activity-xp.farmer.COLLECT_ITEM", 4);
        for (ProfessionType profession : ProfessionType.values()) plugin.getConfig().set("activity-xp." + profession.key() + ".EAT_FOOD", null);
        plugin.getConfig().set("activity-xp.farmer.KILL_ENTITY", null);
        plugin.getConfig().set("activity-xp.architect.BREAK_BLOCK", null);
        for (String action : List.of("BREAK_BLOCK", "BREED_ENTITY", "CRAFT_ITEM", "SMELT_ITEM")) plugin.getConfig().set("activity-xp.lyderis." + action, null);
        plugin.getConfig().set("professions.farmer.description", List.of("&7Pradžia: kviečiai, gyvulių veisimas, pienas ir vilkų jaukinimas.", "&7XP už derlių gauni tik nuėmęs subrendusius augalus.", "&7Morkos nuo 5, bulvės nuo 10 lygio; kiti pasėliai vėliau.", "&7Atrakink papildomą derlių ir automatinį atsodinimą."));
        plugin.getConfig().set("professions.blacksmith.description", List.of("&7Pradžia: akmuo, anglis, mediniai ir akmeniniai įrankiai.", "&7XP: leistinų rūdų kasimas, luitų lydymas ir kalvystė.", "&7Vario kasimas nuo 5, geležies nuo 10 lygio.", "&7Žaidėjo padėta rūda nesuteikia kasimo XP ar papildomo grobio."));
        plugin.getConfig().set("professions.enchanter.description", List.of("&7Pradžia: užbūrimo stalas ir alchemijos monstrų medžioklė.", "&7Paprasti eliksyrai nuo 10, runų ritualai nuo 20 lygio.", "&7Vanduo ir baziniai alchemijos mišiniai XP nesuteikia.", "&7Atrakink metamus eliksyrus, magišką skydą ir alchemijos bonusus."));
        plugin.getConfig().set("professions.baker.description", List.of("&7Pradžia: duona, cukrus, grybų sriuba ir maisto kepimas.", "&7XP gauni tik už maisto gaminimą ir kepimą, ne valgymą.", "&7Sausainiai nuo 5, pyragai nuo 10, tortai nuo 20 lygio.", "&7Vėliau atrakinsi auksinį maistą, gydantį kąsnį ir sotumą."));
        plugin.getConfig().set("professions.merchant.description", List.of("&7XP gauni už sėkmingą prekybą su kaimiečiais.", "&7Prekių grupės atsirakina kylant profesijos lygiui.", "&7Knygos nuo 15, magijos žaliavos nuo 35 lygio.", "&7Atrakink papildomas prekes ir gijimą po sandorių."));
        plugin.getConfig().set("professions.architect.description", List.of("&7Pradžia: akmuo, trinkelės ir ąžuolinės lentos.", "&7XP: statybiniai blokai, statybiniai gaminiai ir jų degimas.", "&7Statymo XP toje pačioje bloko vietoje suteikiamas tik kartą.", "&7Atrakink naujas medžiagas, ištvermę ir apsaugą nuo kritimo."));
        plugin.getConfig().set("professions.fisherman.description", List.of("&7Pradžia: menkės, meškerių ir valčių gamyba.", "&7Papildomas XP už vandens monstrus, ne už bet kokius gyvūnus.", "&7Paprastos unikalios žuvys nuo 1 lygio, neįprastos nuo 10; retesnės vėliau.", "&7Atrakink lengvesnį minižaidimą ir dvigubą laimikį."));
        plugin.getConfig().set("professions.lyderis.description", List.of("&7Profesijos veiksmų XP gauni tik įveikęs monstrus.", "&7Valgymas, kasimas ar bendri gaminiai veiksmų XP nesuteikia.", "&7Lygiai didina žalą monstrams ir mažina jų daromą žalą.", "&7Vėliau įveikęs monstrus atgausi gyvybes; PvP bonusų nėra."));
        plugin.getConfig().set("progression-version", 2);
        plugin.saveConfig();
        rebalanceWorkXP(plugin);
        updateMerchantProgression(plugin);
    }

    private static void updateMerchantProgression(ProfessionPlugin plugin) {
        if (plugin.getConfig().getInt("merchant-progression-version", 0) >= 1) return;
        ConfigurationSection books = plugin.getConfig().createSection("abilities.merchant.enchanted-books");
        books.set("id", "merchant_enchanted_books");
        books.set("unlock-level", 40);
        books.set("name", "&eUžburtų knygų prekyba");
        books.set("type", "ACTION_UNLOCK");
        books.set("subjects", List.of("ENCHANTED_BOOK"));
        books.set("sources", List.of(XPSource.TRADE.name()));
        books.set("enabled", true);
        books.set("description", List.of("&7Gali pirkti užburtas knygas iš kaimiečių nuo 40 Prekeivio lygio."));
        effect(plugin, ProfessionType.MERCHANT, 75, "Patyrusio pirklio įžvalga", "XP_MULTIPLIER", 22,
                "Sėkmingos prekybos profesijos XP priedas padidėja nuo 20% iki 22%.", XPSource.TRADE);
        plugin.getConfig().set("merchant-progression-version", 1);
        plugin.saveConfig();
    }

    private static void rebalanceWorkXP(ProfessionPlugin plugin) {
        if (plugin.getConfig().contains("levels.work-balance-version", true)
                && plugin.getConfig().getInt("levels.work-balance-version", 0) >= 1) return;
        File backup = new File(plugin.getDataFolder(), "config-before-work-xp-balance.yml");
        try {
            if (!backup.exists()) Files.copy(new File(plugin.getDataFolder(), "config.yml").toPath(), backup.toPath());
        } catch (IOException exception) {
            throw new IllegalStateException("Nepavyko sukurti konfigūracijos kopijos prieš darbų XP atnaujinimą", exception);
        }
        for (String path : List.of("xp-sources", "activity-xp")) {
            ConfigurationSection defaults = plugin.getConfig().getDefaults().getConfigurationSection(path);
            defaults.getValues(true).forEach((key, value) -> {
                if (!(value instanceof ConfigurationSection)) plugin.getConfig().set(path + "." + key, value);
            });
        }
        plugin.getConfig().set("levels.work-xp-multiplier", 1.25D);
        plugin.getConfig().set("levels.work-balance-version", 1);
        plugin.saveConfig();
    }

    private static void unlock(ProfessionPlugin plugin, ProfessionType profession, int level, String name, XPSource source, String subjects, String description) {
        ConfigurationSection section = entry(plugin, profession, level, name, "ACTION_UNLOCK", 0, description, source);
        section.set("subjects", Arrays.asList(subjects.split(",")));
    }

    private static void effect(ProfessionPlugin plugin, ProfessionType profession, int level, String name, String type, double value, String description, XPSource... sources) {
        entry(plugin, profession, level, name, type, value, description, sources);
    }

    private static ConfigurationSection entry(ProfessionPlugin plugin, ProfessionType profession, int level, String name, String type, double value, String description, XPSource... sources) {
        ConfigurationSection section = plugin.getConfig().createSection("abilities." + profession.key() + "." + level);
        section.set("id", profession.key() + "_milestone_" + level);
        section.set("name", "&e" + name);
        section.set("type", type);
        section.set("value", value);
        section.set("description", List.of("&7" + description));
        section.set("enabled", true);
        section.set("sources", Arrays.stream(sources).map(Enum::name).toList());
        return section;
    }
}