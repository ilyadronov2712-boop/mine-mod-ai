package com.example.sheeptrio;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AllayHelper extends TamableAnimal {
    private static final class Job {
        final String name;
        final Predicate<BlockState> wanted;
        int left;

        Job(String name, Predicate<BlockState> wanted, int left) {
            this.name = name;
            this.wanted = wanted;
            this.left = left;
        }
    }

    private static final Pattern NUMBER = Pattern.compile("\\d{1,9}");

    private final SimpleContainer inventory = new SimpleContainer(27);
    private Blueprint plan;
    private final ArrayDeque<Job> jobs = new ArrayDeque<>();
    private BlockPos mineTarget;
    private BlockPos chest;
    private EntityType<?> prey;
    private int preyLeft;
    private int collectTime;
    private boolean depositing;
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
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 5);
    }

    private void say(Player player, String text) {
        SheepTrio.say(player, "Эллей", text);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide) {
            if (!isTame()) {
                tame(player);
                say(player, "Теперь я твой помощник. Напиши «эллей помощь».");
            } else if (isOwnedBy(player)) {
                ItemStack held = player.getItemInHand(hand);
                if (held.getItem() instanceof ArmorItem armor) {
                    equip(armor.getEquipmentSlot(), held);
                    say(player, "Надел!");
                } else if (held.getItem() instanceof TieredItem) {
                    equip(EquipmentSlot.MAINHAND, held);
                    say(player, "Взял в руку!");
                } else {
                    player.openMenu(new SimpleMenuProvider(
                            (id, playerInventory, p) -> ChestMenu.threeRows(id, playerInventory, inventory), getDisplayName()));
                }
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void equip(EquipmentSlot slot, ItemStack held) {
        ItemStack old = getItemBySlot(slot);
        setItemSlot(slot, held.split(1));
        setGuaranteedDrop(slot);
        store(old);
    }

    private void store(ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack rest = inventory.addItem(stack);
        if (!rest.isEmpty()) spawnAtLocation(rest);
    }

    private void stopTasks() {
        plan = null;
        jobs.clear();
        mineTarget = null;
        prey = null;
        collectTime = 0;
        depositing = false;
    }

    void command(ServerPlayer player, String text) {
        text = text.replaceFirst("^(эллей|элей|эллай|аллей|алей|олей)[,.!]?", "").trim();
        if (text.contains("помощь")) {
            say(player, "построй дом из дерева/булыжника, стена, башня; добудь 20 дерева и 10 железа; сломай;");
            say(player, "убей паука/зомби/крипера/скелета/корову/овцу/свинью/курицу; бей; не бей; собери;");
            say(player, "сундук (смотри на него); сложи; сними; за мной; вернись; стой тут; прекрати. Правый клик: инвентарь.");
        } else if (text.contains("стой") || text.contains("стоп")) {
            stopTasks();
            staying = true;
            say(player, "Остановился.");
        } else if (text.contains("прекрати") || text.contains("хватит") || text.contains("отмена")) {
            stopTasks();
            staying = false;
            say(player, "Прекратил.");
        } else if (text.contains("за мной") || text.contains("вернись") || text.contains("ко мне")) {
            stopTasks();
            staying = false;
            say(player, "Лечу!");
        } else if (text.contains("убей") || text.contains("убить")) {
            hunt(player, text);
        } else if (text.contains("не бей")) {
            guard = false;
            say(player, "Не нападаю.");
        } else if (text.contains("бей") || text.contains("защищай")) {
            guard = true;
            staying = false;
            say(player, "Охраняю!");
        } else if (text.contains("сними")) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                store(getItemBySlot(slot));
                setItemSlot(slot, ItemStack.EMPTY);
            }
            say(player, "Снял всё в инвентарь.");
        } else if (text.contains("слож") || text.contains("выгрузи")) {
            if (chest == null) say(player, "Сначала посмотри на сундук и напиши «эллей сундук».");
            else {
                stopTasks();
                depositing = true;
                say(player, "Несу в сундук.");
            }
        } else if (text.contains("сундук")) {
            BlockPos pos = lookedAt(player);
            if (pos == null || HopperBlockEntity.getContainerAt(level(), pos) == null) say(player, "Посмотри прямо на сундук.");
            else {
                chest = pos;
                say(player, "Запомнил сундук.");
            }
        } else if (text.contains("собери")) {
            stopTasks();
            collectTime = 400;
            say(player, "Собираю вещи вокруг.");
        } else if (text.contains("дом") || text.contains("стен") || text.contains("башн")) {
            build(player, text);
        } else if (text.contains("сломай")) {
            BlockPos pos = lookedAt(player);
            if (pos == null || !breakable(pos)) say(player, "Посмотри на блок, который можно сломать.");
            else {
                stopTasks();
                staying = false;
                Block block = level().getBlockState(pos).getBlock();
                jobs.add(new Job(block.getName().getString(), s -> s.is(block), 1));
                mineTarget = pos;
                say(player, "Ломаю!");
            }
        } else if (text.contains("добыв") || text.contains("добудь") || text.contains("копай") || text.contains("набери")) {
            gather(player, text);
        } else {
            say(player, "Не понял. Напиши «эллей помощь».");
        }
    }

    private BlockPos lookedAt(Player player) {
        HitResult hit = player.pick(20, 1, false);
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block.getBlockPos() : null;
    }

    private static int number(String text, int fallback) {
        Matcher m = NUMBER.matcher(text);
        return m.find() ? Math.max(1, Integer.parseInt(m.group())) : fallback;
    }

    private static boolean endless(String text) {
        return text.contains("бесконеч") || text.contains("без огранич") || text.contains("безгранич")
                || text.contains("всё") || text.contains("все ");
    }

    private void gather(ServerPlayer player, String text) {
        stopTasks();
        staying = false;
        for (String part : text.split(",| и ")) {
            int count = number(part, endless(text) ? Integer.MAX_VALUE : 16);
            Block exact = byId(part);
            if (exact != null) jobs.add(new Job(exact.getName().getString(), s -> s.is(exact), count));
            else if (part.contains("дерев") || part.contains("брев")) jobs.add(new Job("дерево", s -> s.is(BlockTags.LOGS), count));
            else if (part.contains("булыж") || part.contains("камн") || part.contains("камен") && !part.contains("угол"))
                jobs.add(new Job("камень", s -> s.is(Blocks.STONE) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.DEEPSLATE), count));
            else if (part.contains("желез")) jobs.add(new Job("железо", s -> s.is(BlockTags.IRON_ORES), count));
            else if (part.contains("угол") || part.contains("угл")) jobs.add(new Job("уголь", s -> s.is(BlockTags.COAL_ORES), count));
            else if (part.contains("алмаз")) jobs.add(new Job("алмазы", s -> s.is(BlockTags.DIAMOND_ORES), count));
            else if (part.contains("изумруд")) jobs.add(new Job("изумруды", s -> s.is(BlockTags.EMERALD_ORES), count));
            else if (part.contains("золот")) jobs.add(new Job("золото", s -> s.is(BlockTags.GOLD_ORES), count));
            else if (part.contains("мед")) jobs.add(new Job("медь", s -> s.is(BlockTags.COPPER_ORES), count));
            else if (part.contains("редстоун")) jobs.add(new Job("редстоун", s -> s.is(BlockTags.REDSTONE_ORES), count));
            else if (part.contains("лазурит")) jobs.add(new Job("лазурит", s -> s.is(BlockTags.LAPIS_ORES), count));
            else if (part.contains("лист")) jobs.add(new Job("листва", s -> s.is(BlockTags.LEAVES), count));
            else {
                Block block = byName(part);
                if (block != null) jobs.add(new Job(block.getName().getString(), s -> s.is(block), count));
            }
        }
        if (jobs.isEmpty()) {
            BlockPos pos = lookedAt(player);
            if (pos == null || !breakable(pos)) {
                say(player, "Напиши, что добыть, или посмотри на блок.");
                return;
            }
            Block block = level().getBlockState(pos).getBlock();
            jobs.add(new Job(block.getName().getString(), s -> s.is(block), number(text, endless(text) ? Integer.MAX_VALUE : 16)));
        }
        say(player, "Добываю!");
    }

    private static Block byId(String text) {
        int start = text.indexOf("minecraft:");
        if (start < 0) return null;
        ResourceLocation id = ResourceLocation.tryParse(text.substring(start).split(" ")[0]);
        Block block = id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(id);
        return block == Blocks.AIR ? null : block;
    }

    // порядок важен: сначала более точные названия
    private static Block byName(String t) {
        if (t.contains("темн") && t.contains("дуб")) return Blocks.DARK_OAK_PLANKS;
        if (t.contains("дуб")) return Blocks.OAK_PLANKS;
        if (t.contains("елов") || t.contains("ели")) return Blocks.SPRUCE_PLANKS;
        if (t.contains("берез") || t.contains("берёз")) return Blocks.BIRCH_PLANKS;
        if (t.contains("тропич") || t.contains("джунгл")) return Blocks.JUNGLE_PLANKS;
        if (t.contains("акаци")) return Blocks.ACACIA_PLANKS;
        if (t.contains("мангр")) return Blocks.MANGROVE_PLANKS;
        if (t.contains("вишн") || t.contains("сакур")) return Blocks.CHERRY_PLANKS;
        if (t.contains("бамбук")) return Blocks.BAMBOO_PLANKS;
        if (t.contains("незерск") || t.contains("адск")) return Blocks.NETHER_BRICKS;
        if (t.contains("каменн") && t.contains("кирпич")) return Blocks.STONE_BRICKS;
        if (t.contains("сланц")) return Blocks.DEEPSLATE_BRICKS;
        if (t.contains("кирпич")) return Blocks.BRICKS;
        if (t.contains("песчаник")) return Blocks.SANDSTONE;
        if (t.contains("кварц")) return Blocks.QUARTZ_BLOCK;
        if (t.contains("призмарин")) return Blocks.PRISMARINE_BRICKS;
        if (t.contains("пурпур")) return Blocks.PURPUR_BLOCK;
        if (t.contains("обсидиан")) return Blocks.OBSIDIAN;
        if (t.contains("стекл")) return Blocks.GLASS;
        if (t.contains("бел")) return Blocks.WHITE_CONCRETE;
        if (t.contains("черн") || t.contains("чёрн")) return Blocks.BLACK_CONCRETE;
        if (t.contains("красн")) return Blocks.RED_CONCRETE;
        if (t.contains("син")) return Blocks.BLUE_CONCRETE;
        if (t.contains("зелен") || t.contains("зелён")) return Blocks.GREEN_CONCRETE;
        if (t.contains("желт") || t.contains("жёлт")) return Blocks.YELLOW_CONCRETE;
        if (t.contains("песок") || t.contains("песк")) return Blocks.SAND;
        if (t.contains("земл")) return Blocks.DIRT;
        if (t.contains("грави")) return Blocks.GRAVEL;
        if (t.contains("глин")) return Blocks.CLAY;
        if (t.contains("снег") || t.contains("снеж")) return Blocks.SNOW_BLOCK;
        if (t.contains("лед") || t.contains("льд") || t.contains("лёд")) return Blocks.ICE;
        if (t.contains("незеррак")) return Blocks.NETHERRACK;
        if (t.contains("светокам")) return Blocks.GLOWSTONE;
        if (t.contains("обломк")) return Blocks.ANCIENT_DEBRIS;
        if (t.contains("тыкв")) return Blocks.PUMPKIN;
        if (t.contains("арбуз")) return Blocks.MELON;
        if (t.contains("булыж")) return Blocks.COBBLESTONE;
        if (t.contains("камн") || t.contains("камен")) return Blocks.STONE;
        return null;
    }

    private void hunt(ServerPlayer player, String text) {
        EntityType<?> type = null;
        if (text.contains("паук")) type = EntityType.SPIDER;
        else if (text.contains("зомби")) type = EntityType.ZOMBIE;
        else if (text.contains("крипер")) type = EntityType.CREEPER;
        else if (text.contains("скелет")) type = EntityType.SKELETON;
        else if (text.contains("коров")) type = EntityType.COW;
        else if (text.contains("овц") || text.contains("овец")) type = EntityType.SHEEP;
        else if (text.contains("свин")) type = EntityType.PIG;
        else if (text.contains("кур")) type = EntityType.CHICKEN;
        if (type == null) {
            say(player, "Кого? Паука, зомби, крипера, скелета, корову, овцу, свинью или курицу.");
            return;
        }
        stopTasks();
        staying = false;
        prey = type;
        preyLeft = number(text, 1);
        say(player, "Иду на охоту!");
    }

    private void build(ServerPlayer player, String text) {
        stopTasks();
        staying = false;
        Block material = byId(text);
        if (material == null) material = byName(text);
        if (material == null) material = Blocks.OAK_PLANKS;

        // числа по порядку: ширина, длина, высота (у стены и башни второе число это высота)
        int[] sizes = new int[3];
        Matcher m = NUMBER.matcher(text);
        for (int i = 0; i < 3 && m.find(); i++) sizes[i] = Math.min(10000, Integer.parseInt(m.group()));

        Blueprint.Kind kind = text.contains("дом") ? Blueprint.Kind.HOUSE
                : text.contains("стен") ? Blueprint.Kind.WALL : Blueprint.Kind.TOWER;
        int width, depth, height;
        if (kind == Blueprint.Kind.HOUSE) {
            width = Math.max(5, sizes[0] == 0 ? 11 : sizes[0]);
            depth = Math.max(5, sizes[1] == 0 ? width : sizes[1]);
            height = Math.max(3, sizes[2] == 0 ? 5 : sizes[2]);
        } else if (kind == Blueprint.Kind.WALL) {
            width = sizes[0] == 0 ? 9 : sizes[0];
            depth = 1;
            height = sizes[1] == 0 ? 3 : sizes[1];
        } else {
            width = Math.max(3, sizes[0] == 0 ? 3 : sizes[0]);
            depth = width;
            height = sizes[1] == 0 ? 8 : sizes[1];
        }
        height = Math.min(height, 300);
        Direction forward = player.getDirection();
        plan = new Blueprint(kind, player.blockPosition().relative(forward, 3), forward,
                width, depth, height, material.defaultBlockState());
        say(player, "Строю " + width + "×" + depth + ", высота " + height + ". Напиши «эллей стой», чтобы отменить.");
    }

    // не трогаем бедрок, сундуки, печи и прочие блоки с содержимым
    private boolean breakable(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        return !state.isAir() && state.getDestroySpeed(level(), pos) >= 0 && !state.hasBlockEntity();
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

    private void attack(LivingEntity enemy) {
        flyTo(enemy.position().add(0, 0.5, 0));
        if (distanceToSqr(enemy) < 4 && cooldown == 0) {
            swing(InteractionHand.MAIN_HAND);
            enemy.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
            cooldown = 15;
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
        if (guard && !staying) { // «стой тут» значит никуда не улетать
            Monster enemy = level().getEntitiesOfClass(Monster.class, owner.getBoundingBox().inflate(10), LivingEntity::isAlive)
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (enemy != null) {
                attack(enemy);
                return;
            }
        }
        if (collectTime > 0) collect(owner);
        else if (prey != null) chase(owner);
        else if (plan != null) place(owner);
        else if (depositing) deposit(owner);
        else if (!jobs.isEmpty()) mine(owner);
        else if (!staying && distanceToSqr(owner) > 9) flyTo(owner.position().add(0, 1.8, 0));
        else setDeltaMovement(Vec3.ZERO);
    }

    private void chase(Player owner) {
        // не трогаем прирученных и названных биркой
        LivingEntity target = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32),
                        e -> e.getType() == prey && e.isAlive() && !e.hasCustomName()
                                && !(e instanceof TamableAnimal t && t.isTame()))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (target == null) {
            prey = null;
            say(owner, "Таких рядом больше нет.");
            return;
        }
        attack(target);
        if (!target.isAlive()) {
            collectTime = 60; // подбираем добычу, потом продолжаем
            if (--preyLeft <= 0) {
                prey = null;
                say(owner, "Охота окончена!");
            }
        }
    }

    private void collect(Player owner) {
        collectTime--;
        ItemEntity item = level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(10), ItemEntity::isAlive)
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (item == null) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        flyTo(item.position());
        if (distanceToSqr(item) < 2.5) {
            ItemStack rest = inventory.addItem(item.getItem().copy());
            if (rest.isEmpty()) item.discard();
            else {
                item.setItem(rest);
                collectTime = 0;
                say(owner, "Инвентарь полон.");
            }
        }
    }

    private void deposit(Player owner) {
        flyTo(Vec3.atCenterOf(chest).add(0, 1, 0));
        if (position().distanceToSqr(Vec3.atCenterOf(chest)) > 6) return;
        depositing = false;
        Container target = HopperBlockEntity.getContainerAt(level(), chest);
        if (target == null) {
            say(owner, "Сундука там больше нет.");
            chest = null;
            return;
        }
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            inventory.setItem(i, HopperBlockEntity.addItem(null, target, inventory.getItem(i), null));
        }
        if (inventoryFull()) jobs.clear();
        say(owner, inventory.isEmpty() ? "Всё сложил в сундук!" : "Сундук полон, остальное у меня.");
    }

    private void place(Player owner) {
        int placed = 0;
        // пустые клетки пропускаем быстро, но ставим не больше 4 блоков за тик
        for (int checked = 0; checked < 2000 && placed < 4; checked++) {
            if (plan.done()) {
                plan = null;
                say(owner, "Готово!");
                return;
            }
            BlockPos pos = plan.pos();
            if (!level().isOutsideBuildHeight(pos)) {
                if (!level().isLoaded(pos)) break; // ждём, пока хозяин подойдёт ближе
                BlockState state = plan.state();
                // ставим только в пустое место, чтобы ничего не испортить
                if (state != null && level().getBlockState(pos).canBeReplaced()) {
                    if (state.getBlock() instanceof DoorBlock) {
                        if (level().getBlockState(pos.above()).canBeReplaced()) {
                            level().setBlock(pos, state, 18);
                            level().setBlock(pos.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
                        }
                    } else {
                        level().setBlockAndUpdate(pos, state);
                    }
                    placed++;
                }
            }
            plan.next();
        }
        if (!plan.done()) flyTo(Vec3.atCenterOf(plan.pos()).add(0, 1, 0));
    }

    private void mine(Player owner) {
        if (inventoryFull()) {
            if (chest != null) depositing = true;
            else {
                jobs.clear();
                say(owner, "Инвентарь полон. Назначь сундук, и я буду складывать туда сам.");
            }
            return;
        }
        Job job = jobs.peek();
        if (mineTarget == null || !job.wanted.test(level().getBlockState(mineTarget))) {
            mineTarget = find(job);
            if (mineTarget == null) {
                say(owner, "Рядом больше нет: " + job.name);
                finishJob(owner);
                return;
            }
        }
        flyTo(Vec3.atCenterOf(mineTarget).add(0, 0.8, 0));
        if (cooldown > 0 || position().distanceToSqr(Vec3.atCenterOf(mineTarget)) > 4) return;
        BlockState state = level().getBlockState(mineTarget);
        for (ItemStack drop : Block.getDrops(state, (ServerLevel) level(), mineTarget, null, this, new ItemStack(Items.DIAMOND_PICKAXE))) {
            store(drop);
        }
        swing(InteractionHand.MAIN_HAND);
        level().destroyBlock(mineTarget, false, this);
        mineTarget = null;
        cooldown = 10;
        if (--job.left <= 0) finishJob(owner);
    }

    private boolean inventoryFull() {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).isEmpty()) return false;
        }
        return true;
    }

    private void finishJob(Player owner) {
        jobs.poll();
        mineTarget = null;
        if (jobs.isEmpty()) {
            say(owner, "Добыча окончена!");
            depositing = chest != null;
        }
    }

    private BlockPos find(Job job) {
        BlockPos center = blockPosition();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-24, -16, -24), center.offset(24, 10, 24))) {
            if (job.wanted.test(level().getBlockState(pos)) && breakable(pos)
                    && (best == null || pos.distSqr(center) < best.distSqr(center))) {
                best = pos.immutable();
            }
        }
        return best;
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        inventory.removeAllItems().forEach(this::spawnAtLocation);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Inventory", inventory.createTag());
        tag.putBoolean("Guard", guard);
        if (chest != null) tag.put("Chest", NbtUtils.writeBlockPos(chest));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ListTag items = tag.getList("Inventory", Tag.TAG_COMPOUND);
        inventory.fromTag(items);
        if (tag.contains("Guard")) guard = tag.getBoolean("Guard");
        if (tag.contains("Chest")) chest = NbtUtils.readBlockPos(tag.getCompound("Chest"));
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
