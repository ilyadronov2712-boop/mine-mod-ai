package com.example.supergamehelper.capability;

import com.example.supergamehelper.SuperGameHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SuperGameHelper.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class AllayHelperCapability {
    public static final ResourceLocation ID = new ResourceLocation(SuperGameHelper.MOD_ID, "helper_data");
    public static final Capability<IAllayHelperData> INSTANCE = CapabilityManager.get(new CapabilityToken<>() {});

    private AllayHelperCapability() {}

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.register(IAllayHelperData.class);
    }

    public static LazyOptional<IAllayHelperData> get(Entity entity) {
        return entity.getCapability(INSTANCE);
    }
}
