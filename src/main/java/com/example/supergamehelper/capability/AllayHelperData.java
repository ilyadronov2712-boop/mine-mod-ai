package com.example.supergamehelper.capability;

import com.example.supergamehelper.SuperGameHelper;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.Objects;

public class AllayHelperData implements IAllayHelperData {
    private final ItemStackHandler backpack = new ItemStackHandler(BACKPACK_SIZE);
    private final ItemStackHandler filters = new ItemStackHandler(FILTER_SIZE);

    private WorkMode workMode = WorkMode.VANILLA;
    private FilterMode filterMode = FilterMode.WHITELIST;
    private boolean blockBreakingAllowed; // по умолчанию выключено ради безопасности
    private GlobalPos depositChest;
    private GlobalPos supplyChest;
    private BuildArea buildArea;
    private ChatTask chatTask;
    private boolean dirty;
    private java.util.UUID owner;

    @Override @Nullable public java.util.UUID getOwner() { return owner; }

    @Override
    public void setOwner(@Nullable java.util.UUID newOwner) {
        if (!Objects.equals(owner, newOwner)) {
            owner = newOwner;
            dirty = true;
        }
    }

    @Override public IItemHandlerModifiable getBackpack() { return backpack; }
    @Override public WorkMode getWorkMode() { return workMode; }
    @Override public boolean isBlockBreakingAllowed() { return blockBreakingAllowed; }
    @Override public FilterMode getFilterMode() { return filterMode; }
    @Override @Nullable public GlobalPos getDepositChest() { return depositChest; }
    @Override @Nullable public GlobalPos getSupplyChest() { return supplyChest; }
    @Override @Nullable public BuildArea getBuildArea() { return buildArea; }
    @Override @Nullable public ChatTask getChatTask() { return chatTask; }

    @Override
    public void setWorkMode(WorkMode mode) {
        if (workMode != mode) {
            workMode = Objects.requireNonNull(mode);
            dirty = true;
        }
    }

    @Override
    public void setBlockBreakingAllowed(boolean allowed) {
        if (blockBreakingAllowed != allowed) {
            blockBreakingAllowed = allowed;
            dirty = true;
        }
    }

    @Override
    public void setFilterMode(FilterMode mode) {
        if (filterMode != mode) {
            filterMode = Objects.requireNonNull(mode);
            dirty = true;
        }
    }

    @Override
    public ItemStack getFilter(int slot) {
        return filters.getStackInSlot(slot).copy();
    }

    @Override
    public void setFilter(int slot, ItemStack stack) {
        filters.setStackInSlot(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        dirty = true;
    }

    /** Пустой фильтр пропускает всё в обоих режимах. */
    @Override
    public boolean matchesFilter(ItemStack stack) {
        boolean empty = true;
        boolean listed = false;
        for (int i = 0; i < filters.getSlots(); i++) {
            ItemStack sample = filters.getStackInSlot(i);
            if (sample.isEmpty()) continue;
            empty = false;
            if (stack.is(sample.getItem())) listed = true;
        }
        return empty || (filterMode == FilterMode.WHITELIST) == listed;
    }

    @Override
    public void setDepositChest(@Nullable GlobalPos pos) {
        if (!Objects.equals(depositChest, pos)) {
            depositChest = pos;
            dirty = true;
        }
    }

    @Override
    public void setSupplyChest(@Nullable GlobalPos pos) {
        if (!Objects.equals(supplyChest, pos)) {
            supplyChest = pos;
            dirty = true;
        }
    }

    @Override
    public void setBuildArea(@Nullable BuildArea area) {
        if (!Objects.equals(buildArea, area)) {
            buildArea = area;
            dirty = true;
        }
    }

    @Override
    public void setChatTask(@Nullable ChatTask task) {
        if (!Objects.equals(chatTask, task)) {
            chatTask = task;
            dirty = true;
        }
    }

    @Override
    public boolean consumeDirty() {
        boolean result = dirty;
        dirty = false;
        return result;
    }

    @Override
    public CompoundTag writeSyncTag() {
        CompoundTag tag = new CompoundTag();
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("WorkMode", workMode.name());
        tag.putString("FilterMode", filterMode.name());
        tag.putBoolean("AllowBreaking", blockBreakingAllowed);
        tag.put("Filters", filters.serializeNBT());
        writePos(tag, "DepositChest", depositChest);
        writePos(tag, "SupplyChest", supplyChest);
        if (buildArea != null) {
            CompoundTag area = new CompoundTag();
            writePos(area, "First", buildArea.first());
            writePos(area, "Second", buildArea.second());
            tag.put("BuildArea", area);
        }
        if (chatTask != null) tag.put("ChatTask", chatTask.save());
        return tag;
    }

    /** Полностью заменяет настройки: отсутствующий ключ означает "не задано". */
    @Override
    public void readSyncTag(CompoundTag tag) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        workMode = WorkMode.byName(tag.getString("WorkMode"));
        filterMode = FilterMode.byName(tag.getString("FilterMode"));
        blockBreakingAllowed = tag.getBoolean("AllowBreaking");
        readHandler(filters, tag.getCompound("Filters"), FILTER_SIZE);
        depositChest = readPos(tag, "DepositChest");
        supplyChest = readPos(tag, "SupplyChest");

        buildArea = null;
        if (tag.contains("BuildArea", Tag.TAG_COMPOUND)) {
            CompoundTag area = tag.getCompound("BuildArea");
            GlobalPos first = readPos(area, "First");
            GlobalPos second = readPos(area, "Second");
            if (first != null && second != null && first.dimension().equals(second.dimension())) {
                buildArea = new BuildArea(first, second);
            }
        }
        chatTask = tag.contains("ChatTask", Tag.TAG_COMPOUND) ? ChatTask.load(tag.getCompound("ChatTask")) : null;
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = writeSyncTag();
        tag.put("Backpack", backpack.serializeNBT());
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        readSyncTag(tag);
        readHandler(backpack, tag.getCompound("Backpack"), BACKPACK_SIZE);
        dirty = true; // чтобы изменения через /data merge тоже дошли до клиентов
    }

    private static void readHandler(ItemStackHandler handler, CompoundTag tag, int size) {
        CompoundTag copy = tag.copy();
        copy.putInt("Size", size); // размер задаёт мод, а не сохранение
        handler.deserializeNBT(copy);
    }

    private static void writePos(CompoundTag tag, String key, @Nullable GlobalPos pos) {
        if (pos == null) return;
        GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pos)
                .resultOrPartial(SuperGameHelper.LOGGER::error)
                .ifPresent(encoded -> tag.put(key, encoded));
    }

    @Nullable
    private static GlobalPos readPos(CompoundTag tag, String key) {
        if (!tag.contains(key)) return null;
        return GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(key))
                .resultOrPartial(SuperGameHelper.LOGGER::error)
                .orElse(null);
    }
}
