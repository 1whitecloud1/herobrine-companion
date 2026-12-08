package com.whitecloud233.modid.herobrine_companion.network;

import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.logic.data.HeroWorldData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;

public class ToggleSkinPacket {
    private static final int MAX_PAYLOAD_BYTES = 32767;
    private final int entityId;
    private final int skinVariant;
    private final String customSkinName;
    private final byte[] customSkinData;

    public ToggleSkinPacket(int entityId, int skinVariant) {
        this(entityId, skinVariant, "", new byte[0]);
    }

    public ToggleSkinPacket(int entityId, int skinVariant, String customSkinName) {
        this(entityId, skinVariant, customSkinName, new byte[0]);
    }

    public ToggleSkinPacket(int entityId, int skinVariant, String customSkinName, byte[] customSkinData) {
        this.entityId = entityId;
        this.skinVariant = skinVariant;
        this.customSkinName = NetworkText.requireBounded(customSkinName, 32767, "Custom skin name");
        this.customSkinData = customSkinData != null ? customSkinData : new byte[0];
        if (this.customSkinData.length > maxCustomSkinBytes(this.customSkinName)) {
            throw new IllegalArgumentException("Custom skin exceeds the serverbound payload limit");
        }
    }

    public ToggleSkinPacket(FriendlyByteBuf buf) {
        // The vanilla envelope already enforces 32767 bytes. Do not impose the
        // outgoing worst-case discriminator reserve on valid older clients.
        this.entityId = buf.readInt();
        this.skinVariant = buf.readInt();
        this.customSkinName = buf.readUtf();
        this.customSkinData = buf.readByteArray(MAX_PAYLOAD_BYTES);
    }

    /** Reserve the channel discriminator, both ints, and both length prefixes. */
    public static int maxCustomSkinBytes(String name) {
        String boundedName = NetworkText.requireBounded(name, 32767, "Custom skin name");
        int nameBytes = boundedName.getBytes(StandardCharsets.UTF_8).length;
        // Any registered discriminator fits five bytes; a <=32767 byte array needs at most three.
        int available = MAX_PAYLOAD_BYTES - 5 - 8 - FriendlyByteBuf.getVarIntSize(nameBytes) - nameBytes - 3;
        if (available < 0) throw new IllegalArgumentException("Custom skin name exceeds the payload limit");
        return available;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(this.entityId);
        buf.writeInt(this.skinVariant);
        buf.writeUtf(this.customSkinName);
        buf.writeByteArray(this.customSkinData);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        PacketDispatch.enqueueServer(context, () -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                Entity entity = player.level().getEntity(this.entityId);
                if (entity instanceof HeroEntity hero) {
                    if (com.whitecloud233.modid.herobrine_companion.desktop.DesktopPresence.locked(hero)) return;
                    hero.setSkinVariant(this.skinVariant);
                    if (hero.getOwnerUUID() != null) {
                        HeroWorldData data = HeroWorldData.get(player.serverLevel());
                        if (this.skinVariant == HeroEntity.SKIN_CUSTOM) {
                            data.setCustomSkinData(hero.getOwnerUUID(), this.customSkinData);
                        } else {
                            data.setCustomSkinData(hero.getOwnerUUID(), new byte[0]);
                        }
                    }

                    if (this.skinVariant == HeroEntity.SKIN_CUSTOM) {
                        hero.setCustomSkinName(this.customSkinName);
                    } else {
                        hero.setCustomSkinName("");
                    }

                    PacketHandler.sendToTracking(new SyncHeroCosmeticsPacket(hero), hero);
                    PacketHandler.sendToPlayer(new SyncHeroCosmeticsPacket(hero), player);
                }
            }
        });
    }
}
