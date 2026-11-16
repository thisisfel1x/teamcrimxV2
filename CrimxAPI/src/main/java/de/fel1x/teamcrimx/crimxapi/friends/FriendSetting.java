package de.fel1x.teamcrimx.crimxapi.friends;

public enum FriendSetting {

    CAN_JUMP_TO_FRIEND("Nachspringen", "Kann ein Spieler dir nachspringen?"),
    CAN_INVITE_TO_PARTY("Partyeinladungen", "Kann man dir Partyeinladungen schicken?"),
    CAN_INVITE_TO_CLAN("Claneinladungen", "Kann man dir Claneinladungen schicken?"),
    CAN_WRITE_PRIVATE("Private Nachrichten", "Kann man dir privat schreiben?");

    private final String displayName;
    private final String description;

    FriendSetting(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public String getDescription() {
        return this.description;
    }
}
