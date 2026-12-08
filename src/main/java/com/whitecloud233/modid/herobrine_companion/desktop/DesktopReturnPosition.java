package com.whitecloud233.modid.herobrine_companion.desktop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class DesktopReturnPosition {
    private DesktopReturnPosition() { }

    static Vec3 find(ServerLevel level, BlockPos origin, boolean flying) {
        for (int radius = 0; radius <= 5; radius++) for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
            for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3, 4, -4}) {
                BlockPos feet = origin.offset(dx, dy, dz);
                if (!level.getWorldBorder().isWithinBounds(feet) || feet.getY() < level.getMinBuildHeight() + 1
                        || feet.getY() + 2 >= level.getMaxBuildHeight()
                        || (!flying && !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP))
                        || !level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.above()).isEmpty()) continue;
                Vec3 pos = Vec3.atBottomCenterOf(feet);
                if (level.noCollision(new AABB(pos.x - .3, pos.y, pos.z - .3, pos.x + .3, pos.y + 1.95, pos.z + .3))) return pos;
            }
        }
        return null;
    }
}
