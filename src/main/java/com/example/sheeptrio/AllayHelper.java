package com.example.sheeptrio;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Comparator;

public class AllayHelper extends TamableAnimal {
    private record Placement(BlockPos pos, BlockState state) {}

    private final ArrayDeque<Placement> plan = new ArrayDeque<>();
    private Block mineBlock;
    private BlockPos mineTarget;
    private int mineLeft;
    private int cooldown;
    private boolean guard = true;
    private boolean staying;

    public AllayHelper(EntityType<? extends AllayHelper> type, Level level) {
        super(type, level);
        noPhysics = true; // пролетает сквозь стены, поэтому не застревает
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    private void say(Player player, String text) {
        SheepTrio.say(player, "Эллей", text);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide) {
            if (!isTame()) tame(player);
            if (isOwnedBy(player)) say(player, "Напиши «эллей помощь».");
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void stopTasks() {
        plan.clear();
        mineLeft = 0;
        mineTarget = null;
    }

    void command(ServerPlayer player, String text) {
        if (text.contains("помощь")) {
            say(player, "эллей: дом, стена, башня, добывай, сломай, бей, не бей, за мной, стой");
        } else if (text.contains("стой") || text.contains("стоп")) {
            stopTasks();
            staying = true;
            say(player, "Остановился.");
        } else if (text.contains("за мной")) {
            stopTasks();
            staying = false;
            say(player, "Лечу!");
        } else if (text.contains("не бей")) {
            guard = false;
            say(player, "Не нападаю.");
        } else if (text.contains("бей") || text.contains("защищай")) {
            guard = true;
            staying = false;
            say(player, "Охраняю!");
        } else if (text.contains("дом") || text.contains("стен") || text.contains("башн")) {
            stopTasks();
            staying = false;
            Direction forward = player.getDirection();
            BlockPos origin = player.blockPosition().relative(forward, 3);
            if (text.contains("дом")) planHouse(origin, forward);
            else if (text.contains("стен")) planWall(origin, forward);
            else planTower(origin, forward);
            say(player, "Строю перед тобой!");
        } else if (text.contains("добыв") || text.contains("добудь") || text.contains("копай") || text.contains("сломай")) {
            HitResult hit = player.pick(20, 1, false);
            if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
                say(player, "Посмотри на нужный блок и напиши ещё раз.");
                return;
            }
            BlockPos pos = block.getBlockPos();
            if (!breakable(pos)) {
                say(player, "Этот блок ломать нельзя.");
                return;
            }
            stopTasks();
            staying = false;
            mineBlock = level().getBlockState(pos).getBlock();
            mineTarget = pos;
            mineLeft = text.contains("сломай") ? 1 : 16;
            say(player, mineLeft == 1 ? "Ломаю!" : "Добываю: " + mineBlock.getName().getString());
        } else {
            say(player, "Не понял. Напиши «эллей помощь».");
        }
    }

    void mineNamed(ServerPlayer player, Block block) {
        stopTasks();
        staying = false;
        mineBlock = block;
        mineLeft = 16; // ближайший блок найдётся в mine()
        say(player, "Ищу: " + block.getName().getString());
    }

    // не трогаем бедрок, сундуки, печи и прочие блоки с содержимым
    private boolean breakable(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        return !state.isAir() && state.getDestroySpeed(level(), pos) >= 0 && !state.hasBlockEntity();
    }

    private void add(BlockPos origin, Direction forward, int x, int y, int z, BlockState state) {
        plan.add(new Placement(origin.relative(forward, z).relative(forward.getClockWise(), x).above(y), state));
    }

    private void planHouse(BlockPos o, Direction f) {
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
        for (int x = -3; x <= 3; x++)
            for (int z = 0; z <= 6; z++) add(o, f, x, -1, z, planks);
        for (int y = 0; y < 4; y++)
            for (int x = -3; x <= 3; x++)
                for (int z = 0; z <= 6; z++) {
                    boolean sideX = Math.abs(x) == 3, sideZ = z == 0 || z == 6;
                    if (!sideX && !sideZ) continue;
                    if (x == 0 && z == 0 && y < 2) continue; // проём двери
                    BlockState state = planks;
                    if (sideX && sideZ) state = Blocks.OAK_LOG.defaultBlockState();
                    else if (y == 1 && (x == 0 || z == 3 || (z == 0 && Math.abs(x) == 2))) state = Blocks.GLASS.defaultBlockState();
                    add(o, f, x, y, z, state);
                }
        for (int x = -3; x <= 3; x++)
            for (int z = 0; z <= 6; z++) add(o, f, x, 4, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
        add(o, f, 0, 0, 0, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, f));
        add(o, f, -2, 0, 5, Blocks.TORCH.defaultBlockState());
        add(o, f, 2, 0, 5, Blocks.TORCH.defaultBlockState());
    }

    private void planWall(BlockPos o, Direction f) {
        for (int y = 0; y < 3; y++)
            for (int x = -4; x <= 4; x++) add(o, f, x, y, 0, Blocks.COBBLESTONE.defaultBlockState());
    }

    private void planTower(BlockPos o, Direction f) {
        for (int y = 0; y < 8; y++)
            for (int x = -1; x <= 1; x++)
                for (int z = 0; z <= 2; z++)
                    if ((x != 0 || z != 1) && !(x == 0 && z == 0 && y < 2))
                        add(o, f, x, y, z, Blocks.COBBLESTONE.defaultBlockState());
    }

    private void flyTo(Vec3 goal) {
        Vec3 d = goal.subtract(position());
        double length = d.length();
        setDeltaMovement(length < 0.1 ? Vec3.ZERO : d.scale(Math.min(0.45, length * 0.25) / length));
        if (d.horizontalDistanceSqr() > 0.05) {
            setYRot((float) (Math.atan2(d.z, d.x) * 180 / Math.PI) - 90);
            yBodyRot = getYRot();
            yHeadRot = getYRot();
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (cooldown > 0) cooldown--;
        if (!(getOwner() instanceof Player owner)) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (guard) {
            Monster enemy = level().getEntitiesOfClass(Monster.class, owner.getBoundingBox().inflate(10), LivingEntity::isAlive)
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (enemy != null) {
                flyTo(enemy.position().add(0, 0.5, 0));
                if (distanceToSqr(enemy) < 4 && cooldown == 0) {
                    enemy.hurt(damageSources().mobAttack(this), 8);
                    cooldown = 15;
                }
                return;
            }
        }
        if (!plan.isEmpty()) build(owner);
        else if (mineLeft > 0) mine(owner);
        else if (!staying && distanceToSqr(owner) > 9) flyTo(owner.position().add(0, 1.8, 0));
        else setDeltaMovement(Vec3.ZERO);
    }

    private void build(Player owner) {
        Placement next = plan.peek();
        flyTo(Vec3.atCenterOf(next.pos()).add(0, 1, 0));
        if (cooldown > 0 || position().distanceToSqr(Vec3.atCenterOf(next.pos())) > 16) return;
        plan.poll();
        // ставим только в пустое место, чтобы ничего не испортить
        if (level().getBlockState(next.pos()).canBeReplaced()) {
            if (next.state().getBlock() instanceof DoorBlock) {
                if (level().getBlockState(next.pos().above()).canBeReplaced()) {
                    level().setBlock(next.pos(), next.state(), 18);
                    level().setBlock(next.pos().above(), next.state().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
                }
            } else {
                level().setBlockAndUpdate(next.pos(), next.state());
            }
            cooldown = 2;
        }
        if (plan.isEmpty()) say(owner, "Готово!");
    }

    private void mine(Player owner) {
        if (mineTarget == null || !level().getBlockState(mineTarget).is(mineBlock)) {
            mineTarget = find();
            if (mineTarget == null) {
                mineLeft = 0;
                say(owner, "Рядом таких блоков больше нет.");
                return;
            }
        }
        flyTo(Vec3.atCenterOf(mineTarget).add(0, 0.8, 0));
        if (cooldown > 0 || position().distanceToSqr(Vec3.atCenterOf(mineTarget)) > 4) return;
        BlockState state = level().getBlockState(mineTarget);
        // добыча падает прямо к хозяину
        for (ItemStack drop : Block.getDrops(state, (ServerLevel) level(), mineTarget, null, this, new ItemStack(Items.DIAMOND_PICKAXE))) {
            Block.popResource(level(), owner.blockPosition(), drop);
        }
        level().destroyBlock(mineTarget, false, this);
        mineTarget = null;
        cooldown = 10;
        if (--mineLeft == 0) say(owner, "Готово!");
    }

    private BlockPos find() {
        BlockPos center = blockPosition();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-16, -8, -16), center.offset(16, 8, 16))) {
            if (level().getBlockState(pos).is(mineBlock) && breakable(pos)
                    && (best == null || pos.distSqr(center) < best.distSqr(center))) {
                best = pos.immutable();
            }
        }
        return best;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }
}
