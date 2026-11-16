package de.fel1x.teamcrimx.crimxapi.clan;

public enum ClanResult {
    SUCCESS,
    SELF,
    ALREADY_IN_CLAN,
    NOT_IN_CLAN,
    NOT_OWNER,
    NOT_MEMBER,
    TAG_TAKEN,
    INVALID_NAME,
    TARGET_IN_CLAN,
    ALREADY_INVITED,
    /** The target does not accept clan invites */
    NOT_ALLOWED,
    NO_INVITE;

    public boolean isSuccess() {
        return this == SUCCESS;
    }
}
