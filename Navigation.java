package com.example.sorter;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.pathing.goals.GoalGetToBlock;
import net.minecraft.core.BlockPos;

/**
 * Único ponto do mod que toca no Baritone para navegação.
 * Usa só: BaritoneAPI.getProvider().getPrimaryBaritone(), getCustomGoalProcess().setGoalAndPath(Goal),
 * getPathingBehavior().isPathing() e getPathingBehavior().cancelEverything().
 */
public final class Navigation {
    private Navigation() {}

    private static final boolean AVAILABLE = check();

    private static boolean check() {
        try { Class.forName("baritone.api.BaritoneAPI"); return true; } catch (Throwable t) { return false; }
    }

    public static boolean available() { return AVAILABLE; }

    private static IBaritone b() { return BaritoneAPI.getProvider().getPrimaryBaritone(); }

    /** Pede ao Baritone um caminho até ficar ao alcance do bloco. */
    public static void goTo(BlockPos pos) {
        if (AVAILABLE) b().getCustomGoalProcess().setGoalAndPath(new GoalGetToBlock(pos));
    }

    public static boolean isPathing() { return AVAILABLE && b().getPathingBehavior().isPathing(); }

    public static void cancel() {
        if (AVAILABLE) b().getPathingBehavior().cancelEverything();
    }
}
