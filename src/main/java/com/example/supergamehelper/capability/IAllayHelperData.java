package com.example.supergamehelper.capability;

import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.items.IItemHandlerModifiable;

import javax.annotation.Nullable;

public interface IAllayHelperData extends INBTSerializable<CompoundTag> {
    int BACKPACK_SIZE = 27;
    int FILTER_SIZE = 9;

    IItemHandlerModifiable getBackpack();

    @Nullable java.util.UUID getOwner();
    void setOwner(@Nullable java.util.UUID owner);

    WorkMode getWorkMode();
    void setWorkMode(WorkMode mode);

    boolean isBlockBreakingAllowed();
    void setBlockBreakingAllowed(boolean allowed);

    FilterMode getFilterMode();
    void setFilterMode(FilterMode mode);
    /** Возвращает копию образца. */
    ItemStack getFilter(int slot);
    /** Сохраняет образец (1 шт.), предмет у игрока не забирается. */
    void setFilter(int slot, ItemStack stack);
    boolean matchesFilter(ItemStack stack);

    @Nullable GlobalPos getDepositChest();
    void setDepositChest(@Nullable GlobalPos pos);
    @Nullable GlobalPos getSupplyChest();
    void setSupplyChest(@Nullable GlobalPos pos);

    @Nullable BuildArea getBuildArea();
    void setBuildArea(@Nullable BuildArea area);

    @Nullable ChatTask getChatTask();
    void setChatTask(@Nullable ChatTask task);

    /** Настройки для клиента. Рюкзак не входит: его слоты синхронизирует меню. */
    CompoundTag writeSyncTag();
    void readSyncTag(CompoundTag tag);

    /** Возвращает true один раз после изменения настроек. */
    boolean consumeDirty();
}
