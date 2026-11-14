package dev.zm.clan.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable snapshot of a player's clan membership.
 *
 * {@link #kdr()} uses {@code (kills + 1.0) / (deaths + 1.0)}.
 *
 * @param playerId player UUID
 * @param clanId   clan UUID
 * @param rankId   canonical rank identifier
 * @param joinedAt join instant
 * @param kills    personal kills
 * @param deaths   personal deaths
 * @param kdr      personal kill/death ratio
 * @since 1.1.0
 */
public record ClanMemberSnapshot(UUID playerId, UUID clanId, String rankId, Instant joinedAt,
                                 long kills, long deaths, double kdr) {}