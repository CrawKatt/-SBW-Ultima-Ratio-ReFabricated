package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.client.screens.VehicleSkinScreen;
import com.atsuishio.superbwarfare.data.vehicle_skin.VehicleSkin;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * SBW's skin screen admits index 4p-1 (last tile of the previous page) on every page p > 0 (inclusive range over a
 * 1-based index): it shows as a stray bottom-right tile. Removes that extra tile after the fact, so it stays correct
 * when FCP's own fix (a Redirect on the same call) already dropped it, and when SBW fixes the range.
 */
@Mixin(value = VehicleSkinScreen.class, remap = false)
public abstract class SkinScreenPagingMixin extends Screen {
    @Shadow @Final private Entity entity;

    @Shadow public abstract int getCurrentPage();

    protected SkinScreenPagingMixin(Component title) {
        super(title);
    }

    @Inject(method = "registerButtons", at = @At("TAIL"))
    private void ultimaratio$dropLeakedTile(CallbackInfo ci) {
        int page = this.getCurrentPage();
        if (page == 0) {
            return;
        }
        // tiles = the blank (default) skin + every skin but "vanilla", as SBW lists them
        long total = 1 + VehicleSkin.getSkins(this.entity.getType()).getSkins().stream().filter(s -> !"vanilla".equals(s.getId())).count();
        long expected = Math.min(4, total - 4L * page);
        java.util.List<GuiEventListener> tiles = this.children().stream()
                .filter(w -> !"PageButton".equals(w.getClass().getSimpleName())).map(w -> (GuiEventListener) w).toList();
        if (tiles.size() > expected) {
            this.removeWidget(tiles.get(0)); // the leaked tile is added first
        }
    }
}
