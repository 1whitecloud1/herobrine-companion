package com.whitecloud233.desktoptest;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopFxDirector;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionState;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopAvatar;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopRenderPass;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Arrays;

final class DesktopAnimationSmoke {
    private DesktopAnimationSmoke() { }

    static void verify(HeroEntity hero) throws Exception {
        ItemStack helmet = hero.getItemBySlot(EquipmentSlot.HEAD).copy();
        ItemStack hand = hero.getItemBySlot(EquipmentSlot.MAINHAND).copy();
        hero.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        try (DesktopAvatar avatar = DesktopAvatar.capture(hero); DesktopRenderPass pass = new DesktopRenderPass();
             LatestFrameMailbox frames = new LatestFrameMailbox(384)) {
            DesktopPose baseline = new DesktopPose(2, 0, false, 0, 0, 0, false);
            int[] idle = DesktopAppearanceSmoke.render(pass, avatar, frames, baseline, "action-idle.png");
            var fx = new DesktopFxDirector(new java.util.Random(12), () -> 12);
            fx.apply(.05, baseline.action(new DesktopActionState(DesktopAction.KNOCK, .5F)), 0, 0, 0, false, false);
            var residual = fx.apply(.05, baseline, 0, 0, 0, false, false);
            int[] cracked = DesktopAppearanceSmoke.render(pass, avatar, frames, residual, "glass-residual.png");
            require(!Arrays.equals(cracked, idle), "The glass pattern must remain visible after the knock");
            require(fx.wipeCracks(), "The residual glass accepts a wipe");
            for (int i = 0; i < 6; i++) residual = fx.apply(.1, baseline, 0, 0, 0, false, false);
            int[] healed = DesktopAppearanceSmoke.render(pass, avatar, frames, residual, "glass-healed.png");
            require(Arrays.equals(healed, idle), "Welding removes the last crack from the rendered canvas");
            java.util.List<String> clipped = new java.util.ArrayList<>();
            java.util.List<DesktopAction> actions = DesktopAction.ANIMATED;
            for (DesktopAction action : actions) {
                int[] first = null;
                for (int phase = 1; phase <= 3; phase++) {
                    DesktopPose pose = baseline.action(new DesktopActionState(action, phase * .2F));
                    int[] pixels = DesktopAppearanceSmoke.render(pass, avatar, frames, pose, "action-" + action.key() + "-" + phase + ".png");
                    require(!Arrays.equals(pixels, idle), "Desktop action has no visible change: " + action);
                    if (first != null) require(!Arrays.equals(first, pixels), "Desktop action is a frozen pose: " + action);
                    first = pixels;
                    if (!clearEdges(pixels, frames.size())) clipped.add(action + "@" + phase);
                }
            }
            for (int phase = 1; phase <= 3; phase++) {
                DesktopPose pose = baseline.action(new DesktopActionState(DesktopAction.LAND, phase * .2F));
                DesktopAppearanceSmoke.render(pass, avatar, frames, pose, "action-land-" + phase + ".png");
            }
            DesktopAppearanceSmoke.render(pass, avatar, frames,
                    new DesktopPose(2, 0, false, 0, 0, 0, true), "action-drag.png");
            int[] previousSeat = null;
            for (int phase = 1; phase <= 3; phase++) {
                DesktopPose pose = new DesktopPose(phase, 0, false, 20, 0, 0, false).sitting(1);
                int[] pixels = DesktopAppearanceSmoke.render(pass, avatar, frames, pose, "window-seat-" + phase + ".png");
                require(!Arrays.equals(pixels, idle), "Window sitting has no visible pose");
                if (previousSeat != null) require(!Arrays.equals(previousSeat, pixels), "Seated legs do not swing");
                previousSeat = pixels;
                if (!clearEdges(pixels, frames.size())) clipped.add("SITTING@" + phase);
            }
            DesktopAppearanceSmoke.render(pass, avatar, frames,
                    baseline.sitting(1).action(new DesktopActionState(DesktopAction.HEAD_PAT, .4F)), "window-seat-head-pat.png");
            DesktopAppearanceSmoke.render(pass, avatar, frames,
                    baseline.sitting(1).action(new DesktopActionState(DesktopAction.GAME_WINDOW_PEEK, .4F)), "window-seat-game-peek.png");
            hero.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            hero.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            try (DesktopAvatar bare = DesktopAvatar.capture(hero)) {
                for (float facing : new float[]{75, -75}) {
                    DesktopPose pose = new DesktopPose(2, 0, false, facing, 0, 0, false).sitting(1)
                            .action(new DesktopActionState(DesktopAction.THINK, .45F));
                    int[] pixels = DesktopAppearanceSmoke.render(pass, bare, frames, pose,
                            facing > 0 ? "joints-right.png" : "joints-left.png");
                    if (!clearEdges(pixels, frames.size())) clipped.add("JOINTS@" + facing);
                }
            }
            require(clipped.isEmpty(), "Desktop actions clipped by their canvas: " + clipped);
        } finally {
            hero.setItemSlot(EquipmentSlot.HEAD, helmet);
            hero.setItemSlot(EquipmentSlot.MAINHAND, hand);
        }
    }

    private static boolean clearEdges(int[] pixels, int size) {
        for (int i = 0; i < size; i++) {
            if ((pixels[i] >>> 24) != 0 || (pixels[(size - 1) * size + i] >>> 24) != 0
                    || (pixels[i * size] >>> 24) != 0 || (pixels[i * size + size - 1] >>> 24) != 0) return false;
        }
        return true;
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
