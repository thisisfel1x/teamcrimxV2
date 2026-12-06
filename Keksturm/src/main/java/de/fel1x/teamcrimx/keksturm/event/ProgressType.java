package de.fel1x.teamcrimx.keksturm.event;

/**
 * What a progress of the round counts.
 */
public enum ProgressType {
    GOLD_MINED,
    WALK,
    BLOCKS_PLACED,
    KILL,
    /** cookies deposited at the banker */
    DEPOSIT,
    /** tower blocks paid at the builder */
    TOWER_PAID,
    UPGRADE_BOUGHT,
    ITEM_BOUGHT,
    MACHINE_PLACED,
    RAIN_COOKIES,
    COOKIE_BLOCK_PLACED,
    TOWER_BLOCK_BROKEN
}
