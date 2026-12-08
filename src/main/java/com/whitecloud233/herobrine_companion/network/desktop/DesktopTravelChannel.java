package com.whitecloud233.herobrine_companion.network.desktop;

import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.desktop.DesktopDepartureService;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Optional capability; it does not change the main payload protocol or require old peers to support travel. */
@EventBusSubscriber(modid = HerobrineCompanion.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class DesktopTravelChannel {
    public static final DesktopTravelChannel INSTANCE = new DesktopTravelChannel();
    public static final int REQUEST = 0, COMMIT = 1, HEARTBEAT = 2, RETURN = 3;
    public static final int PREPARED = 0, DEPARTED = 1, RETURNED = 2, REJECTED = 3;
    private DesktopTravelChannel() { }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("desktop_travel_1").optional();
        registrar.playToServer(Request.TYPE, Request.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) DesktopDepartureService.handle(player, packet);
        });
        registrar.playToClient(Status.TYPE, Status.CODEC, (packet, context) -> ClientDelivery.accept(packet));
    }
    public boolean remoteSupports(Connection connection) {
        return connection != null && net.neoforged.neoforge.network.registration.NetworkRegistry.hasChannel(connection, null, Status.TYPE.id());
    }
    public void sendToServer(Request packet) { PacketDistributor.sendToServer(packet); }
    public void sendToPlayer(ServerPlayer player, Status packet) { PacketDistributor.sendToPlayer(player, packet); }
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, path));
    }
    public record Request(int action, int entityId, UUID token) implements CustomPacketPayload {
        public static final Type<Request> TYPE = id("desktop_travel_request");
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(Request::encode, Request::new);
        public Request(FriendlyByteBuf buffer) { this(buffer.readVarInt(), buffer.readInt(), buffer.readUUID()); }
        public void encode(FriendlyByteBuf buffer) { buffer.writeVarInt(action); buffer.writeInt(entityId); buffer.writeUUID(token); }
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Status(int state, UUID token, UUID hero, String reason) implements CustomPacketPayload {
        public static final Type<Status> TYPE = id("desktop_travel_status");
        public static final StreamCodec<FriendlyByteBuf, Status> CODEC = StreamCodec.ofMember(Status::encode, Status::new);
        public Status(FriendlyByteBuf buffer) { this(buffer.readVarInt(), buffer.readUUID(), buffer.readUUID(), buffer.readUtf(64)); }
        public void encode(FriendlyByteBuf buffer) { buffer.writeVarInt(state); buffer.writeUUID(token); buffer.writeUUID(hero); buffer.writeUtf(reason, 64); }
        @Override public Type<Status> type() { return TYPE; }
    }
    private static final class ClientDelivery {
        private static void accept(Status packet) {
            com.whitecloud233.herobrine_companion.client.desktop.DesktopPetController.get().travelStatus(packet);
        }
    }
}
