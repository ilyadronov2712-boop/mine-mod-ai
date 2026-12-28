package com.example.supergamehelper.capability;

/** Режим работы. VANILLA означает, что мод не вмешивается в поведение Эллея. */
public enum WorkMode {
    VANILLA, FOLLOW, STAY, COLLECT, DEPOSIT, CLEAR, BUILD;

    public static WorkMode byName(String name) {
        for (WorkMode mode : values()) {
            if (mode.name().equals(name)) return mode;
        }
        return VANILLA;
    }
}
