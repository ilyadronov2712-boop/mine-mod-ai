package com.example.supergamehelper.menu;

import com.example.supergamehelper.SuperGameHelper;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, SuperGameHelper.MOD_ID);

    public static final RegistryObject<MenuType<AllayMenu>> ALLAY = MENUS.register("allay",
            () -> IForgeMenuType.create((id, inventory, buffer) -> new AllayMenu(id, inventory)));

    private ModMenus() {}
}
