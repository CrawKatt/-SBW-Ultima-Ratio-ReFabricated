package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.inventory.A400mMenu;
import com.nokosse.ultimaratio.inventory.F35Menu;
import com.nokosse.ultimaratio.inventory.Go12Menu;
import com.nokosse.ultimaratio.inventory.KeraxMenu;
import com.nokosse.ultimaratio.inventory.Mq9Menu;
import com.nokosse.ultimaratio.inventory.Vsr700Menu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public class ModMenus {
    public static final MenuType<Vsr700Menu> VSR700 = register("vsr700",
            new ExtendedScreenHandlerType<>((id, inventory, buf) -> new Vsr700Menu(id, inventory, buf.readInt())));

    public static final MenuType<Mq9Menu> MQ9 = register("mq9_reaper",
            new ExtendedScreenHandlerType<>((id, inventory, buf) -> new Mq9Menu(id, inventory, buf.readInt())));

    public static final MenuType<Go12Menu> GO12 = register("go12",
            new ExtendedScreenHandlerType<>((id, inventory, buf) -> new Go12Menu(id, inventory, buf.readInt())));

    public static final MenuType<A400mMenu> A400M = register("a400m",
            new ExtendedScreenHandlerType<>((id, inventory, buf) -> new A400mMenu(id, inventory, buf.readInt())));

    public static final MenuType<F35Menu> F35A = register("f35a",
            new ExtendedScreenHandlerType<>((id, inventory, buf) -> new F35Menu(id, inventory, buf.readInt())));

    public static final MenuType<KeraxMenu> KERAX = register("renault_kerax",
            new ExtendedScreenHandlerType<>((id, inventory, buf) -> new KeraxMenu(id, inventory, buf.readInt())));

    private static <T extends AbstractContainerMenu> MenuType<T> register(String name, MenuType<T> type) {
        return Registry.register(BuiltInRegistries.MENU, new ResourceLocation(UltimaRatio.MODID, name), type);
    }

    public static void register() {
    }
}
