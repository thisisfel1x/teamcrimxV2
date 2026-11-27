package de.fel1x.teamcrimx.bingo.settings;

import de.fel1x.teamcrimx.bingo.scenario.Scenario;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Current values of all settings and enabled scenarios of this server.
 */
public final class Settings {

    private final Map<Setting, Boolean> values = new EnumMap<>(Setting.class);
    private final Set<Scenario> scenarios = EnumSet.allOf(Scenario.class);

    public Settings() {
        for (Setting setting : Setting.values()) {
            this.values.put(setting, setting.getDefaultValue());
        }
    }

    public boolean isEnabled(Setting setting) {
        return this.values.get(setting);
    }

    public void toggle(Setting setting) {
        this.values.put(setting, !this.values.get(setting));
    }

    public boolean isEnabled(Scenario scenario) {
        return this.scenarios.contains(scenario);
    }

    public void toggle(Scenario scenario) {
        if (!this.scenarios.remove(scenario)) {
            this.scenarios.add(scenario);
        }
    }

    public Set<Scenario> getEnabledScenarios() {
        return Set.copyOf(this.scenarios);
    }
}
