package de.fel1x.teamcrimx.cloud.panel;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** What an account of the panel may do */
public enum Role {
    /** everything, including accounts */
    ADMIN,
    /** only look */
    VIEWER;

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static @Nullable Role byId(@Nullable String id) {
        for (Role role : values()) {
            if (role.id().equalsIgnoreCase(id)) {
                return role;
            }
        }
        return null;
    }
}
