package com.example.sorter;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Acessos ao Minecraft cujos nomes mudaram no 26.x (tela atual, abrir tela, mensagem no chat, clique em slot).
 * Em vez de depender do nome exato, procuramos o membro pelo TIPO em tempo de execução.
 */
final class McCompat {
    private McCompat() {}

    /** Tela aberta no momento (null = nenhuma). */
    static Object currentScreen(Minecraft mc) {
        for (Object holder : new Object[]{mc, mc.gui}) {
            if (holder == null) continue;
            for (Method m : holder.getClass().getMethods()) {
                if (m.getParameterCount() == 0 && !Modifier.isStatic(m.getModifiers())
                        && Screen.class.isAssignableFrom(m.getReturnType())) {
                    try { return m.invoke(holder); } catch (Throwable ignored) { }
                }
            }
            for (Class<?> c = holder.getClass(); c != null; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.getType() == Screen.class && !Modifier.isStatic(f.getModifiers())) {
                        try { f.setAccessible(true); return f.get(holder); } catch (Throwable ignored) { }
                    }
                }
            }
        }
        return null;
    }

    static void setScreen(Minecraft mc, Screen s) {
        for (Object holder : new Object[]{mc, mc.gui}) {
            if (holder == null) continue;
            for (Method m : holder.getClass().getMethods()) {
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length == 1 && pt[0] == Screen.class && m.getReturnType() == void.class
                        && m.getName().toLowerCase().contains("screen")) {
                    try { m.invoke(holder, s); return; } catch (Throwable ignored) { }
                }
            }
        }
        throw new IllegalStateException("método para abrir tela não encontrado");
    }

    /** Mensagem só local no chat. Nunca vai ao servidor. */
    static void say(String text) {
        Minecraft mc = Minecraft.getInstance();
        Component c = Component.literal(text);
        LocalPlayer p = mc.player;
        if (p != null) {
            for (Method m : p.getClass().getMethods()) {
                Class<?>[] pt = m.getParameterTypes();
                try {
                    if (m.getName().equals("sendSystemMessage") && pt.length == 1 && pt[0] == Component.class) {
                        m.invoke(p, c); return;
                    }
                    if (m.getName().equals("displayClientMessage") && pt.length == 2
                            && pt[0] == Component.class && pt[1] == boolean.class) {
                        m.invoke(p, c, false); return;
                    }
                } catch (Throwable ignored) { }
            }
        }
        try {   // plano B: componente de chat do HUD
            if (mc.gui != null) {
                for (Method g : mc.gui.getClass().getMethods()) {
                    if (g.getParameterCount() == 0 && g.getReturnType().getSimpleName().equals("ChatComponent")) {
                        Object chat = g.invoke(mc.gui);
                        for (Method a : chat.getClass().getMethods()) {
                            if (a.getName().equals("addMessage") && a.getParameterCount() == 1
                                    && a.getParameterTypes()[0] == Component.class) { a.invoke(chat, c); return; }
                        }
                    }
                }
            }
        } catch (Throwable ignored) { }
        System.out.println("[Sorter] " + text);
    }

    private static Method quickMoveMethod;
    private static Object quickMoveConstant;

    /** Shift+clique no slot (QUICK_MOVE). Achamos o método pelos tipos: (int,int,int,enum,Player). */
    static void quickMove(Minecraft mc, int containerId, int slot, LocalPlayer p) throws Exception {
        Object gm = mc.gameMode;
        if (quickMoveMethod == null) {
            for (Method m : gm.getClass().getMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (t.length == 5 && t[0] == int.class && t[1] == int.class && t[2] == int.class
                        && t[3].isEnum() && t[4].isAssignableFrom(p.getClass())) {
                    for (Object k : t[3].getEnumConstants())
                        if (((Enum<?>) k).name().equals("QUICK_MOVE")) { quickMoveMethod = m; quickMoveConstant = k; }
                    if (quickMoveMethod != null) break;
                }
            }
            if (quickMoveMethod == null) throw new IllegalStateException("método de clique de inventário não encontrado");
        }
        quickMoveMethod.invoke(gm, containerId, slot, 0, quickMoveConstant, p);
    }
}
