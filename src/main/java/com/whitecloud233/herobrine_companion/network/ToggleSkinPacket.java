package com.whitecloud233.herobrine_companion.network;

import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.entity.logic.data.HeroWorldData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.nio.charset.StandardCharsets;

public class ToggleSkinPacket implements CustomPacketPayload {
    private static final int MAX_PAYLOAD_BYTES = 32767;
    public static final Type<ToggleSkinPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "toggle_skin"));

    public static final StreamCodec<FriendlyByteBuf, ToggleSkinPacket> STREAM_CODEC =
            StreamCodec.ofMember(ToggleSkinPacket::encode, ToggleSkinPacket::new);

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
        this.entityId = buf.readInt();
        this.skinVariant = buf.readInt();
        this.customSkinName = buf.readUtf();
        this.customSkinData = buf.readByteArray(MAX_PAYLOAD_BYTES);
    }

    /** Bound the complete 1.21.1 payload, including its resource identifier. */
    public static int maxCustomSkinBytes(String name) {
        String boundedName = NetworkText.requireBounded(name, 32767, "Custom skin name");
        int nameBytes = boundedName.getBytes(StandardCharsets.UTF_8).length;
        int typeBytes = TYPE.id().toString().getBytes(StandardCharsets.UTF_8).length;
        // NeoForge writes a resource identifier instead of Forge's numeric discriminator.
        // Both ints take eight bytes; a <=32767 byte array needs at most three length bytes.
        int available = MAX_PAYLOAD_BYTES - VarInt.getByteSize(typeBytes) - typeBytes
                - 8 - VarInt.getByteSize(nameBytes) - nameBytes - 3;
        if (available < 0) throw new IllegalArgumentException("Custom skin name exceeds the payload limit");
        return available;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(this.entityId);
        buf.writeInt(this.skinVariant);
        buf.writeUtf(this.customSkinName);
        buf.writeByteArray(this.customSkinData);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ToggleSkinPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Entity entity = player.level().getEntity(packet.entityId);
                if (entity instanceof HeroEntity hero) {
                    if (com.whitecloud233.herobrine_companion.desktop.DesktopPresence.locked(hero)) return;
                    hero.setSkinVariant(packet.skinVariant);
                    if (hero.getOwnerUUID() != null) {
                        HeroWorldData data = HeroWorldData.get(player.serverLevel());
                        if (packet.skinVariant == HeroEntity.SKIN_CUSTOM) {
                            data.setCustomSkinData(hero.getOwnerUUID(), packet.customSkinData);
                        } else {
                            data.setCustomSkinData(hero.getOwnerUUID(), new byte[0]);
                        }
                    }

                    if (packet.skinVariant == HeroEntity.SKIN_CUSTOM) {
                        hero.setCustomSkinName(packet.customSkinName);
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
