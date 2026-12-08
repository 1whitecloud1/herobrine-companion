package com.whitecloud233.modid.herobrine_companion.network.echo;

import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoBowServer;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Direction-checked wire format; client classes are resolved only on a physical client. */
@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EchoBowNetwork {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(HerobrineCompanion.MODID, "echo_bow"), () -> "1", "1"::equals, "1"::equals);
    private EchoBowNetwork() { }
    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            CHANNEL.registerMessage(0, Click.class, Click::encode, Click::new, Click::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
            CHANNEL.registerMessage(1, Action.class, Action::encode, Action::new, Action::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(2, Effect.class, Effect::encode, Effect::new, Effect::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        });
    }
    public static void click() { CHANNEL.sendToServer(new Click()); }
    public static void send(ServerPlayer player, Object packet) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet); }

    public record Click() {
        public Click(FriendlyByteBuf b) { this(); }
        public void encode(FriendlyByteBuf b) { }
        public void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> { if (context.getSender() != null) EchoBowServer.click(context.getSender()); });
            context.setPacketHandled(true);
        }
    }
    public record Action(ResourceLocation dimension, UUID playerId, int entityId, int clip, long serial,
                         long startTick, long serverTick, float facing, int targetId) {
        public Action(FriendlyByteBuf b) {
            this(b.readResourceLocation(), b.readUUID(), b.readVarInt(), b.readByte(), b.readVarLong(),
                    b.readLong(), b.readLong(), b.readFloat(), b.readVarInt());
        }
        public void encode(FriendlyByteBuf b) {
            b.writeResourceLocation(dimension); b.writeUUID(playerId); b.writeVarInt(entityId); b.writeByte(clip);
            b.writeVarLong(serial); b.writeLong(startTick); b.writeLong(serverTick); b.writeFloat(facing); b.writeVarInt(targetId);
        }
        public void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.whitecloud233.modid.herobrine_companion.client.echo.EchoBowClientState.receive(this)));
            context.setPacketHandled(true);
        }
    }
    /** kind: 0 release, 1 impact, 2 landing; dimensions prevent late packets leaking across worlds. */
    public record Effect(ResourceLocation dimension, Vec3 position, Vec3 direction, int generation, int kind, float radius) {
        public Effect(FriendlyByteBuf b) {
            this(b.readResourceLocation(), readVector(b), readVector(b), b.readByte(), b.readByte(), b.readFloat());
        }
        public void encode(FriendlyByteBuf b) {
            b.writeResourceLocation(dimension); writeVector(b, position); writeVector(b, direction);
            b.writeByte(generation); b.writeByte(kind); b.writeFloat(radius);
        }
        public void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.whitecloud233.modid.herobrine_companion.client.echo.EchoBowEffects.receive(this)));
            context.setPacketHandled(true);
        }
    }
    private static Vec3 readVector(FriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }
    private static void writeVector(FriendlyByteBuf b, Vec3 v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
}
