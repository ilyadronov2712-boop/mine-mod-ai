package com.example.sheeptrio;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.Locale;

@Mod.EventBusSubscriber(modid = SheepTrioMod.ID)
public class ChatHandler {
    @SubscribeEvent
    public static void onChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        String text = event.getRawText().toLowerCase(Locale.ROOT);
        if (text.matches("(?s)^(эллей|элей|эллай|аллей|алей|олей).*")) {
            AllayHelper allay = player.serverLevel()
                    .getEntitiesOfClass(AllayHelper.class, player.getBoundingBox().inflate(128), x -> x.isOwnedBy(player))
                    .stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(player))).orElse(null);
            if (allay != null) player.server.execute(() -> {
                // срочные команды выполняются сразу, без Claude
                if (Brain.enabled() && !text.matches("(?s).*(стой|стоп|прекрати|хватит|отмена|вернись).*")) Brain.ask(player, null, allay, text);
                else allay.command(player, text);
            });
            return;
        }
        SheepTrio sheep = player.serverLevel()
                .getEntitiesOfClass(SheepTrio.class, player.getBoundingBox().inflate(32), s -> s.isOwnedBy(player))
                .stream().min(Comparator.comparingDouble(s -> s.distanceToSqr(player))).orElse(null);
        if (sheep == null) return;
        player.server.execute(() -> {
            if (text.startsWith("овца") && Brain.enabled()) Brain.ask(player, sheep, null, text);
            else answer(player, sheep, text);
        });
    }

    private static void answer(ServerPlayer player, SheepTrio sheep, String text) {
        if (text.contains("помощь")) {
            SheepTrio.say(player, "Собеседник", "Команды: привет, за мной, стой, копай, защищай, не бей, что видишь, как дела");
        } else if (text.contains("привет")) {
            SheepTrio.say(player, "Собеседник", "Бе-е-е! Привет, " + player.getName().getString() + "!");
        } else if (text.contains("как дела")) {
            SheepTrio.say(player, "Собеседник", "Отлично! Две головы, а спорим только из-за травы.");
        } else if (text.contains("за мной")) {
            sheep.follow();
            SheepTrio.say(player, "Собеседник", "Иду!");
        } else if (text.contains("стой")) {
            sheep.stay();
            SheepTrio.say(player, "Собеседник", "Жду здесь.");
        } else if (text.contains("копай") || text.contains("ломай")) {
            HitResult hit = player.pick(20, 1, false);
            if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
                sheep.think(player, "Посмотри на нужный блок и напиши ещё раз.");
                return;
            }
            BlockState state = player.level().getBlockState(block.getBlockPos());
            // не трогаем бедрок, сундуки, печи и прочие блоки с содержимым
            if (state.getDestroySpeed(player.level(), block.getBlockPos()) < 0 || state.hasBlockEntity()) {
                sheep.think(player, "Этот блок ломать нельзя.");
                return;
            }
            sheep.think(player, "Цель: " + state.getBlock().getName().getString() + ". Сломаем до 10 штук поблизости.");
            sheep.mine(state.getBlock());
        } else if (text.contains("не бей")) {
            sheep.setGuard(false);
            SheepTrio.say(player, "Собеседник", "Ладно, первым не нападаю.");
        } else if (text.contains("защищай")) {
            sheep.follow();
            sheep.setGuard(true);
            SheepTrio.say(player, "Собеседник", "Охраняю!");
        } else if (text.contains("что видишь") || text.contains("думай")) {
            sheep.think(player, sheep.report());
        }
    }
}
