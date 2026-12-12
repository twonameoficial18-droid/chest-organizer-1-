package com.example.sorter;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Set;

/**
 * Decide a categoria de um item. A primeira regra que casar vence.
 * Categorias personalizadas do jogador têm prioridade sobre as embutidas.
 */
public final class ItemClassifier {
    private ItemClassifier() {}

    private static final Set<String> REDSTONE = Set.of("redstone", "redstone_block", "redstone_torch",
            "redstone_lamp", "repeater", "comparator", "piston", "sticky_piston", "observer", "hopper",
            "dropper", "dispenser", "lever", "target", "tripwire_hook", "daylight_detector", "note_block",
            "tnt", "slime_block", "honey_block", "rail", "powered_rail", "detector_rail", "activator_rail",
            "lightning_rod", "sculk_sensor", "calibrated_sculk_sensor", "crafter");
    private static final Set<String> ORES = Set.of("coal", "charcoal", "diamond", "emerald", "lapis_lazuli",
            "quartz", "netherite_scrap", "netherite_ingot", "amethyst_shard", "iron_ingot", "gold_ingot",
            "copper_ingot", "iron_nugget", "gold_nugget", "raw_iron", "raw_gold", "raw_copper", "iron_block",
            "gold_block", "copper_block", "diamond_block", "emerald_block", "lapis_block", "coal_block",
            "netherite_block", "raw_iron_block", "raw_gold_block", "raw_copper_block");
    private static final Set<String> FARMING = Set.of("wheat", "sugar_cane", "bamboo", "cactus", "pumpkin",
            "melon", "hay_block", "bone_meal", "nether_wart", "cocoa_beans", "kelp", "red_mushroom",
            "brown_mushroom");
    private static final Set<String> COMBAT = Set.of("bow", "crossbow", "trident", "mace", "shield", "arrow",
            "spectral_arrow", "tipped_arrow", "elytra");
    private static final Set<String> TOOLS = Set.of("fishing_rod", "shears", "flint_and_steel", "compass",
            "recovery_compass", "clock", "spyglass", "brush", "carrot_on_a_stick",
            "warped_fungus_on_a_stick", "bucket", "water_bucket", "lava_bucket", "powder_snow_bucket");
    private static final Set<String> WOOD = Set.of("stick", "chest", "trapped_chest", "barrel",
            "crafting_table", "composter");
    private static final Set<String> DECOR = Set.of("painting", "item_frame", "glow_item_frame", "flower_pot",
            "lantern", "soul_lantern", "armor_stand", "chain", "end_rod", "bell", "jukebox", "bookshelf",
            "chiseled_bookshelf", "decorated_pot");
    private static final Set<String> FLOWERS = Set.of("dandelion", "poppy", "blue_orchid", "allium",
            "azure_bluet", "oxeye_daisy", "cornflower", "lily_of_the_valley", "torchflower", "wither_rose",
            "sunflower", "lilac", "rose_bush", "peony", "pitcher_plant", "pink_petals", "open_eyeblossom",
            "closed_eyeblossom", "spore_blossom", "flowering_azalea", "azalea");
    private static final Set<String> STONE = Set.of("stone", "cobblestone", "mossy_cobblestone", "deepslate",
            "cobbled_deepslate", "granite", "diorite", "andesite", "tuff", "calcite", "dripstone_block",
            "pointed_dripstone", "basalt", "smooth_basalt", "blackstone", "netherrack", "end_stone",
            "obsidian", "dirt", "grass_block", "coarse_dirt", "rooted_dirt", "podzol", "mycelium", "gravel",
            "sand", "red_sand", "clay", "mud", "moss_block", "snow_block", "ice", "packed_ice", "blue_ice",
            "soul_sand", "soul_soil", "magma_block", "flint", "clay_ball", "snowball");

    /** Id completo do item, ex.: "minecraft:diamond". */
    public static String idOf(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    /** Retorna o id da categoria (embutida ou personalizada). */
    public static String classify(ItemStack stack) {
        String id = idOf(stack);
        for (Map.Entry<String, Set<String>> e : SorterConfig.get().customCategories.entrySet())
            if (e.getValue().contains(id)) return e.getKey();
        return builtin(stack, id).id;
    }

    private static Category builtin(ItemStack s, String fullId) {
        String p = fullId.substring(fullId.indexOf(':') + 1);

        if (REDSTONE.contains(p) || p.endsWith("_button") || p.endsWith("_pressure_plate")) return Category.REDSTONE;
        if (s.has(DataComponents.FOOD) || p.equals("cake")) return Category.FOOD;
        if (p.endsWith("seeds") || s.is(ItemTags.SAPLINGS) || FARMING.contains(p)) return Category.FARMING;

        if (s.is(ItemTags.SWORDS) || COMBAT.contains(p) || s.is(ItemTags.HEAD_ARMOR)
                || s.is(ItemTags.CHEST_ARMOR) || s.is(ItemTags.LEG_ARMOR) || s.is(ItemTags.FOOT_ARMOR)
                || p.endsWith("_horse_armor") || p.endsWith("wolf_armor")) return Category.COMBAT;

        if (s.is(ItemTags.PICKAXES) || s.is(ItemTags.AXES) || s.is(ItemTags.SHOVELS)
                || s.is(ItemTags.HOES) || TOOLS.contains(p)) return Category.TOOLS;

        if (p.endsWith("_ore") || p.startsWith("raw_") || ORES.contains(p)) return Category.ORES;

        if (s.is(ItemTags.LOGS) || s.is(ItemTags.PLANKS) || s.is(ItemTags.WOODEN_STAIRS)
                || s.is(ItemTags.WOODEN_SLABS) || s.is(ItemTags.WOODEN_FENCES)
                || s.is(ItemTags.WOODEN_DOORS) || s.is(ItemTags.WOODEN_TRAPDOORS)
                || WOOD.contains(p)) return Category.WOOD;

        if (FLOWERS.contains(p) || p.endsWith("_tulip") || s.is(ItemTags.WOOL) || s.is(ItemTags.WOOL_CARPETS)
                || s.is(ItemTags.BANNERS) || s.is(ItemTags.BEDS) || s.is(ItemTags.CANDLES)
                || s.is(ItemTags.SIGNS) || s.is(ItemTags.HANGING_SIGNS) || DECOR.contains(p)
                || p.endsWith("_dye") || p.endsWith("_head") || p.endsWith("_skull")) return Category.DECOR;

        if (STONE.contains(p)) return Category.STONE;
        if (s.getItem() instanceof BlockItem) return Category.BLOCKS;
        return Category.MISC;
    }
}
