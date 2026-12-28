package com.example.supergamehelper.capability;

import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/**
 * Приказ из чата (позже его же сможет формировать LLM).
 *
 * @param command  идентификатор действия, например "clear_area"
 * @param rawText  исходная фраза игрока
 * @param issuer   UUID отдавшего приказ
 * @param issuedAt игровое время выдачи
 * @param args     параметры команды (размеры, материал, количество)
 */
public record ChatTask(String command, String rawText, UUID issuer, long issuedAt, CompoundTag args) {
    public ChatTask {
        args = args.copy();
    }

    @Override
    public CompoundTag args() {
        return args.copy();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Command", command);
        tag.putString("RawText", rawText);
        tag.putUUID("Issuer", issuer);
        tag.putLong("IssuedAt", issuedAt);
        tag.put("Args", args.copy());
        return tag;
    }

    /** Возвращает null, если данные повреждены. */
    public static ChatTask load(CompoundTag tag) {
        if (!tag.hasUUID("Issuer") || tag.getString("Command").isEmpty()) return null;
        return new ChatTask(tag.getString("Command"), tag.getString("RawText"), tag.getUUID("Issuer"),
                tag.getLong("IssuedAt"), tag.getCompound("Args"));
    }
}
