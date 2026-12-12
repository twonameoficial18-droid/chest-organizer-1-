package com.example.sorter;

import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

/** Estado conhecido de um baú (normal ou grande, representado por uma única posição canônica). */
public final class ChestInfo {
    public final BlockPos pos;
    public final boolean large;
    /** Categoria atribuída; null = ainda indefinida (ex.: baú vazio). */
    public String category;
    public boolean scanned, full, inaccessible, protectedChest, pulled;
    public int visits, failures, freeSlots = -1, misplaced;
    public String failReason;
    public Map<String, Integer> contents = new HashMap<>();

    public ChestInfo(BlockPos pos, boolean large) { this.pos = pos; this.large = large; }

    /** Sem espaço: já recusou itens ou não tem slot livre. */
    public boolean noSpace() { return full || freeSlots == 0; }
}
