package com.example.sheeptrio;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class SheepTrio extends TamableAnimal {
    private boolean guard = true;
    private Block mineBlock;
    private int mineLeft;

    public SheepTrio(EntityType<? extends SheepTrio> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(3, new MineGoal(this));
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 6, 2, false));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, true) {
            @Override
            public boolean canUse() {
                return guard && isTame() && super.canUse();
            }
        });
    }

    private final SimpleContainer inventory = new SimpleContainer(27);

    // от себя: учёный лечит хозяина, когда тому плохо
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && tickCount % 100 == 0 && getOwner() instanceof Player owner
                && owner.getHealth() < 8 && distanceToSqr(owner) < 100) {
            owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            think(owner, "Ты ранен, лечу тебя!");
        }
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        inventory.removeAllItems().forEach(this::spawnAtLocation);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide) {
            if (!isTame()) {
                tame(player);
                say(player, "Собеседник", "Привет! Теперь мы команда. Напиши в чат «помощь».");
            } else if (isOwnedBy(player)) {
                player.openMenu(new SimpleMenuProvider(
                        (id, playerInventory, p) -> ChestMenu.threeRows(id, playerInventory, inventory), getDisplayName()));
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    static void say(Player player, String head, String text) {
        player.sendSystemMessage(Component.literal("[" + head + "] " + text));
    }

    void think(Player owner, String thought) {
        say(owner, "Учёный", thought);
        ((ServerLevel) level()).sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 1.8, getZ(), 30, 0.4, 0.3, 0.4, 0.5);
    }

    void follow() {
        setOrderedToSit(false);
        setInSittingPose(false);
    }

    void stay() {
        mineLeft = 0;
        setTarget(null);
        getNavigation().stop();
        setOrderedToSit(true);
    }

    void setGuard(boolean value) {
        guard = value;
        if (!value) setTarget(null);
    }

    void mine(Block block) {
        follow();
        mineBlock = block;
        mineLeft = 10;
    }

    String report() {
        int monsters = level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(16)).size();
        return "Анализ: монстров рядом " + monsters + ", моё здоровье " + (int) getHealth() + "/40, "
                + (level().isDay() ? "сейчас день." : "сейчас ночь, будь осторожен.");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Guard", guard);
        tag.put("Inventory", inventory.createTag());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        inventory.fromTag(tag.getList("Inventory", Tag.TAG_COMPOUND));
        if (tag.contains("Guard")) guard = tag.getBoolean("Guard");
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    static class MineGoal extends Goal {
        private final SheepTrio sheep;
        private BlockPos target;
        private int time;

        MineGoal(SheepTrio sheep) {
            this.sheep = sheep;
        }

        @Override
        public boolean canUse() {
            return sheep.mineLeft > 0 && !sheep.isOrderedToSit() && sheep.getTarget() == null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            target = null;
        }

        @Override
        public void tick() {
            Level level = sheep.level();
            if (target == null || !level.getBlockState(target).is(sheep.mineBlock)) {
                target = find();
                time = 0;
                if (target == null) {
                    sheep.mineLeft = 0;
                    if (sheep.getOwner() instanceof Player p) say(p, "Собеседник", "Рядом таких блоков больше нет.");
                    return;
                }
            }
            sheep.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
            time++;
            if (sheep.distanceToSqr(target.getX() + 0.5, target.getY(), target.getZ() + 0.5) > 16) {
                sheep.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.1);
                if (time > 200) {
                    sheep.mineLeft = 0;
                    if (sheep.getOwner() instanceof Player p) say(p, "Собеседник", "Не могу туда добраться.");
                }
            } else if (time >= 20) {
                level.destroyBlock(target, true, sheep);
                sheep.mineLeft--;
                target = null;
                if (sheep.mineLeft == 0 && sheep.getOwner() instanceof Player p) say(p, "Собеседник", "Готово!");
            }
        }

        private BlockPos find() {
            BlockPos center = sheep.blockPosition();
            BlockPos best = null;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -1, -8), center.offset(8, 5, 8))) {
                BlockState state = sheep.level().getBlockState(pos);
                if (state.is(sheep.mineBlock) && (best == null || pos.distSqr(center) < best.distSqr(center))) {
                    best = pos.immutable();
                }
            }
            return best;
        }
    }
}
