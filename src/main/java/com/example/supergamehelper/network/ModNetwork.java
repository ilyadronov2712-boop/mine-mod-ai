package com.example.supergamehelper.network;

import com.example.supergamehelper.SuperGameHelper;
import com.example.supergamehelper.capability.IAllayHelperData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SuperGameHelper.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ModNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(SyncAllayDataPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncAllayDataPacket::encode)
                .decoder(SyncAllayDataPacket::decode)
                .consumerMainThread(SyncAllayDataPacket::handle)
                .add();
    }

    public static void syncTo(ServerPlayer player, Allay allay, IAllayHelperData data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncAllayDataPacket(allay.getId(), data.writeSyncTag()));
    }

    public static void syncToTracking(Allay allay, IAllayHelperData data) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> allay),
                new SyncAllayDataPacket(allay.getId(), data.writeSyncTag()));
    }
}
