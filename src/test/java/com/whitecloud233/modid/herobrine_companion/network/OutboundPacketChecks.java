package com.whitecloud233.modid.herobrine_companion.network;

import com.whitecloud233.modid.herobrine_companion.network.ai.ActorDialogueResultPacket;
import com.whitecloud233.modid.herobrine_companion.network.ai.HeroCrossChatResultPacket;
import com.whitecloud233.modid.herobrine_companion.network.ai.SendCrossChatHbMessagePacket;
import com.whitecloud233.modid.herobrine_companion.network.ai.SendCrossChatMessagePacket;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Uses Minecraft's actual UTF codec and custom-payload decoder, without starting a game. */
public final class OutboundPacketChecks {
    private static final UUID JOB = new UUID(1, 2);
    private static final List<String> failures = new ArrayList<>();
    private static int checks;

    public static void main(String[] args) {
        check("long chat memory", () -> withBuffer(buf -> {
            new AgentChatOutcomePacket("中".repeat(513), "答".repeat(1025), 1).encode(buf);
            equal("中".repeat(512), buf.readUtf(512));
            equal("答".repeat(1024), buf.readUtf(1024));
            equal(1, buf.readVarInt());
            consumed(buf);
        }));
        check("actor reply", () -> withBuffer(buf -> {
            new ActorDialogueResultPacket(JOB, "答".repeat(4097)).encode(buf);
            equal(JOB, buf.readUUID());
            equal("答".repeat(4096), buf.readUtf(4096));
            consumed(buf);
        }));
        check("cross-chat reply", () -> withBuffer(buf -> {
            new HeroCrossChatResultPacket(JOB, "答".repeat(4097)).encode(buf);
            equal(JOB, buf.readUUID());
            equal("答".repeat(4096), buf.readUtf(4096));
            consumed(buf);
        }));
        check("cross-chat input", () -> withBuffer(buf -> {
            new SendCrossChatMessagePacket("中".repeat(513)).encode(buf);
            equal("中".repeat(512), buf.readUtf(512));
            consumed(buf);
        }));
        check("cross-chat hero input", () -> withBuffer(buf -> {
            new SendCrossChatHbMessagePacket("中".repeat(513)).encode(buf);
            equal("中".repeat(512), buf.readUtf(512));
            consumed(buf);
        }));
        check("emoji truncation", () -> withBuffer(buf -> {
            new AgentChatOutcomePacket("a".repeat(511) + "😀!", "a".repeat(1023) + "😀!", 0).encode(buf);
            equal("a".repeat(511), buf.readUtf(512));
            equal("a".repeat(1023), buf.readUtf(1024));
            equal(0, buf.readVarInt());
            consumed(buf);
        }));
        check("normal memory wire format", () -> withBuffer(buf -> {
            new AgentChatOutcomePacket("你好😀", "Hello", 0).encode(buf);
            equal("你好😀", buf.readUtf(512));
            equal("Hello", buf.readUtf(1024));
            equal(0, buf.readVarInt());
            consumed(buf);
        }));
        check("null memory", () -> withBuffer(buf -> {
            new AgentChatOutcomePacket(null, null, 0).encode(buf);
            equal("", buf.readUtf(512));
            equal("", buf.readUtf(1024));
            equal(0, buf.readVarInt());
            consumed(buf);
        }));
        check("JSON kept intact", () -> withBuffer(buf -> {
            String json = "{\"text\":\"" + "中".repeat(2037) + "\"}";
            equal(2048, json.length());
            new AgentRequestPacket("tool", "hero_remember", json, JOB).encode(buf);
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
        check("skin packet accepted by vanilla decoder", () -> withBuffer(wire -> {
            byte[] image = new byte[30 * 1024];
            Arrays.fill(image, (byte) 17);
            withBuffer(payload -> {
                payload.writeVarInt(10);
                new ToggleSkinPacket(42, 3, "中".repeat(256), image).encode(payload);
                if (payload.readableBytes() > 32767) throw new AssertionError("Oversized payload");
                wire.writeResourceLocation(new ResourceLocation("herobrine_companion", "main"));
                wire.writeBytes(payload);
            });
            ServerboundCustomPayloadPacket packet = new ServerboundCustomPayloadPacket(wire);
            try {
                FriendlyByteBuf data = packet.getData();
                equal(10, data.readVarInt());
                equal(42, data.readInt());
                equal(3, data.readInt());
                equal("中".repeat(256), data.readUtf());
                if (!Arrays.equals(image, data.readByteArray())) throw new AssertionError("Skin bytes changed");
                consumed(data);
            } finally {
                packet.getData().release();
            }
            consumed(wire);
        }));
        check("oversized skin rejected before encoding", () -> rejects(() ->
                new ToggleSkinPacket(42, 3, "skin.png", new byte[32768])));
        check("skin outgoing boundary", () -> withBuffer(payload -> {
            String name = "中😀".repeat(85);
            int maxBytes = ToggleSkinPacket.maxCustomSkinBytes(name);
            payload.writeVarInt(Integer.MAX_VALUE);
            new ToggleSkinPacket(42, 3, name, new byte[maxBytes]).encode(payload);
            equal(32767, payload.readableBytes());
            rejects(() -> new ToggleSkinPacket(42, 3, name, new byte[maxBytes + 1]));
        }));
        check("legacy skin at full payload limit", () -> withBuffer(wire -> {
            wire.writeResourceLocation(new ResourceLocation("herobrine_companion", "main"));
            wire.writeVarInt(10);
            wire.writeInt(42);
            wire.writeInt(3);
            wire.writeUtf("s");
            wire.writeByteArray(new byte[32753]);
            ServerboundCustomPayloadPacket packet = new ServerboundCustomPayloadPacket(wire);
            try {
                FriendlyByteBuf data = packet.getData();
                equal(32767, data.readableBytes());
                equal(10, data.readVarInt());
                new ToggleSkinPacket(data);
                consumed(data);
            } finally {
                packet.getData().release();
            }
        }));
        check("vanilla rejects oversized payload", () -> withBuffer(wire -> {
            wire.writeResourceLocation(new ResourceLocation("herobrine_companion", "main"));
            wire.writeZero(32768);
            rejects(() -> new ServerboundCustomPayloadPacket(wire));
        }));
        failures.forEach(System.err::println);
        if (!failures.isEmpty()) throw new AssertionError(failures.size() + " of " + checks + " checks failed");
        System.out.println("OutboundPacketChecks: " + checks + " checks passed");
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
