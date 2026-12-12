package com.example.sorter.gui;

import com.example.sorter.Category;
import com.example.sorter.ChestInfo;
import com.example.sorter.SortTask;
import com.example.sorter.SorterConfig;
import com.example.sorter.SorterMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Interface simples (abra com "#sorter gui"). Fica separada em ".gui" porque a API de desenho do
 * Minecraft é a que mais muda entre versões; se não compilar, o build usa -Pgui=false e o mod segue sem ela.
 */
public final class SorterScreen extends Screen {
    public SorterScreen() { super(Component.literal("Baritone Chest Organizer")); }

    @Override
    protected void init() {
        int cx = width / 2, y = height - 32;
        addRenderableWidget(Button.builder(Component.literal("Iniciar"), b -> {
            onClose(); SorterMod.start(SortTask.Mode.ORGANIZE, null);
        }).bounds(cx - 155, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Interromper"), b ->
                SorterMod.stopTask("Interrompido pelo jogador.")).bounds(cx - 50, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Escanear"), b -> {
            onClose(); SorterMod.start(SortTask.Mode.SCAN, null);
        }).bounds(cx + 55, y, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int x = width / 2 - 155, y = 20;
        g.fill(x - 8, y - 8, x + 318, height - 40, 0xB0000000);
        g.drawString(font, "Baritone Chest Organizer", x, y, 0xFFFFAA00);
        y += 16;
        for (String line : SorterMod.statusLines()) { g.drawString(font, line, x, y, 0xFFFFFFFF); y += 11; }

        double prog = SorterMod.task != null ? SorterMod.task.progress() : 0;
        g.fill(x, y + 2, x + 310, y + 10, 0xFF333333);
        g.fill(x, y + 2, x + (int) (310 * prog), y + 10, 0xFF55FF55);
        y += 22;

        g.drawString(font, "Categorias (baús atribuídos):", x, y, 0xFFFFAA00);
        y += 12;
        List<ChestInfo> cs = SorterMod.task != null ? SorterMod.task.chests : SorterMod.lastChests;
        for (Category c : Category.values()) y = row(g, x, y, c.id, c.label, cs);
        for (String k : SorterConfig.get().customCategories.keySet()) y = row(g, x, y, k, k + " (personalizada)", cs);
    }

    private int row(GuiGraphics g, int x, int y, String id, String label, List<ChestInfo> cs) {
        long n = cs.stream().filter(c -> id.equals(c.category)).count();
        if (y > height - 50) return y;
        g.drawString(font, label + ": " + n, x + 6, y, 0xFFCCCCCC);
        return y + 10;
    }

    @Override public boolean isPauseScreen() { return false; }
}
