package de.fel1x.teamcrimx.cloud.panel;

import org.jetbrains.annotations.Nullable;

/**
 * An account of the web panel.
 *
 * @param passwordHash Argon2id, see {@link PasswordHasher}
 * @param totpSecret   Base32 secret of the second factor, {@code null} without
 * @param lastTotpStep step of the last accepted code (no replay)
 */
public record PanelUser(String name, Role role, String passwordHash, @Nullable String totpSecret, long lastTotpStep) {

    public boolean hasTotp() {
        return this.totpSecret != null;
    }

    public PanelUser withPassword(String passwordHash) {
        return new PanelUser(this.name, this.role, passwordHash, this.totpSecret, this.lastTotpStep);
    }

    public PanelUser withTotp(@Nullable String secret) {
        return new PanelUser(this.name, this.role, this.passwordHash, secret, 0L);
    }

    public PanelUser withLastTotpStep(long step) {
        return new PanelUser(this.name, this.role, this.passwordHash, this.totpSecret, step);
    }

    public PanelUser withRole(Role role) {
        return new PanelUser(this.name, role, this.passwordHash, this.totpSecret, this.lastTotpStep);
    }
}
