package com.nokosse.ultimaratio.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A ground radar needs open sky: rays fanned in a cone above its antenna must reach {@link #LENGTH} blocks up through
 * air or see-through blocks (leaves, glass, fences: anything that does not occlude). A 1x1 shaft dug down to a buried
 * radar leaves the vertical ray clear but stops the slanted ones.
 */
public final class RadarSky {
    /** Cone half angle, ray length, and the share of rays that must get through (a tree or a pole may stand in the way). */
    private static final float HALF_ANGLE = 45F;
    public static final double LENGTH = 24;
    private static final double CLEAR_SHARE = 0.75;

    private RadarSky() {
    }

    /** Straight up, then two rings of 8 at half and full cone angle (unit vectors). */
    public static final List<Vec3> RAYS = rays();

    private static List<Vec3> rays() {
        List<Vec3> rays = new ArrayList<>();
        for (int ring = 0; ring <= 2; ring++) {
            float tilt = HALF_ANGLE * ring / 2F * Mth.DEG_TO_RAD;
            for (int i = 0; i < (ring == 0 ? 1 : 8); i++) {
                float azimuth = i * 45F * Mth.DEG_TO_RAD;
                rays.add(new Vec3(Mth.sin(tilt) * Mth.cos(azimuth), Mth.cos(tilt), Mth.sin(tilt) * Mth.sin(azimuth)));
            }
        }
        return List.copyOf(rays);
    }

    public static boolean clear(Level level, Vec3 origin) {
        int open = 0;
        for (Vec3 dir : RAYS) {
            if (open(level, origin, dir)) open++;
        }
        return open >= RAYS.size() * CLEAR_SHARE;
    }

    public static boolean open(Level level, Vec3 origin, Vec3 dir) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double d = 0.5; d <= LENGTH; d += 0.5) {
            Vec3 at = origin.add(dir.scale(d));
            pos.set(at.x, at.y, at.z);
            if (level.isOutsideBuildHeight(pos)) return true;
            BlockState state = level.getBlockState(pos);
            if (state.canOcclude()) return false;
        }
        return true;
    }
}
