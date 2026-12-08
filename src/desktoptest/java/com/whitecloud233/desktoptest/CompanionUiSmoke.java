package com.whitecloud233.desktoptest;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.whitecloud233.herobrine_companion.client.gui.CompanionAccessScreen;
import com.whitecloud233.herobrine_companion.client.gui.CompanionCaptureScreen;
import com.whitecloud233.herobrine_companion.client.gui.CompanionSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import org.joml.Matrix4f;

import java.nio.file.Files;
import java.nio.file.Path;

final class CompanionUiSmoke {
    private CompanionUiSmoke() { }

    static void render() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        Path output = Path.of(System.getProperty("desktop.pet.smoke.output"));
        Files.createDirectories(output);
        Screen[] screens = {new CompanionSettingsScreen(null), new CompanionAccessScreen(null), new CompanionCaptureScreen(null),
                new com.whitecloud233.herobrine_companion.client.gui.DesktopPetScreen(null, -1),
                new com.whitecloud233.herobrine_companion.client.gui.DesktopAwarenessSettingsScreen(null),
                new com.whitecloud233.herobrine_companion.client.gui.DesktopAwarenessConsentScreen(null, () -> { }),
                new com.whitecloud233.herobrine_companion.client.gui.DesktopDialogueSettingsScreen(null)};
        String[] names = {"companion-settings", "companion-access", "companion-capture", "desktop-controls", "desktop-awareness-settings", "desktop-awareness-consent", "desktop-dialogue-settings"};
        for (int i = 0; i < screens.length; i++) {
            for (int height : new int[]{240, 360}) {
                Screen screen = screens[i];
                int width = 480;
                screen.init(mc, width, height);
                for (var child : screen.children()) if (child instanceof AbstractWidget widget) {
                    if (widget.getX() < 0 || widget.getY() < 0 || widget.getX() + widget.getWidth() > width || widget.getY() + widget.getHeight() > height)
                        throw new AssertionError("Offscreen companion control: " + widget.getMessage().getString());
                }
                if (screen instanceof com.whitecloud233.herobrine_companion.client.gui.DesktopPetScreen) {
                    var controls = screen.children().stream().filter(AbstractWidget.class::isInstance)
                            .map(AbstractWidget.class::cast).toList();
                    for (int a = 0; a < controls.size(); a++) for (int b = a + 1; b < controls.size(); b++) {
                        var first = controls.get(a);
                        var second = controls.get(b);
                        if (first.getX() < second.getX() + second.getWidth() && second.getX() < first.getX() + first.getWidth()
                                && first.getY() < second.getY() + second.getHeight() && second.getY() < first.getY() + first.getHeight())
                            throw new AssertionError("Overlapping desktop controls at height " + height + ": "
                                    + first.getMessage().getString() + " / " + second.getMessage().getString());
                    }
                }
                TextureTarget target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
                Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
                var sorting = RenderSystem.getVertexSorting();
                RenderSystem.getModelViewStack().pushMatrix();
                try {
                    target.setClearColor(0, 0, 0, 0); target.clear(Minecraft.ON_OSX); target.bindWrite(true);
                    RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, width, height, 0, 1000, 21000), VertexSorting.ORTHOGRAPHIC_Z);
                    RenderSystem.getModelViewStack().identity(); RenderSystem.getModelViewStack().translate(0, 0, -11000); RenderSystem.applyModelViewMatrix();
                    GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
                    screen.render(graphics, -1, -1, 0);
                    graphics.flush();
                    try (var image = Screenshot.takeScreenshot(target)) { image.writeToFile(output.resolve(names[i] + "-" + height + ".png")); }
                } finally {
                    target.destroyBuffers();
                    RenderSystem.getModelViewStack().popMatrix(); RenderSystem.applyModelViewMatrix();
                    RenderSystem.setProjectionMatrix(projection, sorting);
                    mc.getMainRenderTarget().bindWrite(true);
                    screen.removed();
                }
            }
        }
    }
}
