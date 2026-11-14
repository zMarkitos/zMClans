package dev.zm.clan.api;

/**
 * Immutable snapshot of a named clan home.
 *
 * @param name  lower-case home name
 * @param world world name
 * @param x     X coordinate
 * @param y     Y coordinate
 * @param z     Z coordinate
 * @param yaw   yaw
 * @param pitch pitch
 * @since 1.1.0
 */
public record ClanHomeSnapshot(String name, String world, double x, double y, double z,
                               float yaw, float pitch) {}