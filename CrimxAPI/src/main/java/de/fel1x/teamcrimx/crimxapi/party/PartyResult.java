package de.fel1x.teamcrimx.crimxapi.party;

public enum PartyResult {
    SUCCESS,
    SELF,
    NOT_IN_PARTY,
    NOT_LEADER,
    /** The target is not a member of the party */
    NOT_MEMBER,
    TARGET_OFFLINE,
    TARGET_IN_PARTY,
    ALREADY_INVITED,
    ALREADY_IN_PARTY,
    /** The target does not accept party invites */
    NOT_ALLOWED,
    PARTY_FULL,
    NO_INVITE;

    public boolean isSuccess() {
        return this == SUCCESS;
    }
}
