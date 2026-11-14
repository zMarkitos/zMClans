package dev.zm.clan.api;

/**
 * Outcome of {@link ZMClansAPI#assignRank(java.util.UUID, java.util.UUID, String)}.
 *
 * @since 1.1.0
 */
public enum RankChangeResult {
    SUCCESS, RANK_NOT_FOUND, NO_PERMISSION, SAME_RANK, CANNOT_ASSIGN_HIGHER
}