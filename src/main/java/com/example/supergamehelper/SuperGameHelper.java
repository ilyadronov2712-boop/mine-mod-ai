package com.example.supergamehelper;

import com.example.supergamehelper.menu.ModMenus;
import com.example.supergamehelper.network.ModNetwork;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(SuperGameHelper.MOD_ID)
public class SuperGameHelper {
    public static final String MOD_ID = "supergamehelper";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SuperGameHelper() {
        ModMenus.MENUS.register(FMLJavaModLoadingContext.get().getModEventBus());
        FMLJavaModLoadingContext.get().getModEventBus()
                .addListener((FMLCommonSetupEvent event) -> event.enqueueWork(ModNetwork::register));
    }
}
