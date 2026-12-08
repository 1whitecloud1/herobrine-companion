package com.whitecloud233.modid.herobrine_companion.network;

import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.logic.quest.HeroQuestManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class RequestActionPacket {
    private final int entityId;
    private final int questId;
    private final Action action;

    public RequestActionPacket(int entityId, int questId, Action action) {
        this.entityId = entityId;
        this.questId = questId;
        this.action = action;
    }

    public RequestActionPacket(FriendlyByteBuf buf) {
        this.entityId = buf.readInt();
        this.questId = buf.readInt();
        int ordinal = buf.readVarInt();
        Action[] values = Action.values();
        this.action = ordinal >= 0 && ordinal < values.length ? values[ordinal] : Action.CANCEL;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(this.entityId);
        buf.writeInt(this.questId);
        buf.writeEnum(this.action);
    }

    public static void handle(RequestActionPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        PacketDispatch.enqueueServer(context, () -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                Entity entity = player.level().getEntity(packet.entityId);
                if (entity instanceof HeroEntity hero) {
                    if (com.whitecloud233.modid.herobrine_companion.desktop.DesktopPresence.locked(hero)) return;
                    if (packet.action == Action.ACCEPT) {
                        HeroQuestManager.startQuest(hero, player, packet.questId);
                    } else if (packet.action == Action.CANCEL) {
                        HeroQuestManager.cancelQuest(hero, player);
                    }
                }
            }
        });
    }

    public enum Action {
        ACCEPT,
        COMPLETE,
        CANCEL
    }
}