package de.fel1x.teamcrimx.crimxapi.friends;

public enum FriendResult {
    SUCCESS,
    SELF,
    ALREADY_FRIENDS,
    NOT_FRIENDS,
    /** A request to this player is already pending */
    ALREADY_REQUESTED,
    /** There is no open request from this player */
    NO_REQUEST,
    TARGET_OFFLINE,
    /** The target does not allow this action in their settings */
    NOT_ALLOWED,
    SAME_SERVER;

    public boolean isSuccess() {
        return this == SUCCESS;
    }
}
