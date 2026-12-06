package de.fel1x.teamcrimx.forceitembattle.settings;

import java.util.EnumSet;
import java.util.Set;

/**
 * The {@link Setting}s of the round.
 */
public final class Settings {

    private final Set<Setting> enabled = EnumSet.noneOf(Setting.class);

    public Settings() {
        for (Setting setting : Setting.values()) {
            if (setting.isEnabledByDefault()) {
                this.enabled.add(setting);
            }
        }
    }

    public boolean isEnabled(Setting setting) {
        return this.enabled.contains(setting);
    }

    public void toggle(Setting setting) {
        if (!this.enabled.remove(setting)) {
            this.enabled.add(setting);
        }
    }
}
