package com.nokosse.ultimaratio.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Voxy's LOD terrain through Superb Voxy (mod "superb_voxy"), an optional dependency reached by reflection: nothing
 * here links to it, so the laser works without it. Superb Voxy does the raycast over Voxy's voxels; without it
 * (or without Voxy) AVAILABLE is false and the laser keeps to the chunks the client holds, or Distant Horizons' LOD.
 */
final class VoxyFar {
    static final boolean AVAILABLE;
    private static final MethodHandle RAYCAST;

    static {
        MethodHandle raycast = null;
        boolean available = false;
        if (FabricLoader.getInstance().isModLoaded("superb_voxy")) {
            try {
                Class<?> api = Class.forName("com.superbvoxy.api.FarTerrain");
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                raycast = lookup.findStatic(api, "raycast",
                        MethodType.methodType(Vec3.class, Level.class, Vec3.class, Vec3.class, double.class));
                available = (boolean) lookup.findStatic(api, "isAvailable", MethodType.methodType(boolean.class)).invoke();
            } catch (Throwable t) {
                // an older Superb Voxy without this API: the laser just stays within the loaded chunks
            }
        }
        RAYCAST = raycast;
        AVAILABLE = available;
    }

    private VoxyFar() {
    }

    /** First point of Voxy's LOD terrain along the ray within maxLen blocks, or null. Safe off the render thread. */
    @Nullable
    static Vec3 raycast(Level level, Vec3 from, Vec3 dir, double maxLen) {
        try {
            return (Vec3) RAYCAST.invoke(level, from, dir, maxLen);
        } catch (Throwable t) {
            return null;
        }
    }
}
