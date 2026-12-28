package com.example.sheeptrio;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(SheepTrioMod.ID)
public class SheepTrioMod {
    public static final String ID = "sheeptrio";
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    public static final RegistryObject<EntityType<SheepTrio>> SHEEP = ENTITIES.register("sheep_trio",
            () -> EntityType.Builder.of(SheepTrio::new, MobCategory.CREATURE).sized(1.2F, 1.3F).build("sheep_trio"));
    public static final RegistryObject<Item> EGG = ITEMS.register("sheep_trio_spawn_egg",
            () -> new ForgeSpawnEggItem(SHEEP, 0xEEEEEE, 0x55CCFF, new Item.Properties()));

    public static final RegistryObject<EntityType<AllayHelper>> ALLAY = ENTITIES.register("allay_helper",
            () -> EntityType.Builder.of(AllayHelper::new, MobCategory.CREATURE).sized(0.6F, 0.8F).build("allay_helper"));
    public static final RegistryObject<Item> ALLAY_EGG = ITEMS.register("allay_helper_spawn_egg",
            () -> new ForgeSpawnEggItem(ALLAY, 0x55CCFF, 0x1E2A66, new Item.Properties()));

    public SheepTrioMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(SHEEP.get(), SheepTrio.attributes().build());
            e.put(ALLAY.get(), AllayHelper.attributes().build());
        });
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                e.accept(EGG);
                e.accept(ALLAY_EGG);
            }
        });
    }
}
