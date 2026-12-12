package com.example.sorter;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.ArrayList;
import java.util.List;

/** Procura baús (normais e grandes) nos chunks já carregados no cliente. */
public final class ChestScanner {
    private ChestScanner() {}

    /** Identifica a dimensão de forma estável para as chaves da config. */
    public static String dimensionOf(Level w) { return w.dimension().toString(); }

    public static List<ChestInfo> scan(Minecraft mc, int radius) {
        Level w = mc.level;
        BlockPos o = mc.player.blockPosition();
        SorterConfig cfg = SorterConfig.get();
        String dim = dimensionOf(w);
        List<ChestInfo> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int r2 = radius * radius;
        for (int dx = -radius; dx <= radius; dx++)
            for (int dy = -radius; dy <= radius; dy++)
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r2) continue;
                    m.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    BlockState s = w.getBlockState(m);
                    if (!(s.getBlock() instanceof ChestBlock)) continue;
                    if (!cfg.includeTrappedChests && s.getBlock() instanceof TrappedChestBlock) continue;
                    BlockPos pos = m.immutable();
                    if (!pos.equals(canonical(w, pos))) continue; // outra metade do baú grande
                    ChestInfo ci = new ChestInfo(pos, s.getValue(ChestBlock.TYPE) != ChestType.SINGLE);
                    String key = SorterConfig.key(dim, pos);
                    ci.category = cfg.chestAssignments.get(key);
                    ci.protectedChest = cfg.protectedChests.contains(key);
                    out.add(ci);
                }
        return out;
    }

    /** Posição canônica (menor asLong) de um baú; null se não for baú. */
    public static BlockPos canonical(Level w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        if (!(s.getBlock() instanceof ChestBlock)) return null;
        if (s.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return p;
        BlockPos other = p.relative(ChestBlock.getConnectedDirection(s));
        return p.asLong() <= other.asLong() ? p : other;
    }

    /** Baú obstruído por bloco sólido em cima (não abre no jogo) ou que não existe mais. */
    public static boolean isBlocked(Level w, BlockPos pos) {
        BlockState s = w.getBlockState(pos);
        if (!(s.getBlock() instanceof ChestBlock)) return true;
        List<BlockPos> halves = new ArrayList<>(List.of(pos));
        if (s.getValue(ChestBlock.TYPE) != ChestType.SINGLE) halves.add(pos.relative(ChestBlock.getConnectedDirection(s)));
        for (BlockPos h : halves) {
            BlockPos up = h.above();
            if (w.getBlockState(up).isRedstoneConductor(w, up)) return true;
        }
        return false;
    }
}
