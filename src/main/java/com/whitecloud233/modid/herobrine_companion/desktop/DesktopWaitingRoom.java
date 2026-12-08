package com.whitecloud233.modid.herobrine_companion.desktop;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

final class DesktopWaitingRoom {
    static final BlockPos ANCHOR = new BlockPos(8, 80, 8);

    private DesktopWaitingRoom() { }

    static ServerLevel prepare(MinecraftServer server) {
        ServerLevel level = server.getLevel(DesktopPresence.DIMENSION);
        if (level == null) return null;
        level.setChunkForced(0, 0, true);
        level.getChunkAt(ANCHOR);
        return level;
    }

    static boolean ready(ServerLevel level) {
        return level != null && level.areEntitiesLoaded(ChunkPos.asLong(0, 0)) && level.isPositionEntityTicking(ANCHOR);
    }

    static void release(MinecraftServer server) {
        ServerLevel level = server.getLevel(DesktopPresence.DIMENSION);
        if (level != null) level.setChunkForced(0, 0, false);
    }
}
