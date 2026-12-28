package com.example.supergamehelper.event;

import com.example.supergamehelper.SuperGameHelper;
import com.example.supergamehelper.capability.AllayHelperCapability;
import com.example.supergamehelper.menu.AllayMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = SuperGameHelper.MOD_ID)
public final class AllayMenuEvents {
    private AllayMenuEvents() {}

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Allay allay) || !event.getEntity().isShiftKeyDown()
                || event.getEntity().isSpectator()) return;

        // Отменяем ванильное действие, чтобы предмет из руки не отдался Эллею
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getHand() != InteractionHand.MAIN_HAND
                || !(event.getEntity() instanceof ServerPlayer player)) return;

        AllayHelperCapability.get(allay).ifPresent(data -> {
            UUID owner = data.getOwner() != null ? data.getOwner()
                    : allay.getBrain().getMemory(MemoryModuleType.LIKED_PLAYER).orElse(player.getUUID());
            if (!owner.equals(player.getUUID())) {
                player.displayClientMessage(Component.translatable("message.supergamehelper.not_owner"), true);
                return;
            }
            data.setOwner(owner);
            NetworkHooks.openScreen(player, new SimpleMenuProvider(
                    (id, inventory, p) -> new AllayMenu(id, inventory, allay, data), allay.getDisplayName()));
        });
    }
}
