package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.inventory.Go12Menu;
import com.nokosse.ultimaratio.inventory.Mq9Menu;
import com.nokosse.ultimaratio.inventory.Vsr700Menu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public class ModMenus {
    public static final MenuType<Vsr700Menu> VSR700 = register("vsr700",
            new ExtendedScreenHandlerType<>((id, inventory, entityId) -> new Vsr700Menu(id, inventory, entityId), ByteBufCodecs.INT));

    public static final MenuType<Mq9Menu> MQ9 = register("mq9_reaper",
            new ExtendedScreenHandlerType<>((id, inventory, entityId) -> new Mq9Menu(id, inventory, entityId), ByteBufCodecs.INT));

    public static final MenuType<Go12Menu> GO12 = register("go12",
            new ExtendedScreenHandlerType<>((id, inventory, entityId) -> new Go12Menu(id, inventory, entityId), ByteBufCodecs.INT));

    private static <T extends AbstractContainerMenu> MenuType<T> register(String name, MenuType<T> type) {
        return Registry.register(BuiltInRegistries.MENU, ResourceLocation.fromNamespaceAndPath(UltimaRatio.MODID, name), type);
    }

    public static void register() {
    }
}
