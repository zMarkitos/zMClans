package dev.zm.clan.api;

import dev.zm.clan.clan.model.Clan;
import dev.zm.clan.clan.model.ClanHome;
import dev.zm.clan.member.model.ClanMember;
import dev.zm.clan.rank.model.ClanRank;
import dev.zm.clan.service.MemberService;
import dev.zm.clan.zMClans;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Public integration facade for zMClans.
 *
 * Obtain the instance from {@link zMClans#getAPI()} once the plugin is
 * enabled:
 *
 * {@code
 * Plugin candidate = Bukkit.getPluginManager().getPlugin("zMClans");
 * if (candidate instanceof zMClans clans && clans.isEnabled()) {
 *     ZMClansAPI api = clans.getAPI();
 *     api.getClanByPlayer(player.getUniqueId())
 *         .ifPresent(clan -> player.sendMessage(clan.name() + " (lv. " + clan.level() + ")"));
 * }
 * }
 *
 * Threading: every method, including read-only lookups, must be
 * called from the server main thread. Calls made from asynchronous threads
 * fail fast with an {@link IllegalStateException}.
 *
 * Consistency: all returned {@code *Snapshot} values are immutable
 * copies. Mutations update the in-memory cache immediately while database
 * writes are queued asynchronously, so a snapshot always reflects the current
 * in-memory state without waiting for disk I/O.
 *
 * Permissions: {@link #createClan(Player, String, String)} and
 * {@link #assignRank(UUID, UUID, String)} apply the relevant Bukkit and clan
 * rank permissions. {@link #addPoints(UUID, long)} intentionally performs no
 * permission checks and should only be used by trusted integrations.
 *
 * @since 1.1.0
 */
public final class ZMClansAPI {

    private final zMClans plugin;

    public ZMClansAPI(zMClans plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * Looks up a clan by its unique identifier.
     *
     * @param clanId clan UUID, may be {@code null}
     * @return an immutable snapshot, or empty if the clan does not exist
     */
    @NotNull
    public Optional<ClanSnapshot> getClan(@Nullable UUID clanId) {
        requireServerThread();
        if (clanId == null) {
            return Optional.empty();
        }
        return plugin.getClanService().findById(clanId).map(this::snapshot);
    }

    /**
     * Looks up a clan by its name. The lookup is case-insensitive and ignores
     * surrounding whitespace. Tags are not searched by this method.
     *
     * @param name clan name, may be {@code null}
     * @return an immutable snapshot, or empty if no clan has that name
     */
    @NotNull
    public Optional<ClanSnapshot> getClanByName(@Nullable String name) {
        requireServerThread();
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return plugin.getClanService().findByName(name.trim()).map(this::snapshot);
    }

    /**
     * Looks up a clan by its display tag. Formatting codes are ignored and
     * matching is case-insensitive.
     *
     * @param tag clan tag, may be {@code null}
     * @return an immutable snapshot, or empty if no clan has that tag
     * @since 1.2.0
     */
    @NotNull
    public Optional<ClanSnapshot> getClanByTag(@Nullable String tag) {
        requireServerThread();
        if (tag == null || tag.isBlank()) {
            return Optional.empty();
        }
        return plugin.getClanService().findByTag(tag.trim()).map(this::snapshot);
    }

    /**
     * Looks up the clan a player currently belongs to.
     *
     * @param playerId player UUID, may be {@code null}
     * @return an immutable snapshot, or empty if the player has no clan
     */
    @NotNull
    public Optional<ClanSnapshot> getClanByPlayer(@Nullable UUID playerId) {
        requireServerThread();
        if (playerId == null) {
            return Optional.empty();
        }
        return plugin.getClanService().findByPlayer(playerId).map(this::snapshot);
    }

    /**
     * Returns the cached membership data of a player.
     *
     * This method never queries the database. Every clan member is loaded
     * into memory during startup and kept in sync afterwards, so offline
     * members are available as well.
     *
     * @param playerId player UUID, may be {@code null}
     * @return an immutable snapshot, or empty if the player is not in a clan
     */
    @NotNull
    public Optional<ClanMemberSnapshot> getMember(@Nullable UUID playerId) {
        requireServerThread();
        return plugin.getMemberService().getCachedMember(playerId).map(this::snapshot);
    }

    /**
     * Returns every member of a clan.
     *
     * The result is served from the in-memory cache and is not sorted. It is
     * empty when the clan does not exist. The returned list is unmodifiable.
     *
     * @param clanId clan UUID, may be {@code null}
     * @return immutable member snapshots, or an empty list
     */
    @NotNull
    public List<ClanMemberSnapshot> getMembers(@Nullable UUID clanId) {
        requireServerThread();
        if (clanId == null || plugin.getClanService().findById(clanId).isEmpty()) {
            return List.of();
        }
        return plugin.getMemberService().getCachedMembersOfClan(clanId).stream()
                .map(this::snapshot)
                .toList();
    }

    /**
     * Checks whether a player's clan rank grants a permission.
     *
     * The clan leader always passes every check, matching the plugin's
     * internal rules. Permission names are case-insensitive (for example
     * {@code use_home} or {@code USE_HOME}). Unknown or {@code null} permission
     * names return {@code false}. This method does not query the database.
     *
     * @param playerId   player UUID, may be {@code null}
     * @param permission rank permission name, may be {@code null}
     * @return {@code true} if the player's rank grants the permission
     * @see ClanRank.Permission
     */
    public boolean hasRankPermission(@Nullable UUID playerId, @Nullable String permission) {
        requireServerThread();
        if (playerId == null || permission == null) {
            return false;
        }
        String normalized = permission.trim();
        if (normalized.isEmpty()) {
            return false;
        }
        try {
            return plugin.getMemberService().hasPermissionCached(playerId,
                    ClanRank.Permission.valueOf(normalized.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Creates a clan on behalf of an online player.
     *
     * The call runs the exact same pipeline as {@code /clan create}: name,
     * tag and blacklist validation, uniqueness checks, creation cost/economy
     * handling, persistence, notifications and the {@code ClanCreatedEvent}.
     * The player must have {@code zmclan.player.create}; no permission node is
     * bypassed by using the API.
     *
     * When {@code tag} is {@code null} or blank the clan name is used as its
     * display tag and only the name rules are validated.
     *
     * @param creator online player creating the clan, may be {@code null}
     * @param name    clan name, may be {@code null}
     * @param tag     optional custom tag, may be {@code null}
     * @return the new clan snapshot, or empty when validation, permissions or
     *         funds prevented the creation
     */
    @NotNull
    public Optional<ClanSnapshot> createClan(@Nullable Player creator, @Nullable String name, @Nullable String tag) {
        requireServerThread();
        if (creator == null || !creator.isOnline() || !creator.hasPermission("zmclan.player.create")) {
            return Optional.empty();
        }
        if (plugin.getClanService().create(creator, name, tag) != dev.zm.clan.service.ClanService.CreateResult.OK) {
            return Optional.empty();
        }
        return getClanByPlayer(creator.getUniqueId());
    }

    /**
     * Returns every clan sorted by the requested metric in descending order.
     *
     * Supported values are {@code MEMBERS} (default), {@code POINTS},
     * {@code KILLS}, {@code KDR} and {@code DEATHS}; matching is
     * case-insensitive and unknown values fall back to {@code MEMBERS}. Ties
     * are resolved by clan name. The result is not paginated and is cached by
     * the plugin's leaderboard cache (see {@code leaderboard.refresh-interval});
     * mutations invalidate that cache automatically.
     *
     * @param sortBy metric name, may be {@code null}
     * @return an unmodifiable list of clan snapshots, possibly empty
     */
    @NotNull
    public List<ClanSnapshot> getLeaderboard(@Nullable String sortBy) {
        requireServerThread();
        return plugin.getClanService().findAll(sortBy).stream().map(this::snapshot).toList();
    }

    /**
     * Returns snapshots of all clans, ordered by name without regard to case.
     *
     * The result is built from the in-memory cache, is unmodifiable and is not
     * paginated. Avoid polling this method; retain only the identifiers needed
     * by an integration and look up individual clans with {@link #getClan(UUID)}.
     *
     * @return all clan snapshots, or an empty list when there are no clans
     * @since 1.2.0
     */
    @NotNull
    public List<ClanSnapshot> getClans() {
        requireServerThread();
        return plugin.getClanService().allClans().stream()
                .map(this::snapshot)
                .sorted(Comparator.comparing(ClanSnapshot::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ClanSnapshot::id))
                .toList();
    }

    /**
     * Adds or removes points from a clan.
     *
     * Points are clamped to the range {@code [0, Long.MAX_VALUE]}. The call
     * recalculates the clan level, fires {@code ClanPointsChangeEvent} and
     * {@code ClanLevelChangeEvent} when applicable, notifies online members of
     * point gains and queues an asynchronous save. Negative deltas can
     * therefore lower the level too.
     *
     * @param clanId clan UUID, may be {@code null}
     * @param delta  points to add (may be negative)
     * @return {@code true} if the clan exists and the operation was applied,
     *         {@code false} otherwise
     */
    public boolean addPoints(@Nullable UUID clanId, long delta) {
        requireServerThread();
        Clan clan = plugin.getClanService().findById(clanId).orElse(null);
        if (clan == null) {
            return false;
        }
        if (delta == 0L) {
            return true;
        }
        plugin.getClanService().addPointsAndCheckLevelUp(clan, delta);
        return true;
    }

    /**
     * Assigns a clan rank to a member.
     *
     * The actor player must be online, have {@code zmclan.player.rank} and a
     * rank with the {@code PROMOTE} permission. The target rank must exist, must
     * not be the leader rank and must have a lower priority than the actor's
     * rank. Promotion/demotion points are applied and the affected player is
     * notified.
     *
     * @param actorId  player performing the change, may be {@code null}
     * @param targetId member receiving the rank, may be {@code null}
     * @param rankId   new rank identifier, may be {@code null}
     * @return the outcome of the operation, never {@code null}
     */
    @NotNull
    public RankChangeResult assignRank(@Nullable UUID actorId, @Nullable UUID targetId, @Nullable String rankId) {
        requireServerThread();
        if (actorId == null || targetId == null) {
            return RankChangeResult.NO_PERMISSION;
        }
        if (rankId == null || rankId.isBlank()) {
            return RankChangeResult.RANK_NOT_FOUND;
        }
        MemberService.RankResult result = plugin.getMemberService().assignRank(actorId, targetId, rankId.trim());
        return switch (result) {
            case OK -> RankChangeResult.SUCCESS;
            case RANK_NOT_FOUND -> RankChangeResult.RANK_NOT_FOUND;
            case NO_PERMISSION -> RankChangeResult.NO_PERMISSION;
            case SAME_RANK -> RankChangeResult.SAME_RANK;
            case CANNOT_ASSIGN_HIGHER -> RankChangeResult.CANNOT_ASSIGN_HIGHER;
        };
    }

    /**
     * Converts a live internal {@link Clan} instance into an immutable snapshot.
     *
     * This method exists for internal event construction. Integrations
     * should use the lookup methods above instead of handling {@link Clan}
     * instances directly; the internal model is not part of the stable API and
     * may change between releases.
     *
     * @param clan live clan instance, never {@code null}
     * @return an immutable snapshot of the current state
     * @throws NullPointerException if {@code clan} is {@code null}
     */
    @NotNull
    public ClanSnapshot snapshot(@NotNull Clan clan) {
        requireServerThread();
        Objects.requireNonNull(clan, "clan");
        Map<String, ClanHomeSnapshot> homes = new LinkedHashMap<>();
        for (Map.Entry<String, ClanHome> entry : clan.getHomes().entrySet()) {
            String name = entry.getKey();
            ClanHome home = entry.getValue();
            if (name != null && home != null) {
                homes.put(name, snapshot(name, home));
            }
        }
        return new ClanSnapshot(clan.getId(), clan.getName(), clan.getTag(), clan.getDescription(),
                clan.getLeader(), clan.getCreatedAt(), clan.getMemberCount(),
                plugin.getMemberService().getMaxMembers(clan), clan.getPoints(),
                plugin.getProgressionService().getLevel(clan), clan.getKills(), clan.getDeaths(), clan.getKdr(),
                clan.getAllyIds(), clan.getRivalIds(), homes);
    }

    private ClanHomeSnapshot snapshot(String name, ClanHome home) {
        return new ClanHomeSnapshot(name, home.getWorldName(), home.getX(), home.getY(), home.getZ(),
                home.getYaw(), home.getPitch());
    }

    private ClanMemberSnapshot snapshot(ClanMember member) {
        return new ClanMemberSnapshot(member.getPlayerUUID(), member.getClanId(), member.getRankId(),
                member.getJoinedAt(), member.getKills(), member.getDeaths(), member.getKdr());
    }

    private void requireServerThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("zMClans API calls must run on the server thread.");
        }
    }
}
