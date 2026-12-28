package com.example.supergamehelper.event;

import com.example.supergamehelper.SuperGameHelper;
import com.example.supergamehelper.capability.AllayHelperCapability;
import com.example.supergamehelper.capability.AllayHelperProvider;
import com.example.supergamehelper.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SuperGameHelper.MOD_ID)
public final class AllayCapabilityEvents {
    private AllayCapabilityEvents() {}

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Allay) {
            AllayHelperProvider provider = new AllayHelperProvider();
            event.addCapability(AllayHelperCapability.ID, provider);
            event.addListener(provider::invalidate);
        }
    }

    /** Игрок начал видеть Эллея: отправляем ему текущее состояние. */
    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Allay allay && event.getEntity() instanceof ServerPlayer player) {
            AllayHelperCapability.get(allay).ifPresent(data -> ModNetwork.syncTo(player, allay, data));
        }
    }

    /** Любое изменение настроек уходит клиентам в ближайший тик. */
    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof Allay allay && !allay.level().isClientSide) {
            AllayHelperCapability.get(allay).ifPresent(data -> {
                com.example.supergamehelper.ai.AllayController.tick(allay, data);
                if (data.consumeDirty()) ModNetwork.syncToTracking(allay, data);
            });
        }
    }

    /** После смерти Эллея содержимое рюкзака выпадает, а не пропадает. */
    @SubscribeEvent
    public static void dropBackpack(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Allay allay)) return;
        AllayHelperCapability.get(allay).ifPresent(data -> {
            for (int i = 0; i < data.getBackpack().getSlots(); i++) {
                ItemStack stack = data.getBackpack().getStackInSlot(i);
                if (stack.isEmpty()) continue;
                ItemEntity drop = new ItemEntity(allay.level(), allay.getX(), allay.getY(), allay.getZ(), stack.copy());
                drop.setDefaultPickUpDelay();
                event.getDrops().add(drop);
                data.getBackpack().setStackInSlot(i, ItemStack.EMPTY);
            }
        });
    }
}
