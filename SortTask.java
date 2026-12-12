package com.example.sorter;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Máquina de estados da organização (1 instância por execução, chamada a cada tick do cliente).
 *
 * PICK -> TRAVEL (Baritone) -> OPEN -> WORK (cliques) -> CLOSE -> PICK ... -> DONE
 *
 * Garantias de segurança:
 *  - Só usa QUICK_MOVE (shift+clique): o servidor decide o destino, nunca troca nem descarta itens.
 *  - Livro-razão: se a quantidade total de qualquer item na janela DIMINUIR, aborta imediatamente.
 *  - Limite de 3 visitas por baú e de tentativas por rota => sem ciclos infinitos.
 *  - Para ao receber dano, ao desconectar ou quando o jogador manda parar.
 *  - Nunca envia comandos/chat ao servidor; nunca solta itens no chão.
 */
public final class SortTask {
    public enum Mode { SCAN, ORGANIZE }
    private enum State { PICK, TRAVEL, OPEN, WORK, CLOSE, DONE }

    private static final int MAX_VISITS = 3;
    private static final double REACH = 4.0;

    private final Minecraft mc = Minecraft.getInstance();
    private final SorterConfig cfg = SorterConfig.get();
    private final Mode mode;
    private final String only;
    public final List<ChestInfo> chests;
    private final boolean[] hotbarProtected = new boolean[9];
    public final Set<String> noChestFor = new LinkedHashSet<>();

    private State state = State.PICK;
    private ChestInfo target;
    private ChestMenu handler;
    private int ticks, retries, notPathing, sinceImprove, delay;
    private double bestDist;
    private final ArrayDeque<Integer> deposit = new ArrayDeque<>(), pull = new ArrayDeque<>();
    private Map<String, Integer> baseline = new HashMap<>();
    private boolean currentIsDeposit;

    public int itemsMoved, itemsPulled;
    private final int initialPending;

    public SortTask(Mode mode, String only, List<ChestInfo> chests) {
        this.mode = mode;
        this.only = only;
        this.chests = chests;
        // Slots da hotbar ocupados no início pertencem ao jogador: nunca tocamos neles.
        for (int i = 0; i < 9; i++) hotbarProtected[i] = !mc.player.getInventory().getItem(i).isEmpty();
        this.initialPending = Math.max(1, pendingCount());
    }

    public boolean isRunning() { return state != State.DONE; }

    // ------------------------------------------------------------------ ciclo

    public void tick() {
        if (state == State.DONE) return;
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null) { stop("Desconectado do mundo."); return; }
        if (p.getHealth() <= 0 || p.hurtTime > 0) { stop("Parado por segurança: dano recebido."); return; }
        switch (state) {
            case PICK -> pick();
            case TRAVEL -> travel();
            case OPEN -> open();
            case WORK -> work();
            case CLOSE -> close();
            default -> { }
        }
    }

    public void stop(String reason) {
        if (state == State.DONE) return;
        Navigation.cancel();
        LocalPlayer p = mc.player;
        if (p != null && handler != null && p.containerMenu == handler) p.closeContainer();
        state = State.DONE;
        SorterMod.say(reason);
    }

    private void finish() {
        Navigation.cancel();
        state = State.DONE;
        SorterMod.say((mode == Mode.SCAN ? "Scan concluído. " : "Organização concluída. ")
                + chests.stream().filter(c -> c.scanned).count() + " baús lidos, "
                + itemsMoved + " itens guardados"
                + (itemsPulled > 0 ? ", " + itemsPulled + " realocados" : "") + ".");
        if (!noChestFor.isEmpty())
            SorterMod.say("Sem baú disponível para: " + String.join(", ", noChestFor)
                    + ". Esvazie um baú ou use '#sorter assign <categoria>'.");
    }

    // ------------------------------------------------------------------ PICK / TRAVEL

    private void pick() {
        target = nextTarget();
        if (target == null) { finish(); return; }
        ticks = retries = notPathing = sinceImprove = 0;
        bestDist = Double.MAX_VALUE;
        state = State.TRAVEL;
        Navigation.goTo(target.pos);
    }

    private void travel() {
        double d = mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(target.pos));
        if (d <= REACH) { Navigation.cancel(); ticks = 0; state = State.OPEN; return; }
        ticks++;
        if (d < bestDist - 0.5) { bestDist = d; sinceImprove = 0; } else sinceImprove++;
        notPathing = Navigation.isPathing() ? 0 : notPathing + 1;
        if (notPathing > 40) {                       // Baritone parou sem chegar
            if (retries++ < 2) { Navigation.goTo(target.pos); notPathing = 0; }
            else { fail(target, "caminho não encontrado"); state = State.PICK; }
        } else if (sinceImprove > 400 || ticks > 2400) { // sem progresso: evita ficar preso em ciclo
            Navigation.cancel();
            fail(target, "sem progresso (preso)");
            state = State.PICK;
        }
    }

    private void fail(ChestInfo c, String why) {
        c.inaccessible = true;
        c.failReason = why;
        SorterMod.say("Baú em " + c.pos.toShortString() + " ignorado: " + why + ".");
    }

    // ------------------------------------------------------------------ OPEN

    private void open() {
        LocalPlayer p = mc.player;
        if (ticks == 0) {
            if (McCompat.currentScreen(mc) != null) { stop("Feche as telas abertas antes de organizar."); return; }
            if (ChestScanner.isBlocked(mc.level, target.pos)) { fail(target, "obstruído ou removido"); state = State.PICK; return; }
            Vec3 eye = p.getEyePosition(), c = Vec3.atCenterOf(target.pos);
            Direction face = Direction.getApproximateNearest(eye.x - c.x, eye.y - c.y, eye.z - c.z);
            Vec3 hit = c.add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, target.pos, false));
        }
        ticks++;
        if (p.containerMenu instanceof ChestMenu h) {
            handler = h;
            prepare();
            state = State.WORK;
            return;
        }
        if (ticks > 40) {   // servidor não abriu: tratamos como inacessível/protegido
            target.visits++;
            if (++target.failures >= 2) {
                target.protectedChest = true;
                fail(target, "não abriu (possivelmente protegido)");
            }
            state = State.PICK;
        }
    }

    // ------------------------------------------------------------------ WORK

    /** Lê o conteúdo do baú aberto e monta as filas de cliques. */
    private void prepare() {
        int chestSlots = handler.getRowCount() * 9;
        target.scanned = true;
        target.visits++;
        if (target.category == null) target.category = dominantCategory(chestSlots);
        refreshSnapshot(chestSlots);   // depois da categoria, para contar itens fora de lugar
        baseline = totals();
        deposit.clear();
        pull.clear();
        delay = 0;
        if (mode != Mode.ORGANIZE || target.category == null) return;

        for (int i = chestSlots; i < handler.slots.size(); i++) {
            int inv = i - chestSlots;
            if (inv >= 27 && hotbarProtected[inv - 27]) continue;
            ItemStack s = handler.getSlot(i).getItem();
            if (candidate(s) && target.category.equals(ItemClassifier.classify(s))) deposit.add(i);
        }
        if (cfg.pullMisplaced && target.pulled && !target.protectedChest) {
            for (int i = 0; i < chestSlots; i++) {
                ItemStack s = handler.getSlot(i).getItem();
                if (candidate(s) && !target.category.equals(ItemClassifier.classify(s))) pull.add(i);
            }
        }
    }

    private void work() {
        LocalPlayer p = mc.player;
        if (p.containerMenu != handler) { stop("Janela do baú fechada inesperadamente."); return; }
        if (delay-- > 0) return;
        currentIsDeposit = !deposit.isEmpty();
        Integer slot = currentIsDeposit ? deposit.poll() : pull.poll();
        if (slot == null) { ticks = 0; state = State.CLOSE; return; }

        ItemStack s = handler.getSlot(slot).getItem();
        if (s.isEmpty()) return;
        int before = s.getCount();
        // QUICK_MOVE: único tipo de clique usado. Nunca troca/descarta itens.
        try { McCompat.quickMove(mc, handler.containerId, slot, p); }
        catch (Throwable t) { stop("Falha ao enviar clique de inventário: " + t); return; }
        int after = handler.getSlot(slot).getItem().getCount();
        int moved = before - after;
        if (currentIsDeposit) itemsMoved += moved; else itemsPulled += moved;
        if (after > 0) {                       // sobrou: destino sem espaço
            if (currentIsDeposit) { target.full = true; deposit.clear(); }
            else pull.clear();                 // inventário cheio: para de retirar
        }
        if (!ledgerOk()) return;
        delay = Math.max(0, cfg.clickDelayTicks - 1);
    }

    private void close() {
        if (ticks == 0 && handler != null) {
            refreshSnapshot(handler.getRowCount() * 9);
            if (target.pulled) target.misplaced = 0;
            mc.player.closeContainer();
            handler = null;
        }
        if (++ticks >= 6) state = State.PICK;  // dá tempo ao servidor de processar o fechamento
    }

    private void refreshSnapshot(int chestSlots) {
        Map<String, Integer> contents = new HashMap<>();
        int free = 0, mis = 0;
        for (int i = 0; i < chestSlots; i++) {
            ItemStack s = handler.getSlot(i).getItem();
            if (s.isEmpty()) { free++; continue; }
            contents.merge(ItemClassifier.idOf(s), s.getCount(), Integer::sum);
            if (target.category != null && candidate(s) && !target.category.equals(ItemClassifier.classify(s))) mis++;
        }
        target.contents = contents;
        target.freeSlots = free;
        target.misplaced = mis;
    }

    private String dominantCategory(int chestSlots) {
        Map<String, Integer> score = new HashMap<>();
        for (int i = 0; i < chestSlots; i++) {
            ItemStack s = handler.getSlot(i).getItem();
            if (!s.isEmpty()) score.merge(ItemClassifier.classify(s), s.getCount(), Integer::sum);
        }
        return score.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    // ------------------------------------------------------------------ livro-razão (anti perda/duplicação)

    private Map<String, Integer> totals() {
        Map<String, Integer> m = new HashMap<>();
        for (var slot : handler.slots) {
            ItemStack s = slot.getItem();
            if (!s.isEmpty()) m.merge(ItemClassifier.idOf(s), s.getCount(), Integer::sum);
        }
        return m;
    }

    /** Ganhos (pickup) atualizam a base; qualquer PERDA aborta tudo. */
    private boolean ledgerOk() {
        Map<String, Integer> now = totals();
        for (var e : baseline.entrySet()) {
            if (now.getOrDefault(e.getKey(), 0) < e.getValue()) {
                stop("ABORTADO: contagem de '" + e.getKey() + "' diminuiu durante a transferência.");
                return false;
            }
        }
        baseline = now;
        return true;
    }

    // ------------------------------------------------------------------ escolha de alvo

    private boolean wanted(String cat) { return only == null || only.equals(cat); }

    private boolean candidate(ItemStack s) {
        if (s.isEmpty()) return false;
        String id = ItemClassifier.idOf(s);
        if (cfg.keep.contains(id)) return false;
        if (!cfg.whitelist.isEmpty() && !cfg.whitelist.contains(id)) return false;
        return wanted(ItemClassifier.classify(s));
    }

    private ChestInfo nearest(java.util.stream.Stream<ChestInfo> st) {
        Vec3 me = mc.player.position();
        return st.min(Comparator.comparingDouble(c -> Vec3.atCenterOf(c.pos).distanceToSqr(me))).orElse(null);
    }

    private ChestInfo nextTarget() {
        List<ChestInfo> usable = chests.stream().filter(c -> !c.inaccessible && c.visits < MAX_VISITS).toList();

        // 1) ler baús ainda desconhecidos
        ChestInfo c = nearest(usable.stream().filter(x -> !x.scanned));
        if (c != null || mode == Mode.SCAN) return c;

        // 2) guardar itens do inventário no baú da categoria
        List<ChestInfo> cands = new ArrayList<>();
        for (String cat : pendingCategories()) {
            ChestInfo match = nearest(usable.stream().filter(x -> cat.equals(x.category) && !x.full));
            if (match == null) {
                match = nearest(usable.stream().filter(x -> x.category == null && x.contents.isEmpty()));
                if (match != null) match.category = cat;   // baú vazio assume a categoria
            }
            if (match == null) noChestFor.add(cat); else cands.add(match);
        }
        c = nearest(cands.stream());
        if (c != null) return c;

        // 3) retirar itens fora de lugar (uma vez por baú) para que sejam guardados na rodada seguinte
        if (cfg.pullMisplaced && hasFreeSlot()) {
            c = nearest(usable.stream().filter(x -> x.misplaced > 0 && !x.pulled && !x.protectedChest && x.category != null));
            if (c != null) { c.pulled = true; return c; }
        }
        return null;
    }

    private Set<String> pendingCategories() {
        Set<String> out = new LinkedHashSet<>();
        var inv = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (i < 9 && hotbarProtected[i]) continue;
            ItemStack s = inv.getItem(i);
            if (candidate(s)) { String cat = ItemClassifier.classify(s); if (!noChestFor.contains(cat)) out.add(cat); }
        }
        return out;
    }

    private int pendingCount() {
        int n = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (i < 9 && hotbarProtected[i]) continue;
            ItemStack s = inv.getItem(i);
            if (candidate(s)) n += s.getCount();
        }
        return n;
    }

    private boolean hasFreeSlot() {
        var inv = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (i < 9 && hotbarProtected[i]) continue;
            if (inv.getItem(i).isEmpty()) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ status

    public double progress() {
        if (state == State.DONE) return 1.0;
        double scan = chests.isEmpty() ? 1 : (double) chests.stream().filter(x -> x.scanned || x.inaccessible).count() / chests.size();
        if (mode == Mode.SCAN) return scan;
        double dep = 1.0 - Math.min(1.0, (double) pendingCount() / initialPending);
        return 0.5 * scan + 0.5 * dep;
    }

    public String stateName() {
        return switch (state) {
            case PICK -> "escolhendo baú";
            case TRAVEL -> "caminhando (Baritone)";
            case OPEN -> "abrindo baú";
            case WORK -> "transferindo itens";
            case CLOSE -> "fechando baú";
            case DONE -> "parado";
        };
    }
}
