package com.example.sorter;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.command.Command;
import baritone.api.command.argument.IArgConsumer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Registra "sorter" no sistema de comandos do Baritone para que "#sorter ..." funcione nativamente.
 * Os nomes usados (Command(IBaritone,String...), ICommand.execute/tabComplete/getShortDesc/getLongDesc,
 * IArgConsumer.hasAny/getString, getCommandManager().getRegistry().register) foram conferidos
 * dentro do jar baritone-meteor-26_3.jar.
 */
public final class BaritoneCommandBridge {
    private BaritoneCommandBridge() {}

    public static void tryRegister() {
        if (!Navigation.available()) return;
        try {
            IBaritone b = BaritoneAPI.getProvider().getPrimaryBaritone();
            b.getCommandManager().getRegistry().register(new SorterBaritoneCommand(b));
            SorterMod.say("Integrado ao Baritone: use #sorter help (ou /sorter).");
        } catch (Throwable t) {
            SorterMod.say("Não consegui registrar #sorter no Baritone (" + t.getClass().getSimpleName()
                    + "). Veja o log do jogo.");
        }
    }

    static final class SorterBaritoneCommand extends Command {
        SorterBaritoneCommand(IBaritone baritone) { super(baritone, "sorter"); }

        @Override
        public void execute(String label, IArgConsumer args) {
            List<String> parts = new ArrayList<>();
            while (args.hasAny()) parts.add(args.getString());
            SorterCommands.run(parts);
        }

        @Override
        public Stream<String> tabComplete(String label, IArgConsumer args) {
            return SorterCommands.NAMES.stream();
        }

        @Override
        public String getShortDesc() { return "Organiza baús próximos por categoria."; }

        @Override
        public List<String> getLongDesc() {
            return List.of("Uso: #sorter <start|stop|scan|radius|status|category|whitelist|...>",
                    "Veja '#sorter help' para a lista completa.");
        }
    }
}
