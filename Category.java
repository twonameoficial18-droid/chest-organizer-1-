package com.example.sorter;

/** Categorias embutidas. O {@code id} é o que o jogador digita nos comandos. */
public enum Category {
    ORES("ores", "Minérios e materiais de mineração"),
    STONE("stone", "Pedras e blocos naturais"),
    BLOCKS("blocks", "Blocos de construção"),
    WOOD("wood", "Madeiras e derivados"),
    TOOLS("tools", "Ferramentas"),
    COMBAT("combat", "Armas e armaduras"),
    FOOD("food", "Comidas"),
    FARMING("farming", "Plantações e sementes"),
    REDSTONE("redstone", "Redstone"),
    DECOR("decor", "Itens de decoração"),
    MISC("misc", "Itens diversos");

    public final String id;
    public final String label;

    Category(String id, String label) { this.id = id; this.label = label; }

    public static Category byId(String id) {
        for (Category c : values()) if (c.id.equalsIgnoreCase(id)) return c;
        return null;
    }

    /** Nome de exibição para uma categoria embutida ou personalizada. */
    public static String labelOf(String id) {
        Category c = byId(id);
        return c != null ? c.label : id + " (personalizada)";
    }
}
