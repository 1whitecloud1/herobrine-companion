package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueDiagnostics;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.Locale;

final class DesktopDialogueDebugCommands {
    private static final String PREFIX = "gui.herobrine_companion.desktop.dialogue.debug.";
    private DesktopDialogueDebugCommands() { }

    static LiteralArgumentBuilder<CommandSourceStack> commands() {
        var root = LiteralArgumentBuilder.<CommandSourceStack>literal("dialogue").executes(context -> report("status"));
        for (String action : new String[] { "on", "off", "clear", "status" })
            root.then(LiteralArgumentBuilder.<CommandSourceStack>literal(action).executes(context -> report(action)));
        return root;
    }

    private static int report(String action) {
        var session = DesktopPetController.get().dialogueSession();
        if (session == null) { message("unavailable"); return 0; }
        switch (action) {
            case "on" -> { session.diagnosticsEnabled(true); message("enabled"); }
            case "off" -> { session.diagnosticsEnabled(false); message("disabled"); return 1; }
            case "clear" -> { session.clearDiagnostics(); message("cleared"); return 1; }
            default -> { }
        }
        var snapshot = session.diagnostics();
        if (!snapshot.enabled()) { message("disabled"); return 1; }
        var budget = snapshot.budget();
        message("budget", Component.translatable("gui.herobrine_companion.desktop.awareness.mode."
                        + budget.mode().name().toLowerCase(Locale.ROOT)),
                budget.lines(), budget.lineLimit(), budget.requests(), budget.requestLimit(), budget.questions(),
                budget.cooldownSeconds(), budget.pauseSeconds(), budget.lowDisturbanceSeconds(), budget.reserved());
        snapshot.counts().entrySet().stream().sorted(Comparator
                .comparingInt((java.util.Map.Entry<DesktopDialogueDiagnostics.Counter, Long> entry) -> entry.getKey().kind().ordinal())
                .thenComparingInt(entry -> entry.getKey().reason().ordinal()))
                .forEach(entry -> message("counter", entry.getKey().kind().name(), entry.getKey().reason().name(), entry.getValue()));
        return 1;
    }

    private static void message(String key, Object... values) {
        Minecraft.getInstance().gui.getChat().addMessage(Component.translatable(PREFIX + key, values));
    }
}
