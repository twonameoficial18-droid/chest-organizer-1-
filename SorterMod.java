package com.example.sorter;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;

/** Ponto de entrada (cliente). Mantém a tarefa ativa e o último resultado de scan. */
public final class SorterMod implements ClientModInitializer {
    public static SortTask task;
    public static List<ChestInfo> lastChests = new ArrayList<>();
    public static boolean pendingGui;
    private static boolean bridgeTried;

    @Override
    public void onInitializeClient() {
        SorterConfig.load();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!bridgeTried && mc.player != null) { bridgeTried = true; BaritoneCommandBridge.tryRegister(); }
            if (pendingGui && McCompat.currentScreen(mc) == null) { pendingGui = false; openGui(mc); }
            if (task != null) task.tick();
        });
    }

    /** A interface fica em outro pacote e é carregada por reflexão: se falhar, o resto do mod segue funcionando. */
    private static void openGui(Minecraft mc) {
        try {
            Screen s = (Screen) Class.forName("com.example.sorter.gui.SorterScreen")
                    .getDeclaredConstructor().newInstance();
            McCompat.setScreen(mc, s);
        } catch (Throwable t) {
            say("Interface gráfica indisponível nesta versão. Use #sorter status.");
        }
    }

    /** Mensagem só local (HUD do chat). Nunca é enviada ao servidor. */
    public static void say(String msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) McCompat.say("§6[Sorter]§r " + msg);
    }

    public static void start(SortTask.Mode mode, String onlyCategory) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (!Navigation.available()) { say("Baritone não encontrado. Instale o Baritone."); return; }
        if (task != null && task.isRunning()) { say("Já em execução. Use '#sorter stop' para interromper."); return; }
        List<ChestInfo> found = ChestScanner.scan(mc, SorterConfig.get().radius);
        lastChests = found;
        if (found.isEmpty()) { say("Nenhum baú encontrado em raio " + SorterConfig.get().radius + "."); return; }
        task = new SortTask(mode, onlyCategory, found);
        say((mode == SortTask.Mode.SCAN ? "Escaneando " : "Organizando ") + found.size() + " baús"
                + (onlyCategory != null ? " (categoria: " + onlyCategory + ")" : "") + ".");
    }

    public static void stopTask(String reason) {
        if (task != null && task.isRunning()) task.stop(reason); else say("Nada em execução.");
    }

    public static List<String> statusLines() {
        List<String> l = new ArrayList<>();
        List<ChestInfo> cs = task != null ? task.chests : lastChests;
        boolean run = task != null && task.isRunning();
        l.add("Estado: " + (run ? task.stateName() : "inativo"));
        l.add("Baús encontrados: " + cs.size() + " | lidos: " + cs.stream().filter(c -> c.scanned).count());
        l.add("Itens organizados: " + (task != null ? task.itemsMoved : 0)
                + " | realocados: " + (task != null ? task.itemsPulled : 0));
        l.add("Baús sem espaço: " + cs.stream().filter(ChestInfo::noSpace).count()
                + " | inacessíveis: " + cs.stream().filter(c -> c.inaccessible).count());
        l.add("Progresso: " + (task != null ? (int) (task.progress() * 100) : 0) + "%");
        return l;
    }
}
