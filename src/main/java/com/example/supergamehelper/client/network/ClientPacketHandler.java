package com.example.supergamehelper.client.network;

import com.example.supergamehelper.SuperGameHelper;
import com.example.supergamehelper.capability.AllayHelperCapability;
import com.example.supergamehelper.network.SyncAllayDataPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handleSync(SyncAllayDataPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        if (minecraft.level.getEntity(packet.entityId()) instanceof Allay allay) {
            AllayHelperCapability.get(allay).ifPresent(data -> {
                data.readSyncTag(packet.data());
                SuperGameHelper.LOGGER.debug("Синхронизирован Эллей {}: {}", packet.entityId(), packet.data());
            });
        }
    }
}
