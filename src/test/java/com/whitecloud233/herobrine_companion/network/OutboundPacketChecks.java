package com.whitecloud233.herobrine_companion.network;

import com.whitecloud233.herobrine_companion.network.ai.ActorDialogueResultPacket;
import com.whitecloud233.herobrine_companion.network.ai.HeroCrossChatResultPacket;
import com.whitecloud233.herobrine_companion.network.ai.SendCrossChatHbMessagePacket;
import com.whitecloud233.herobrine_companion.network.ai.SendCrossChatMessagePacket;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Exercises the registered NeoForge stream codecs and the serverbound payload envelope. */
public final class OutboundPacketChecks {
    private static final UUID JOB = new UUID(1, 2);
    private static final List<String> failures = new ArrayList<>();
    private static int checks;

    public static void main(String[] args) {
        registerPayloads();
        check("long chat memory", () -> withBuffer(buf -> {
            AgentChatOutcomePacket.STREAM_CODEC.encode(buf, new AgentChatOutcomePacket("中".repeat(513), "答".repeat(1025), 1));
            equal("中".repeat(512), buf.readUtf(512));
            equal("答".repeat(1024), buf.readUtf(1024));
            equal(1, buf.readVarInt());
            consumed(buf);
        }));
        check("actor reply", () -> withBuffer(buf -> {
            ActorDialogueResultPacket.STREAM_CODEC.encode(buf, new ActorDialogueResultPacket(JOB, "答".repeat(4097)));
            equal(JOB, buf.readUUID());
            equal("答".repeat(4096), buf.readUtf(4096));
            consumed(buf);
        }));
        check("cross-chat reply", () -> withBuffer(buf -> {
            HeroCrossChatResultPacket.STREAM_CODEC.encode(buf, new HeroCrossChatResultPacket(JOB, "答".repeat(4097)));
            equal(JOB, buf.readUUID());
            equal("答".repeat(4096), buf.readUtf(4096));
            consumed(buf);
        }));
        check("cross-chat input", () -> withBuffer(buf -> {
            SendCrossChatMessagePacket.STREAM_CODEC.encode(buf, new SendCrossChatMessagePacket("中".repeat(513)));
            equal("中".repeat(512), buf.readUtf(512));
            consumed(buf);
        }));
        check("cross-chat hero input", () -> withBuffer(buf -> {
            SendCrossChatHbMessagePacket.STREAM_CODEC.encode(buf, new SendCrossChatHbMessagePacket("中".repeat(513)));
            equal("中".repeat(512), buf.readUtf(512));
            consumed(buf);
        }));
        check("emoji truncation", () -> withBuffer(buf -> {
            AgentChatOutcomePacket.STREAM_CODEC.encode(buf, new AgentChatOutcomePacket("a".repeat(511) + "😀!", "a".repeat(1023) + "😀!", 0));
            equal("a".repeat(511), buf.readUtf(512));
            equal("a".repeat(1023), buf.readUtf(1024));
            equal(0, buf.readVarInt());
            consumed(buf);
        }));
        check("normal memory wire format", () -> withBuffer(buf -> {
            AgentChatOutcomePacket.STREAM_CODEC.encode(buf, new AgentChatOutcomePacket("你好😀", "Hello", 0));
            equal("你好😀", buf.readUtf(512));
            equal("Hello", buf.readUtf(1024));
            equal(0, buf.readVarInt());
            consumed(buf);
        }));
        check("null memory", () -> withBuffer(buf -> {
            AgentChatOutcomePacket.STREAM_CODEC.encode(buf, new AgentChatOutcomePacket(null, null, 0));
            equal("", buf.readUtf(512));
            equal("", buf.readUtf(1024));
            equal(0, buf.readVarInt());
            consumed(buf);
        }));
        check("JSON kept intact", () -> withBuffer(buf -> {
            String json = "{\"text\":\"" + "中".repeat(2037) + "\"}";
            equal(2048, json.length());
            AgentRequestPacket.STREAM_CODEC.encode(buf, new AgentRequestPacket("tool", "hero_remember", json, JOB));
            equal("tool", buf.readUtf(16));
            equal("hero_remember", buf.readUtf(64));
            equal(json, buf.readUtf(2048));
            equal(JOB, buf.readUUID());
            consumed(buf);
        }));
        check("oversized JSON rejected before encoding", () -> rejects(() ->
                new AgentRequestPacket("tool", "hero_remember", "{\"text\":\"" + "a".repeat(2048) + "\"}", JOB)));
        check("oversized task route rejected before encoding", () -> rejects(() ->
                new AgentRequestPacket("task", "x".repeat(65), "{}", JOB)));
        check("skin packet accepted by NeoForge codec", () -> withBuffer(wire -> {
            byte[] image = new byte[30 * 1024];
            Arrays.fill(image, (byte) 17);
            ServerboundCustomPayloadPacket.STREAM_CODEC.encode(wire,
                    new ServerboundCustomPayloadPacket(new ToggleSkinPacket(42, 3, "中".repeat(256), image)));
            if (wire.readableBytes() > 32767) throw new AssertionError("Oversized payload");
            ServerboundCustomPayloadPacket decoded = ServerboundCustomPayloadPacket.STREAM_CODEC.decode(wire);
            consumed(wire);
            withBuffer(data -> {
                ToggleSkinPacket.STREAM_CODEC.encode(data, (ToggleSkinPacket) decoded.payload());
                equal(42, data.readInt());
                equal(3, data.readInt());
                equal("中".repeat(256), data.readUtf());
                if (!Arrays.equals(image, data.readByteArray())) throw new AssertionError("Skin bytes changed");
                consumed(data);
            });
        }));
        check("oversized skin rejected before encoding", () -> rejects(() ->
                new ToggleSkinPacket(42, 3, "skin.png", new byte[32768])));
        check("skin outgoing boundary including payload identifier", () -> withBuffer(wire -> {
            String name = "中😀".repeat(85);
            int maxBytes = ToggleSkinPacket.maxCustomSkinBytes(name);
            ServerboundCustomPayloadPacket.STREAM_CODEC.encode(wire,
                    new ServerboundCustomPayloadPacket(new ToggleSkinPacket(42, 3, name, new byte[maxBytes])));
            equal(32767, wire.readableBytes());
            equal(ToggleSkinPacket.TYPE, ServerboundCustomPayloadPacket.STREAM_CODEC.decode(wire).payload().type());
            consumed(wire);
            rejects(() -> new ToggleSkinPacket(42, 3, name, new byte[maxBytes + 1]));
        }));
        check("legacy skin at full payload body limit", () -> withBuffer(wire -> {
            // Older senders did not reserve the resource identifier in their size budget.
            wire.writeResourceLocation(ToggleSkinPacket.TYPE.id());
            wire.writeInt(42);
            wire.writeInt(3);
            wire.writeUtf("s");
            wire.writeByteArray(new byte[32754]);
            equal(ToggleSkinPacket.TYPE, ServerboundCustomPayloadPacket.STREAM_CODEC.decode(wire).payload().type());
            consumed(wire);
        }));
        check("oversized UTF-8 skin name rejected", () -> rejects(() ->
                new ToggleSkinPacket(42, 3, "中".repeat(12000), new byte[0])));
        check("all modified payloads round trip through registered serverbound codecs", () -> {
            List<CustomPacketPayload> packets = List.of(
                    new AgentChatOutcomePacket("中".repeat(513), "答".repeat(1025), 1),
                    new ActorDialogueResultPacket(JOB, "答".repeat(4097)),
                    new HeroCrossChatResultPacket(JOB, "答".repeat(4097)),
                    new SendCrossChatMessagePacket("中".repeat(513)),
                    new SendCrossChatHbMessagePacket("中".repeat(513)),
                    new AgentRequestPacket("tool", "hero_remember", "{}", JOB));
            for (CustomPacketPayload packet : packets) {
                withBuffer(wire -> withBuffer(reencoded -> {
                    ServerboundCustomPayloadPacket.STREAM_CODEC.encode(wire, new ServerboundCustomPayloadPacket(packet));
                    byte[] expected = new byte[wire.readableBytes()];
                    wire.getBytes(0, expected);
                    ServerboundCustomPayloadPacket decoded = ServerboundCustomPayloadPacket.STREAM_CODEC.decode(wire);
                    equal(packet.type(), decoded.payload().type());
                    consumed(wire);
                    ServerboundCustomPayloadPacket.STREAM_CODEC.encode(reencoded, decoded);
                    byte[] actual = new byte[reencoded.readableBytes()];
                    reencoded.readBytes(actual);
                    if (!Arrays.equals(expected, actual)) throw new AssertionError("Wire format changed: " + packet.type());
                }));
            }
        });
        failures.forEach(System.err::println);
        if (!failures.isEmpty()) throw new AssertionError(failures.size() + " of " + checks + " checks failed");
        System.out.println("OutboundPacketChecks: " + checks + " checks passed");
    }

    private static void registerPayloads() {
        PayloadRegistrar registrar = new PayloadRegistrar("outbound-checks");
        registrar.playToServer(AgentChatOutcomePacket.TYPE, AgentChatOutcomePacket.STREAM_CODEC, AgentChatOutcomePacket::handle);
        registrar.playToServer(ActorDialogueResultPacket.TYPE, ActorDialogueResultPacket.STREAM_CODEC, ActorDialogueResultPacket::handle);
        registrar.playToServer(HeroCrossChatResultPacket.TYPE, HeroCrossChatResultPacket.STREAM_CODEC, HeroCrossChatResultPacket::handle);
        registrar.playToServer(SendCrossChatMessagePacket.TYPE, SendCrossChatMessagePacket.STREAM_CODEC, SendCrossChatMessagePacket::handle);
        registrar.playToServer(SendCrossChatHbMessagePacket.TYPE, SendCrossChatHbMessagePacket.STREAM_CODEC, SendCrossChatHbMessagePacket::handle);
        registrar.playToServer(AgentRequestPacket.TYPE, AgentRequestPacket.STREAM_CODEC, AgentRequestPacket::handle);
        registrar.playToServer(ToggleSkinPacket.TYPE, ToggleSkinPacket.STREAM_CODEC, ToggleSkinPacket::handle);
    }

    private static void check(String name, Runnable action) {
        checks++;
        try { action.run(); }
        catch (Exception | AssertionError error) { failures.add(name + ": " + error); }
    }

    private static void withBuffer(Consumer<FriendlyByteBuf> action) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try { action.accept(buffer); }
        finally { buffer.release(); }
    }

    private static void rejects(Runnable action) {
        try { action.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Expected rejection before packet encoding");
    }

    private static void consumed(FriendlyByteBuf buffer) {
        if (buffer.isReadable()) throw new AssertionError("Trailing bytes");
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Round trip changed the field");
    }
}
