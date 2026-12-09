package de.fel1x.teamcrimx.cloud.task;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Server software of a task */
public enum Software {
    /** Paper, downloaded from PaperMC */
    PAPER(false, true),
    /** AdvancedSlimePaper, downloaded from InfernalSuite ({@code software/asp.jar} pins a build of the admin) */
    ASP(false, true),
    /** Velocity proxy, downloaded from PaperMC */
    VELOCITY(true, true);

    private final boolean proxy;
    private final boolean downloadable;

    Software(boolean proxy, boolean downloadable) {
        this.proxy = proxy;
        this.downloadable = downloadable;
    }

    public boolean isProxy() {
        return this.proxy;
    }

    public boolean isDownloadable() {
        return this.downloadable;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static @Nullable Software byId(@Nullable String id) {
        if (id == null) {
            return null;
        }
        for (Software software : values()) {
            if (software.id().equalsIgnoreCase(id)) {
                return software;
            }
        }
        return null;
    }
}
