package com.whitecloud233.modid.herobrine_companion.network.ai;

import com.whitecloud233.modid.herobrine_companion.entity.dialogue.ActorDialogueManager;
import com.whitecloud233.modid.herobrine_companion.network.PacketDispatch;
import com.whitecloud233.modid.herobrine_companion.network.NetworkText;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class ActorDialogueResultPacket {
    private static final int MAX_REPLY_LENGTH = 4096;
    private final UUID jobId;
    private final String reply;

    public ActorDialogueResultPacket(UUID jobId, String reply) {
        this.jobId = jobId;
        this.reply = NetworkText.limit(reply, MAX_REPLY_LENGTH);
    }

    public ActorDialogueResultPacket(FriendlyByteBuf buf) {
        this.jobId = buf.readUUID();
        this.reply = buf.readUtf(MAX_REPLY_LENGTH);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.jobId);
        buf.writeUtf(this.reply, MAX_REPLY_LENGTH);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        PacketDispatch.enqueueServer(context, () -> {
            ServerPlayer sender = context.getSender();
            if (sender != null) {
                ActorDialogueManager.INSTANCE.handleGeneratedReply(sender, this.jobId, this.reply);
            }
        });
    }
}
