package com.whitecloud233.modid.herobrine_companion.network.ai;

import com.whitecloud233.modid.herobrine_companion.entity.logic.data.HeroCrossChatManager;
import com.whitecloud233.modid.herobrine_companion.network.PacketDispatch;
import com.whitecloud233.modid.herobrine_companion.network.NetworkText;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SendCrossChatMessagePacket {
    private static final int MAX_MESSAGE_LENGTH = 512;
    private final String message;

    public SendCrossChatMessagePacket(String message) {
        this.message = NetworkText.limit(message, MAX_MESSAGE_LENGTH);
    }

    public SendCrossChatMessagePacket(FriendlyByteBuf buf) {
        this.message = buf.readUtf(MAX_MESSAGE_LENGTH);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(this.message, MAX_MESSAGE_LENGTH);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        PacketDispatch.enqueueServer(context, () -> {
            ServerPlayer sender = context.getSender();
            if (sender != null) {
                HeroCrossChatManager.INSTANCE.sendPlayerMessage(sender, this.message);
            }
        });
    }
}

