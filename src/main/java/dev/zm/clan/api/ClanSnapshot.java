package dev.zm.clan.api;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable snapshot of a clan's state at the time it was requested.
 *
 * All collections are copied and unmodifiable. {@link #kdr()} uses the same
 * formula as the rest of the plugin: {@code (kills + 1.0) / (deaths + 1.0)}.
 *
 * @param id          clan UUID
 * @param name        clan name
 * @param tag         display tag, falling back to the clan name
 * @param description clan description
 * @param leaderId    leader UUID
 * @param createdAt   creation instant
 * @param memberCount current member count
 * @param maxMembers  member limit for the current level
 * @param points      current points
 * @param level       current level
 * @param kills       aggregate kills
 * @param deaths      aggregate deaths
 * @param kdr         aggregate kill/death ratio
 * @param allies      allied clan UUIDs
 * @param rivals      rival clan UUIDs
 * @param homes       named clan homes, keyed by lower-case name
 * @since 1.1.0
 */
public record ClanSnapshot(UUID id, String name, String tag, String description, UUID leaderId,
                           Instant createdAt, int memberCount, int maxMembers, long points,
                           int level, long kills, long deaths, double kdr,
                           Set<UUID> allies, Set<UUID> rivals, Map<String, ClanHomeSnapshot> homes) {
    public ClanSnapshot {
        allies = Set.copyOf(allies);
        rivals = Set.copyOf(rivals);
        homes = Map.copyOf(homes);
    }
}