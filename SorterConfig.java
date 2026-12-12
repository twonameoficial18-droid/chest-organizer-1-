package com.example.sorter;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Configuração persistida em config/baritone_chest_organizer.json. */
public final class SorterConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE =
            FabricLoader.getInstance().getConfigDir().resolve("baritone_chest_organizer.json");
    private static SorterConfig instance;

    /** Raio de procura de baús (1..64). */
    public int radius = 30;
    /** Ticks entre cliques em slots (evita kick por anti-cheat em servidores). */
    public int clickDelayTicks = 2;
    /** Se true, retira de baús itens de outra categoria para reposicioná-los. */
    public boolean pullMisplaced = true;
    public boolean includeTrappedChests = false;
    /** Vazia = organiza tudo. Preenchida = organiza SOMENTE estes itens. */
    public Set<String> whitelist = new LinkedHashSet<>();
    /** Itens que nunca serão movidos. */
    public Set<String> keep = new LinkedHashSet<>();
    /** nome da categoria -> ids de itens. */
    public Map<String, Set<String>> customCategories = new LinkedHashMap<>();
    /** "dimensão|x|y|z" -> id da categoria. */
    public Map<String, String> chestAssignments = new LinkedHashMap<>();
    /** Baús dos quais nunca retiramos itens. */
    public Set<String> protectedChests = new LinkedHashSet<>();

    public static SorterConfig get() {
        if (instance == null) load();
        return instance;
    }

    public static void load() {
        SorterConfig c = null;
        try {
            if (Files.exists(FILE)) c = GSON.fromJson(Files.readString(FILE), SorterConfig.class);
        } catch (Exception e) {
            System.err.println("[Sorter] Falha ao ler config, usando padrão: " + e);
        }
        if (c == null) c = new SorterConfig();
        if (c.whitelist == null) c.whitelist = new LinkedHashSet<>();
        if (c.keep == null) c.keep = new LinkedHashSet<>();
        if (c.customCategories == null) c.customCategories = new LinkedHashMap<>();
        if (c.chestAssignments == null) c.chestAssignments = new LinkedHashMap<>();
        if (c.protectedChests == null) c.protectedChests = new LinkedHashSet<>();
        c.radius = Math.max(1, Math.min(64, c.radius));
        c.clickDelayTicks = Math.max(1, c.clickDelayTicks);
        instance = c;
    }

    public void save() {
        try {
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) {
            System.err.println("[Sorter] Falha ao salvar config: " + e);
        }
    }

    public static String key(String dimension, BlockPos p) {
        return dimension + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ();
    }
}
