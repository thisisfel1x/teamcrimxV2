package de.fel1x.teamcrimx.crimxapi.nick;

/**
 * A signed skin of the nick pool (the {@code textures} property of a Minecraft profile).
 */
public record NickSkin(String texture, String signature) {
}
