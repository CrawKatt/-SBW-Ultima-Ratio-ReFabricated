package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.inventory.A400mMenu;
import com.nokosse.ultimaratio.inventory.F35Menu;
import com.nokosse.ultimaratio.inventory.Go12Menu;
import com.nokosse.ultimaratio.inventory.KeraxMenu;
import com.nokosse.ultimaratio.inventory.Mq9Menu;
import com.nokosse.ultimaratio.inventory.Vsr700Menu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, UltimaRatio.MODID);

    public static final RegistryObject<MenuType<Vsr700Menu>> VSR700 = MENUS.register("vsr700",
            () -> IForgeMenuType.create((id, inventory, buf) -> new Vsr700Menu(id, inventory, buf.readInt())));

    public static final RegistryObject<MenuType<Mq9Menu>> MQ9 = MENUS.register("mq9_reaper",
            () -> IForgeMenuType.create((id, inventory, buf) -> new Mq9Menu(id, inventory, buf.readInt())));

    public static final RegistryObject<MenuType<F35Menu>> F35A = MENUS.register("f35a",
            () -> IForgeMenuType.create((id, inventory, buf) -> new F35Menu(id, inventory, buf.readInt())));

    public static final RegistryObject<MenuType<Go12Menu>> GO12 = MENUS.register("go12",
            () -> IForgeMenuType.create((id, inventory, buf) -> new Go12Menu(id, inventory, buf.readInt())));

    public static final RegistryObject<MenuType<A400mMenu>> A400M = MENUS.register("a400m",
            () -> IForgeMenuType.create((id, inventory, buf) -> new A400mMenu(id, inventory, buf.readInt())));

    public static final RegistryObject<MenuType<KeraxMenu>> KERAX = MENUS.register("renault_kerax",
            () -> IForgeMenuType.create((id, inventory, buf) -> new KeraxMenu(id, inventory, buf.readInt())));

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }
}
