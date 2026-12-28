package com.example.supergamehelper.menu;

import com.example.supergamehelper.capability.FilterMode;
import com.example.supergamehelper.capability.IAllayHelperData;
import com.example.supergamehelper.capability.WorkMode;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

import javax.annotation.Nullable;

public class AllayMenu extends AbstractContainerMenu {
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_BREAKING = 1;
    public static final int BUTTON_FILTER = 2;

    private static final int FILTER_START = IAllayHelperData.BACKPACK_SIZE;
    private static final int PLAYER_START = FILTER_START + IAllayHelperData.FILTER_SIZE;

    @Nullable private final Allay allay;           // только на сервере
    @Nullable private final IAllayHelperData data; // только на сервере
    private final SimpleContainer filters = new SimpleContainer(IAllayHelperData.FILTER_SIZE);
    private final ContainerData state;

    /** Клиент: содержимое слотов и состояние присылает сервер. */
    public AllayMenu(int id, Inventory inventory) {
        this(id, inventory, null, null, new ItemStackHandler(IAllayHelperData.BACKPACK_SIZE),
                new SimpleContainerData(3));
    }

    /** Сервер. */
    public AllayMenu(int id, Inventory inventory, Allay allay, IAllayHelperData data) {
        this(id, inventory, allay, data, data.getBackpack(), new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> data.getWorkMode().ordinal();
                    case 1 -> data.isBlockBreakingAllowed() ? 1 : 0;
                    default -> data.getFilterMode().ordinal();
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 3;
            }
        });
    }

    private AllayMenu(int id, Inventory inventory, @Nullable Allay allay, @Nullable IAllayHelperData data,
                      IItemHandler backpack, ContainerData state) {
        super(ModMenus.ALLAY.get(), id);
        this.allay = allay;
        this.data = data;
        this.state = state;

        for (int i = 0; i < IAllayHelperData.BACKPACK_SIZE; i++) {
            addSlot(new SlotItemHandler(backpack, i, 8 + i % 9 * 18, 79 + i / 9 * 18));
        }
        for (int i = 0; i < IAllayHelperData.FILTER_SIZE; i++) {
            if (data != null) filters.setItem(i, data.getFilter(i));
            addSlot(new Slot(filters, i, 8 + i * 18, 48) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            });
        }
        for (int i = 0; i < 27; i++) {
            addSlot(new Slot(inventory, i + 9, 8 + i % 9 * 18, 147 + i / 9 * 18));
        }
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(inventory, i, 8 + i * 18, 205));
        }
        addDataSlots(state);
    }

    public WorkMode workMode() {
        return WorkMode.values()[state.get(0)];
    }

    public boolean breakingAllowed() {
        return state.get(1) != 0;
    }

    public FilterMode filterMode() {
        return FilterMode.values()[state.get(2)];
    }

    /** Слоты фильтра хранят только образец: предмет у игрока остаётся. */
    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= FILTER_START && slotId < PLAYER_START) {
            int index = slotId - FILTER_START;
            if (type == ClickType.PICKUP) {
                setFilter(index, getCarried());
            } else if (type == ClickType.QUICK_MOVE) {
                setFilter(index, ItemStack.EMPTY);
            }
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    private void setFilter(int index, ItemStack stack) {
        ItemStack sample = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        filters.setItem(index, sample);
        if (data != null) data.setFilter(index, sample);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != filters && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (data == null || !stillValid(player)) return false;
        switch (button) {
            case BUTTON_MODE -> {
                data.setChatTask(null);
                data.setBuildArea(null);
                data.setWorkMode(WorkMode.values()[(data.getWorkMode().ordinal() + 1) % WorkMode.values().length]);
            }
            case BUTTON_BREAKING -> data.setBlockBreakingAllowed(!data.isBlockBreakingAllowed());
            case BUTTON_FILTER -> data.setFilterMode(
                    data.getFilterMode() == FilterMode.WHITELIST ? FilterMode.BLACKLIST : FilterMode.WHITELIST);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem().copy();
        ItemStack original = stack.copy();
        boolean moved = index < FILTER_START
                ? moveItemStackTo(stack, PLAYER_START, slots.size(), true)
                : moveItemStackTo(stack, 0, FILTER_START, false);
        if (!moved) return ItemStack.EMPTY;
        slot.set(stack.isEmpty() ? ItemStack.EMPTY : stack);
        slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return allay == null || allay.isAlive() && player.distanceToSqr(allay) <= 64;
    }

    /** Пока меню открыто, Эллей не улетает. */
    @Override
    public void broadcastChanges() {
        if (allay != null) {
            allay.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            allay.getNavigation().stop();
        }
        super.broadcastChanges();
    }
}
