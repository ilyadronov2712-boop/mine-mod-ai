package com.example.supergamehelper.capability;

public enum FilterMode {
    WHITELIST, BLACKLIST;

    public static FilterMode byName(String name) {
        return BLACKLIST.name().equals(name) ? BLACKLIST : WHITELIST;
    }
}
