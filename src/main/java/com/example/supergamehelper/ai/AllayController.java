package com.example.supergamehelper.ai;

import com.example.supergamehelper.building.BlockRules;
import com.example.supergamehelper.building.Blueprint;
import com.example.supergamehelper.capability.BuildArea;
import com.example.supergamehelper.capability.ChatTask;
import com.example.supergamehelper.capability.IAllayHelperData;
import com.example.supergamehelper.capability.WorkMode;
import com.example.supergamehelper.menu.AllayMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/** Выполняет режимы. Пока режим не VANILLA, ванильный мозг Эллея выключен. */
public final class AllayController {
    private static final String CONTROLLED = "supergamehelperControlled";

    /** Временное состояние; всё важное лежит в Capability. */
    private static final class State {
        BlockPos target;
        int cooldown;
        Blueprint plan;
        ChatTask planTask;
    }

    private static final Map<Allay, State> STATES = new WeakHashMap<>();

    private AllayController() {}

    public static void say(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal("<Эллей> " + text));
    }

    public static void tick(Allay allay, IAllayHelperData data) {
        boolean controlled = allay.getPersistentData().getBoolean(CONTROLLED);
        if (data.getWorkMode() == WorkMode.VANILLA) {
            if (controlled) {
                allay.setNoAi(false);
                allay.noPhysics = false;
                allay.getPersistentData().remove(CONTROLLED);
                STATES.remove(allay);
            }
            return;
        }
        allay.getPersistentData().putBoolean(CONTROLLED, true);
        allay.setNoAi(true);
        allay.noPhysics = true; // пролетает сквозь блоки и не застревает
        allay.setDeltaMovement(Vec3.ZERO);

        if (data.getOwner() == null) return;
        ServerPlayer owner = allay.getServer().getPlayerList().getPlayer(data.getOwner());
        if (owner == null || owner.level() != allay.level()) return;
        if (owner.containerMenu instanceof AllayMenu) return; // ждём, пока закроют меню

        State state = STATES.computeIfAbsent(allay, key -> new State());
        if (state.cooldown > 0) state.cooldown--;

        switch (data.getWorkMode()) {
            case FOLLOW -> follow(allay, owner);
            case COLLECT -> collect(allay, data, owner);
            case DEPOSIT -> deposit(allay, data, owner);
            case CLEAR -> {
                ChatTask task = data.getChatTask();
                if (task != null && task.command().equals("mine")) mine(allay, data, owner, state, task);
                else clear(allay, data, owner, state);
            }
            case BUILD -> build(allay, data, owner, state);
            default -> {
            }
        }
    }

    private static void finish(IAllayHelperData data, ServerPlayer owner, String text) {
        data.setChatTask(null);
        data.setBuildArea(null);
        data.setWorkMode(WorkMode.FOLLOW);
        say(owner, text);
    }

    private static void flyTo(Allay allay, Vec3 goal) {
        Vec3 way = goal.subtract(allay.position());
        double length = way.length();
        if (length < 0.1) return;
        allay.move(MoverType.SELF, way.scale(Math.min(0.45, length * 0.25) / length));
        float yaw = (float) (Math.atan2(way.z, way.x) * 180 / Math.PI) - 90;
        allay.setYRot(yaw);
        allay.yBodyRot = yaw;
        allay.yHeadRot = yaw;
    }

    private static boolean near(Allay allay, BlockPos pos) {
        return allay.position().distanceToSqr(Vec3.atCenterOf(pos)) <= 6;
    }

    private static void follow(Allay allay, ServerPlayer owner) {
        if (allay.distanceToSqr(owner) > 48 * 48) allay.teleportTo(owner.getX(), owner.getY() + 2, owner.getZ());
        else if (allay.distanceToSqr(owner) > 9) flyTo(allay, owner.position().add(0, 1.8, 0));
    }

    /** Кладёт в рюкзак, излишек выбрасывает в указанной точке. */
    private static void store(Allay allay, IAllayHelperData data, ItemStack stack, BlockPos overflow) {
        ItemStack rest = ItemHandlerHelper.insertItemStacked(data.getBackpack(), stack, false);
        if (!rest.isEmpty()) Block.popResource(allay.level(), overflow, rest);
    }

    private static void collect(Allay allay, IAllayHelperData data, ServerPlayer owner) {
        ItemEntity item = allay.level().getEntitiesOfClass(ItemEntity.class, allay.getBoundingBox().inflate(12),
                        e -> e.isAlive() && data.matchesFilter(e.getItem())
                                && ItemHandlerHelper.insertItemStacked(data.getBackpack(), e.getItem().copy(), true)
                                .getCount() < e.getItem().getCount())
                .stream().min((a, b) -> Double.compare(allay.distanceToSqr(a), allay.distanceToSqr(b))).orElse(null);
        if (item == null) {
            follow(allay, owner);
            return;
        }
        flyTo(allay, item.position());
        if (allay.distanceToSqr(item) < 2.5) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(data.getBackpack(), item.getItem().copy(), false);
            if (rest.isEmpty()) item.discard();
            else item.setItem(rest);
        }
    }

    private static void deposit(Allay allay, IAllayHelperData data, ServerPlayer owner) {
        GlobalPos chest = data.getDepositChest();
        if (chest == null || !chest.dimension().equals(allay.level().dimension())) {
            finish(data, owner, "Посмотри на сундук и напиши «эллей сундук».");
            return;
        }
        if (!allay.level().isLoaded(chest.pos())) return;
        flyTo(allay, Vec3.atCenterOf(chest.pos()).add(0, 1, 0));
        if (!near(allay, chest.pos())) return;
        BlockEntity entity = allay.level().getBlockEntity(chest.pos());
        IItemHandler target = entity == null ? null
                : entity.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElse(null);
        if (target == null) {
            finish(data, owner, "Сундука там больше нет.");
            return;
        }
        boolean left = false;
        for (int i = 0; i < data.getBackpack().getSlots(); i++) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(target, data.getBackpack().getStackInSlot(i).copy(), false);
            data.getBackpack().setStackInSlot(i, rest);
            left |= !rest.isEmpty();
        }
        finish(data, owner, left ? "Сундук полон, остальное у меня." : "Всё сложил в сундук!");
    }

    /** Ломает один блок, когда долетел. Возвращает true, если блок сломан. */
    private static boolean breakBlock(Allay allay, IAllayHelperData data, State state, BlockPos pos) {
        flyTo(allay, Vec3.atCenterOf(pos).add(0, 0.8, 0));
        if (state.cooldown > 0 || !near(allay, pos)) return false;
        ServerLevel level = (ServerLevel) allay.level();
        BlockState block = level.getBlockState(pos);
        if (!ForgeEventFactory.onEntityDestroyBlock(allay, pos, block)) return false; // защита территорий
        for (ItemStack drop : Block.getDrops(block, level, pos, null, allay, new ItemStack(Items.DIAMOND_PICKAXE))) {
            store(allay, data, drop, pos);
        }
        allay.swing(InteractionHand.MAIN_HAND);
        level.destroyBlock(pos, false, allay);
        state.cooldown = Math.max(4, Math.min(40, (int) (block.getDestroySpeed(level, pos) * 5)));
        return true;
    }

    private static Predicate<BlockState> wanted(String kind) {
        return switch (kind) {
            case "wood" -> s -> s.is(BlockTags.LOGS);
            case "stone" -> s -> s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.COBBLESTONE);
            case "dirt" -> s -> s.is(BlockTags.DIRT);
            case "iron" -> s -> s.is(BlockTags.IRON_ORES);
            case "coal" -> s -> s.is(BlockTags.COAL_ORES);
            case "diamond" -> s -> s.is(BlockTags.DIAMOND_ORES);
            case "gold" -> s -> s.is(BlockTags.GOLD_ORES);
            case "leaves" -> s -> s.is(BlockTags.LEAVES);
            default -> {
                ResourceLocation id = ResourceLocation.tryParse(kind);
                Block block = id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(id);
                yield s -> !s.isAir() && s.is(block);
            }
        };
    }

    private static void mine(Allay allay, IAllayHelperData data, ServerPlayer owner, State state, ChatTask task) {
        if (!data.isBlockBreakingAllowed()) {
            finish(data, owner, "Мне запрещено ломать. Напиши «эллей можно ломать».");
            return;
        }
        CompoundTag args = task.args();
        Predicate<BlockState> wanted = wanted(args.getString("Kind"));
        if (state.target == null || !wanted.test(allay.level().getBlockState(state.target))
                || !BlockRules.breakable(allay.level(), state.target)) {
            state.target = nearest(allay, wanted);
            if (state.target == null) {
                finish(data, owner, "Рядом такого больше нет.");
                return;
            }
        }
        if (!breakBlock(allay, data, state, state.target)) return;
        state.target = null;
        int left = args.getInt("Count") - 1;
        if (left <= 0) {
            finish(data, owner, "Добыл!");
        } else {
            args.putInt("Count", left);
            data.setChatTask(new ChatTask("mine", task.rawText(), task.issuer(), task.issuedAt(), args));
        }
    }

    private static BlockPos nearest(Allay allay, Predicate<BlockState> wanted) {
        BlockPos center = allay.blockPosition();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-24, -12, -24), center.offset(24, 16, 24))) {
            if (wanted.test(allay.level().getBlockState(pos)) && BlockRules.breakable(allay.level(), pos)
                    && (best == null || pos.distSqr(center) < best.distSqr(center))) {
                best = pos.immutable();
            }
        }
        return best;
    }

    /** Зона перед игроком: от уровня ног и выше, чтобы не выкопать яму. */
    public static BuildArea areaInFront(ServerPlayer player, int width, int depth, int height) {
        Direction forward = player.getDirection();
        BlockPos first = player.blockPosition().relative(forward, 2)
                .relative(forward.getCounterClockWise(), width / 2);
        BlockPos second = first.relative(forward, depth - 1).relative(forward.getClockWise(), width - 1)
                .above(height - 1);
        return new BuildArea(GlobalPos.of(player.level().dimension(), first),
                GlobalPos.of(player.level().dimension(), second));
    }

    private static void clear(Allay allay, IAllayHelperData data, ServerPlayer owner, State state) {
        if (!data.isBlockBreakingAllowed()) {
            finish(data, owner, "Мне запрещено ломать. Напиши «эллей можно ломать».");
            return;
        }
        BuildArea area = data.getBuildArea();
        if (area == null) {
            data.setBuildArea(areaInFront(owner, 5, 5, 4));
            return;
        }
        if (!area.first().dimension().equals(allay.level().dimension())) return;
        if (state.target == null || !area.contains(allay.level(), state.target)
                || !BlockRules.breakable(allay.level(), state.target)) {
            state.target = null;
            BoundingBox box = area.box();
            search:
            for (int y = box.maxY(); y >= box.minY(); y--) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (BlockRules.breakable(allay.level(), pos)) {
                            state.target = pos;
                            break search;
                        }
                    }
                }
            }
            if (state.target == null) {
                finish(data, owner, "Расчистил!");
                return;
            }
        }
        if (breakBlock(allay, data, state, state.target)) state.target = null;
    }

    /** Параметры стройки: тип, материал, размеры, начало и направление. */
    public static ChatTask buildTask(ServerPlayer player, String raw, Blueprint.Kind kind, Block material,
                                     int width, int depth, int height) {
        CompoundTag args = new CompoundTag();
        args.putString("Kind", kind.name());
        args.putString("Material", BuiltInRegistries.BLOCK.getKey(material).toString());
        args.putInt("Width", width);
        args.putInt("Depth", depth);
        args.putInt("Height", height);
        args.putInt("Direction", player.getDirection().get2DDataValue());
        args.putLong("Origin", player.blockPosition().relative(player.getDirection(), 3).asLong());
        args.putString("Dimension", player.level().dimension().location().toString());
        return new ChatTask("build", raw, player.getUUID(), player.level().getGameTime(), args);
    }

    private static void build(Allay allay, IAllayHelperData data, ServerPlayer owner, State state) {
        ChatTask task = data.getChatTask();
        if (task == null || !task.command().equals("build")) {
            data.setChatTask(buildTask(owner, "меню", Blueprint.Kind.HOUSE, Blocks.OAK_PLANKS, 7, 7, 4));
            return;
        }
        CompoundTag args = task.args();
        if (!args.getString("Dimension").equals(allay.level().dimension().location().toString())) return;
        if (state.plan == null || !task.equals(state.planTask)) {
            Block material = BuiltInRegistries.BLOCK.get(new ResourceLocation(args.getString("Material")));
            state.plan = new Blueprint(Blueprint.Kind.valueOf(args.getString("Kind")),
                    BlockPos.of(args.getLong("Origin")), Direction.from2DDataValue(args.getInt("Direction")),
                    args.getInt("Width"), args.getInt("Depth"), args.getInt("Height"), material.defaultBlockState());
            state.planTask = task;
        }
        if (state.cooldown > 0) return;
        ServerLevel level = (ServerLevel) allay.level();
        for (int checked = 0; checked < 200; checked++) {
            if (state.plan.done()) {
                state.plan = null;
                finish(data, owner, "Построил!");
                return;
            }
            BlockPos pos = state.plan.pos();
            if (level.isOutsideBuildHeight(pos)) {
                state.plan.next();
                continue;
            }
            if (!level.isLoaded(pos)) return;
            BlockState planned = state.plan.state();
            BlockState current = level.getBlockState(pos);
            boolean wrong = planned == null
                    ? !current.isAir() && !(current.getBlock() instanceof DoorBlock) && insidePlan(pos, args)
                    : !current.is(planned.getBlock()) && !current.canBeReplaced();
            if (wrong && data.isBlockBreakingAllowed() && BlockRules.breakable(level, pos)) {
                breakBlock(allay, data, state, pos);
                return; // к этой клетке вернёмся на следующем тике
            }
            if (planned != null && current.canBeReplaced() && !current.is(planned.getBlock())) {
                flyTo(allay, Vec3.atCenterOf(pos).add(0, 1, 0));
                if (!near(allay, pos)) return;
                if (planned.getBlock() instanceof DoorBlock) {
                    level.setBlock(pos, planned, 18);
                    level.setBlock(pos.above(), planned.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
                } else {
                    level.setBlockAndUpdate(pos, planned);
                }
                allay.swing(InteractionHand.MAIN_HAND);
                state.cooldown = 3;
                state.plan.next();
                return;
            }
            state.plan.next();
        }
    }

    /** Пустые клетки расчищаем только выше пола и ниже крыши. */
    private static boolean insidePlan(BlockPos pos, CompoundTag args) {
        int y = pos.getY() - BlockPos.of(args.getLong("Origin")).getY();
        return y >= 0 && y < args.getInt("Height");
    }
}
