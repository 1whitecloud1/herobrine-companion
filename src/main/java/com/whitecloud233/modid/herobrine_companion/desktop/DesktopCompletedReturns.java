package com.whitecloud233.modid.herobrine_companion.desktop;

import net.minecraft.server.MinecraftServer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

final class DesktopCompletedReturns {
    private record Key(UUID owner, UUID token) { }
    private static final Map<MinecraftServer, LinkedHashMap<Key, UUID>> RETURNS = new WeakHashMap<>();

    private DesktopCompletedReturns() { }

    static void record(MinecraftServer server, UUID owner, UUID token, UUID hero) {
        LinkedHashMap<Key, UUID> replies = RETURNS.computeIfAbsent(server, ignored -> new LinkedHashMap<>());
        replies.put(new Key(owner, token), hero);
        while (replies.size() > 128) replies.remove(replies.keySet().iterator().next());
    }

    static UUID find(MinecraftServer server, UUID owner, UUID token) {
        Map<Key, UUID> replies = RETURNS.get(server);
        return replies == null ? null : replies.get(new Key(owner, token));
    }

    static void clear(MinecraftServer server) { RETURNS.remove(server); }
}
