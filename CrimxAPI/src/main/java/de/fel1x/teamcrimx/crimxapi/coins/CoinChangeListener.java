package de.fel1x.teamcrimx.crimxapi.coins;

import java.util.UUID;

/**
 * Notified after a player's balance changed through the {@link CoinService} of this server.
 * Called on the thread which performed the change (usually not the main thread).
 */
@FunctionalInterface
public interface CoinChangeListener {

    void onCoinsChange(UUID uniqueId, int newBalance);
}
