package com.whitecloud233.herobrine_companion.network.echo;

import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.combat.echo.EchoBowServer;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Direction-checked NeoForge payloads. Damage and targets are always derived by the server. */
@EventBusSubscriber(modid = HerobrineCompanion.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class EchoBowNetwork {
    private EchoBowNetwork() { }
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("echo_bow_1");
        registrar.playToServer(Click.TYPE, Click.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) EchoBowServer.click(player);
        });
        registrar.playToClient(Action.TYPE, Action.CODEC, (packet, context) -> ClientDelivery.action(packet));
        registrar.playToClient(Effect.TYPE, Effect.CODEC, (packet, context) -> ClientDelivery.effect(packet));
    }
    public static void click() { PacketDistributor.sendToServer(new Click()); }
    public static void send(ServerPlayer player, CustomPacketPayload packet) { PacketDistributor.sendToPlayer(player, packet); }
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, path));
    }
    public record Click() implements CustomPacketPayload {
        public static final Type<Click> TYPE = id("echo_bow_click");
        public static final StreamCodec<FriendlyByteBuf, Click> CODEC = StreamCodec.unit(new Click());
        @Override public Type<Click> type() { return TYPE; }
    }
    public record Action(ResourceLocation dimension, UUID playerId, int entityId, int clip, long serial,
                         long startTick, long serverTick, float facing, int targetId) implements CustomPacketPayload {
        public static final Type<Action> TYPE = id("echo_bow_action");
        public static final StreamCodec<FriendlyByteBuf, Action> CODEC = StreamCodec.ofMember(Action::encode, Action::new);
        public Action(FriendlyByteBuf b) {
            this(b.readResourceLocation(), b.readUUID(), b.readVarInt(), b.readByte(), b.readVarLong(),
                    b.readLong(), b.readLong(), b.readFloat(), b.readVarInt());
        }
        public void encode(FriendlyByteBuf b) {
            b.writeResourceLocation(dimension); b.writeUUID(playerId); b.writeVarInt(entityId); b.writeByte(clip);
            b.writeVarLong(serial); b.writeLong(startTick); b.writeLong(serverTick); b.writeFloat(facing); b.writeVarInt(targetId);
        }
        @Override public Type<Action> type() { return TYPE; }
    }
    /** kind: 0 release, 1 impact, 2 landing; dimensions reject stale packets after a world change. */
    public record Effect(ResourceLocation dimension, Vec3 position, Vec3 direction, int generation, int kind, float radius) implements CustomPacketPayload {
        public static final Type<Effect> TYPE = id("echo_bow_effect");
        public static final StreamCodec<FriendlyByteBuf, Effect> CODEC = StreamCodec.ofMember(Effect::encode, Effect::new);
        public Effect(FriendlyByteBuf b) {
            this(b.readResourceLocation(), readVector(b), readVector(b), b.readByte(), b.readByte(), b.readFloat());
        }
        public void encode(FriendlyByteBuf b) {
            b.writeResourceLocation(dimension); writeVector(b, position); writeVector(b, direction);
            b.writeByte(generation); b.writeByte(kind); b.writeFloat(radius);
        }
        @Override public Type<Effect> type() { return TYPE; }
    }
    /** Never initialized or invoked by a dedicated server. */
    private static final class ClientDelivery {
        static void action(Action packet) { com.whitecloud233.herobrine_companion.client.echo.EchoBowClientState.receive(packet); }
        static void effect(Effect packet) { com.whitecloud233.herobrine_companion.client.echo.EchoBowEffects.receive(packet); }
    }
    private static Vec3 readVector(FriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }
    private static void writeVector(FriendlyByteBuf b, Vec3 v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
}
