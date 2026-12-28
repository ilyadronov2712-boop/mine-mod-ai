package com.example.sheeptrio;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;

/** Отправляет фразу игрока в Claude и выполняет ответ. */
public class Brain {
    private static final String MODEL = "claude-haiku-5-5";
    private static final ArrayDeque<String> history = new ArrayDeque<>();
    private static boolean busy;

    private static final String SYSTEM = """
            Ты помощник в игре Minecraft. Если обращаются к «эллей», ты весёлый летающий эллей.
            Если обращаются к «овца», ты трёхголовая овца-собеседник и учёный.
            Отвечай ТОЛЬКО одним JSON без пояснений: {"say":"короткий ответ по-русски","command":"...","block":"..."}
            command для эллея: дом, стена, башня, добывай, бей, не бей, за мной, стой или пустая строка.
            command для овцы: за мной, стой, защищай, не бей или пустая строка.
            block нужен только для команды добывай: id блока, например minecraft:oak_log.
            Не обещай того, чего нет в списке команд. Фраза могла быть надиктована голосом с ошибками.
            """;

    private static String key() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("sheeptrio-key.txt");
        try {
            return Files.exists(file) ? Files.readString(file).trim() : "";
        } catch (IOException e) {
            return "";
        }
    }

    static boolean enabled() {
        return !key().isEmpty();
    }

    static void ask(ServerPlayer player, SheepTrio sheep, AllayHelper allay, String text) {
        if (busy) {
            SheepTrio.say(player, "Помощник", "Секунду, ещё думаю.");
            return;
        }
        busy = true;
        String key = key();
        history.add(text);
        while (history.size() > 6) history.removeFirst();
        String prompt = "Предыдущие и новая фраза игрока по порядку:\n" + String.join("\n", history)
                + "\nОтветь на последнюю. Сейчас " + (player.level().isDay() ? "день" : "ночь")
                + ", здоровье игрока " + (int) player.getHealth() + " из 20.";

        CompletableFuture.supplyAsync(() -> request(key, prompt)).whenComplete((answer, error) ->
                player.server.execute(() -> {
                    busy = false;
                    if (error != null) {
                        SheepTrio.say(player, "Помощник", "Не получилось связаться с Claude: " + error.getCause().getMessage());
                        return;
                    }
                    apply(player, sheep, allay, answer);
                }));
    }

    private static String request(String key, String prompt) {
        try {
            JsonObject message = new JsonObject();
            message.addProperty("role", "user");
            message.addProperty("content", prompt);
            JsonArray messages = new JsonArray();
            messages.add(message);
            JsonObject body = new JsonObject();
            body.addProperty("model", MODEL);
            body.addProperty("max_tokens", 1000);
            body.addProperty("system", SYSTEM);
            body.add("messages", messages);

            HttpURLConnection c = (HttpURLConnection) new URL("https://api.anthropic.com/v1/messages").openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(10000);
            c.setReadTimeout(30000);
            c.setDoOutput(true);
            c.setRequestProperty("content-type", "application/json");
            c.setRequestProperty("x-api-key", key);
            c.setRequestProperty("anthropic-version", "2023-06-01");
            try (OutputStream out = c.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (c.getResponseCode() != 200) throw new IOException("ошибка " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                JsonObject reply = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement part : reply.getAsJsonArray("content")) {
                    JsonObject o = part.getAsJsonObject();
                    if (o.get("type").getAsString().equals("text")) return o.get("text").getAsString();
                }
                throw new IOException("пустой ответ");
            }
        } catch (IOException e) {
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    private static String field(JsonObject o, String name) {
        return o.has(name) && !o.get(name).isJsonNull() ? o.get(name).getAsString() : "";
    }

    private static void apply(ServerPlayer player, SheepTrio sheep, AllayHelper allay, String answer) {
        String speaker = allay != null ? "Эллей" : "Овца";
        try {
            JsonObject json = JsonParser.parseString(
                    answer.substring(answer.indexOf('{'), answer.lastIndexOf('}') + 1)).getAsJsonObject();
            SheepTrio.say(player, speaker, field(json, "say"));
            String command = field(json, "command");
            if (command.isEmpty()) return;
            if (allay != null && allay.isAlive()) {
                ResourceLocation id = ResourceLocation.tryParse(field(json, "block"));
                Block block = id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(id);
                if (command.equals("добывай") && block != Blocks.AIR) allay.mineNamed(player, block);
                else allay.command(player, command);
            } else if (sheep != null && sheep.isAlive()) {
                if (command.equals("за мной")) sheep.follow();
                else if (command.equals("стой")) sheep.stay();
                else if (command.equals("не бей")) sheep.setGuard(false);
                else if (command.equals("защищай")) {
                    sheep.follow();
                    sheep.setGuard(true);
                }
            }
        } catch (RuntimeException e) {
            SheepTrio.say(player, speaker, answer);
        }
    }
}
