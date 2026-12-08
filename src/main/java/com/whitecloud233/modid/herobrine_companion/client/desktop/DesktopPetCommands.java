package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class DesktopPetCommands {
    private DesktopPetCommands() { }

    static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(LiteralArgumentBuilder.<CommandSourceStack>literal("hc_desktop")
                .executes(context -> { Minecraft.getInstance().tell(DesktopPetCommands::open); return 1; })
                .then(DesktopDialogueDebugCommands.commands())
                .then(LiteralArgumentBuilder.<CommandSourceStack>literal("recover").executes(context -> {
                    DesktopPetController.get().recoverPosition(); return 1;
                }))
                .then(LiteralArgumentBuilder.<CommandSourceStack>literal("return").executes(context -> {
                    DesktopPetController.get().requestReturn(); return 1;
                })));
    }

    private static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (!DesktopPetController.get().active()) {
            if (mc.player != null) mc.gui.getChat().addMessage(Component.translatable("message.herobrine_companion.desktop.stopped"));
            return;
        }
        mc.setScreen(new com.whitecloud233.modid.herobrine_companion.client.gui.DesktopPetScreen(mc.screen, -1));
    }
}
