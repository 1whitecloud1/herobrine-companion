package com.whitecloud233.desktoptest;

import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopAvatar;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopRenderPass;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import io.wispforest.accessories.api.AccessoriesCapability;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;

final class DesktopAccessoriesSmoke {
    private DesktopAccessoriesSmoke() { }

    static void verify(HeroEntity source) throws Exception {
        var capability = AccessoriesCapability.get(source);
        require(capability != null, "Hero accessory capability is missing");
        var slot = capability.getContainers().get("hat");
        require(slot != null && slot.getSize() > 0, "Hero hat slot is missing");
        ItemStack previous = slot.getAccessories().getItem(0).copy();
        ItemStack previousCosmetic = slot.getCosmeticAccessories().getItem(0).copy();
        boolean previousRender = slot.shouldRender(0);
        try (DesktopRenderPass pass = new DesktopRenderPass(); LatestFrameMailbox frames = new LatestFrameMailbox(384)) {
            slot.getAccessories().setItem(0, ItemStack.EMPTY);
            slot.getCosmeticAccessories().setItem(0, ItemStack.EMPTY);
            slot.renderOptions().set(0, true);
            int[] bare;
            try (DesktopAvatar avatar = DesktopAvatar.capture(source)) {
                bare = DesktopAppearanceSmoke.render(pass, avatar, frames, "accessory-bare.png");
            }
            var hat = ForgeRegistries.ITEMS.getValue(new ResourceLocation("simplehats", "tophat"));
            require(hat != null, "Offline hat fixture is unavailable");
            slot.getCosmeticAccessories().setItem(0, new ItemStack(hat));
            try (DesktopAvatar avatar = DesktopAvatar.capture(source)) {
                slot.getCosmeticAccessories().setItem(0, ItemStack.EMPTY);
                var previewSlot = AccessoriesCapability.get(avatar.entity()).getContainers().get("hat");
                require(previewSlot.getCosmeticAccessories().getItem(0).is(hat), "Cosmetic hat inventory must survive the snapshot");
                int[] dressed = DesktopAppearanceSmoke.render(pass, avatar, frames, "accessory-hat.png");
                require(!Arrays.equals(bare, dressed), "Inherited hat must be visible in desktop rendering");
                previewSlot.renderOptions().set(0, false);
                int[] hidden = DesktopAppearanceSmoke.render(pass, avatar, frames, "accessory-hidden.png");
                require(Arrays.equals(bare, hidden), "Accessory visibility must be respected");
            }
        } finally {
            slot.getAccessories().setItem(0, previous);
            slot.getCosmeticAccessories().setItem(0, previousCosmetic);
            slot.renderOptions().set(0, previousRender);
        }
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
