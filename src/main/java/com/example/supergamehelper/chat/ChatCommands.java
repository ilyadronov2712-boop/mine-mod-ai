package com.example.supergamehelper.chat;

import com.example.supergamehelper.SuperGameHelper;
import com.example.supergamehelper.ai.AllayController;
import com.example.supergamehelper.building.Blueprint;
import com.example.supergamehelper.capability.AllayHelperCapability;
import com.example.supergamehelper.capability.ChatTask;
import com.example.supergamehelper.capability.IAllayHelperData;
import com.example.supergamehelper.capability.WorkMode;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Mod.EventBusSubscriber(modid = SuperGameHelper.MOD_ID)
public final class ChatCommands {
    private static final String NAME = "^(эллей|элей|эллай|аллей|алей|олей)[,.!]?";
    private static final Pattern NUMBER = Pattern.compile("\\d{1,4}");

    private ChatCommands() {}

    @SubscribeEvent
    public static void chat(ServerChatEvent event) {
        String text = event.getRawText().toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
        if (!text.matches("(?s)" + NAME + ".*")) return;
        ServerPlayer player = event.getPlayer();
        String command = text.replaceFirst(NAME, "").trim();
        player.server.execute(() -> run(player, command));
    }

    private static boolean mine(Allay allay, IAllayHelperData data, ServerPlayer player) {
        UUID owner = data.getOwner() != null ? data.getOwner()
                : allay.getBrain().getMemory(MemoryModuleType.LIKED_PLAYER).orElse(player.getUUID());
        return owner.equals(player.getUUID());
    }

    private static void run(ServerPlayer player, String text) {
        Allay allay = player.serverLevel()
                .getEntitiesOfClass(Allay.class, player.getBoundingBox().inflate(64), a -> a.isAlive()
                        && AllayHelperCapability.get(a).map(d -> mine(a, d, player)).orElse(false))
                .stream().min(Comparator.comparingDouble(a -> a.distanceToSqr(player))).orElse(null);
        if (allay == null) {
            AllayController.say(player, "Рядом нет твоего Эллея.");
            return;
        }
        AllayHelperCapability.get(allay).ifPresent(data -> {
            data.setOwner(player.getUUID());
            apply(player, data, text);
        });
    }

    private static void start(IAllayHelperData data, WorkMode mode, ChatTask task) {
        data.setBuildArea(null);
        data.setChatTask(task);
        data.setWorkMode(mode);
    }

    private static HitResult look(ServerPlayer player) {
        return player.pick(20, 1, false);
    }

    private static int[] numbers(String text) {
        int[] found = new int[3];
        Matcher matcher = NUMBER.matcher(text);
        for (int i = 0; i < 3 && matcher.find(); i++) found[i] = Integer.parseInt(matcher.group());
        return found;
    }

    private static int size(int asked, int fallback, int min, int max) {
        return Math.max(min, Math.min(max, asked == 0 ? fallback : asked));
    }

    private static void apply(ServerPlayer player, IAllayHelperData data, String text) {
        if (text.contains("не ломай") || text.contains("нельзя ломать")) {
            data.setBlockBreakingAllowed(false);
            AllayController.say(player, "Больше не ломаю.");
        } else if (text.contains("можно ломать")) {
            data.setBlockBreakingAllowed(true);
            AllayController.say(player, "Теперь могу ломать.");
        } else if (text.contains("помощь")) {
            AllayController.say(player, "за мной, стой, отмена, собери, сундук, сложи, расчисти 5 5 4, "
                    + "сломай, добудь 20 дерева, построй дом 7 7 4 из дуба, стена 9 3, башня 5 10, не ломай");
        } else if (text.contains("за мной") || text.contains("ко мне") || text.contains("вернись")) {
            start(data, WorkMode.FOLLOW, null);
            AllayController.say(player, "Лечу!");
        } else if (text.contains("отмена") || text.contains("свободен") || text.contains("гуляй")) {
            start(data, WorkMode.VANILLA, null);
            AllayController.say(player, "Хорошо, веду себя как обычно.");
        } else if (text.contains("стой") || text.contains("стоп")) {
            start(data, WorkMode.STAY, null);
            AllayController.say(player, "Жду здесь.");
        } else if (text.contains("собери")) {
            start(data, WorkMode.COLLECT, null);
            AllayController.say(player, "Собираю.");
        } else if (text.contains("слож") || text.contains("выгрузи")) {
            start(data, WorkMode.DEPOSIT, null);
        } else if (text.contains("сундук")) {
            if (look(player) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && player.level().getBlockEntity(hit.getBlockPos()) != null
                    && player.level().getBlockEntity(hit.getBlockPos())
                    .getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent()) {
                data.setDepositChest(GlobalPos.of(player.level().dimension(), hit.getBlockPos()));
                AllayController.say(player, "Запомнил сундук.");
            } else {
                AllayController.say(player, "Посмотри прямо на сундук.");
            }
        } else if (text.contains("построй") || text.contains("дом") || text.contains("стен") || text.contains("башн")) {
            build(player, data, text);
        } else if (text.contains("расчист")) {
            int[] n = numbers(text);
            data.setBlockBreakingAllowed(true);
            start(data, WorkMode.CLEAR, null);
            data.setBuildArea(AllayController.areaInFront(player,
                    size(n[0], 5, 1, 24), size(n[1], 5, 1, 24), size(n[2], 4, 1, 12)));
            AllayController.say(player, "Расчищаю перед тобой.");
        } else if (text.contains("сломай") || text.contains("ломай") || text.contains("добудь") || text.contains("копай")) {
            gather(player, data, text);
        } else {
            AllayController.say(player, "Не понял. Напиши «эллей помощь».");
        }
    }

    private static void gather(ServerPlayer player, IAllayHelperData data, String text) {
        String kind = text.contains("дерев") || text.contains("брев") ? "wood"
                : text.contains("желез") ? "iron"
                : text.contains("уголь") || text.contains("угля") ? "coal"
                : text.contains("алмаз") ? "diamond"
                : text.contains("золот") ? "gold"
                : text.contains("кам") || text.contains("булыж") ? "stone"
                : text.contains("земл") ? "dirt"
                : text.contains("лист") ? "leaves" : null;
        int count = numbers(text)[0];
        if (kind == null) {
            if (look(player) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                kind = BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(hit.getBlockPos()).getBlock()).toString();
                if (count == 0) count = 1;
            } else {
                AllayController.say(player, "Посмотри на блок или напиши, что добыть.");
                return;
            }
        }
        CompoundTag args = new CompoundTag();
        args.putString("Kind", kind);
        args.putInt("Count", count == 0 ? 16 : count);
        data.setBlockBreakingAllowed(true);
        start(data, WorkMode.CLEAR,
                new ChatTask("mine", text, player.getUUID(), player.level().getGameTime(), args));
        AllayController.say(player, "Добываю!");
    }

    private static void build(ServerPlayer player, IAllayHelperData data, String text) {
        Block material = text.contains("булыж") ? Blocks.COBBLESTONE
                : text.contains("кирпич") ? Blocks.BRICKS
                : text.contains("кам") ? Blocks.STONE
                : text.contains("стекл") ? Blocks.GLASS
                : text.contains("берез") ? Blocks.BIRCH_PLANKS
                : text.contains("елов") || text.contains("ели") ? Blocks.SPRUCE_PLANKS
                : Blocks.OAK_PLANKS;
        int[] n = numbers(text);
        Blueprint.Kind kind = text.contains("стен") ? Blueprint.Kind.WALL
                : text.contains("башн") ? Blueprint.Kind.TOWER : Blueprint.Kind.HOUSE;
        int width;
        int depth;
        int height;
        if (kind == Blueprint.Kind.WALL) {
            width = size(n[0], 9, 1, 64);
            depth = 1;
            height = size(n[1], 3, 1, 32);
        } else if (kind == Blueprint.Kind.TOWER) {
            width = size(n[0], 5, 3, 15);
            depth = width;
            height = size(n[1], 8, 2, 48);
        } else {
            width = size(n[0], 7, 5, 32);
            depth = size(n[1], width, 5, 32);
            height = size(n[2], 4, 3, 16);
        }
        start(data, WorkMode.BUILD,
                AllayController.buildTask(player, text, kind, material, width, depth, height));
        AllayController.say(player, "Строю!" + (data.isBlockBreakingAllowed() ? ""
                : " Мешающие блоки не трогаю; чтобы расчищал, напиши «эллей можно ломать»."));
    }
}
