package com.example.supergamehelper.network;

import com.example.supergamehelper.client.network.ClientPacketHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SyncAllayDataPacket(int entityId, CompoundTag data) {
    public static void encode(SyncAllayDataPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeNbt(packet.data);
    }

    public static SyncAllayDataPacket decode(FriendlyByteBuf buffer) {
        int id = buffer.readVarInt();
        CompoundTag tag = buffer.readNbt();
        return new SyncAllayDataPacket(id, tag == null ? new CompoundTag() : tag);
    }

    public static void handle(SyncAllayDataPacket packet, Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleSync(packet));
    }
}
