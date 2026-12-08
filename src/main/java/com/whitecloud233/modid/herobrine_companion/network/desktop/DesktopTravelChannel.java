package com.whitecloud233.modid.herobrine_companion.network.desktop;

import com.whitecloud233.modid.herobrine_companion.desktop.DesktopDepartureService;
import com.whitecloud233.modid.herobrine_companion.network.OptionalChannel;
import com.whitecloud233.modid.herobrine_companion.network.PacketDispatch;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;

import java.util.UUID;

public final class DesktopTravelChannel extends OptionalChannel {
    public static final DesktopTravelChannel INSTANCE = new DesktopTravelChannel();
    public static final int REQUEST = 0, COMMIT = 1, HEARTBEAT = 2, RETURN = 3;
    public static final int PREPARED = 0, DEPARTED = 1, RETURNED = 2, REJECTED = 3;
    private boolean registered;

    private DesktopTravelChannel() { super("desktop_travel", "1"); }

    public static void register() {
        if (INSTANCE.registered) return;
        INSTANCE.registered = true;
        INSTANCE.registerMessage(0, Request.class, Request::encode, Request::new, (packet, context) -> {
            PacketDispatch.enqueueServer(context.get(), () -> {
                var sender = context.get().getSender();
                if (sender != null) DesktopDepartureService.handle(sender, packet);
            });
        }, NetworkDirection.PLAY_TO_SERVER);
        INSTANCE.registerMessage(1, Status.class, Status::encode, Status::new, (packet, context) -> {
            PacketDispatch.enqueueClient(context.get(), () -> com.whitecloud233.modid.herobrine_companion.network.NetworkClientBridge.acceptDesktopTravel(packet));
        }, NetworkDirection.PLAY_TO_CLIENT);
    }

    public record Request(int action, int entityId, UUID token) {
        public Request(FriendlyByteBuf buffer) { this(buffer.readVarInt(), buffer.readInt(), buffer.readUUID()); }
        public void encode(FriendlyByteBuf buffer) { buffer.writeVarInt(action); buffer.writeInt(entityId); buffer.writeUUID(token); }
    }

    public record Status(int state, UUID token, UUID hero, String reason) {
        public Status(FriendlyByteBuf buffer) { this(buffer.readVarInt(), buffer.readUUID(), buffer.readUUID(), buffer.readUtf(64)); }
        public void encode(FriendlyByteBuf buffer) { buffer.writeVarInt(state); buffer.writeUUID(token); buffer.writeUUID(hero); buffer.writeUtf(reason, 64); }
    }
}
