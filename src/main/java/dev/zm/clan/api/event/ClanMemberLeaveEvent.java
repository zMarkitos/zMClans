package dev.zm.clan.api.event;

import dev.zm.clan.api.ClanSnapshot;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/**
 * Fired after a player leaves a clan voluntarily or is kicked.
 *
 * This event is synchronous, runs on the server thread and is not
 * cancellable. The snapshot no longer contains the leaving player. Clan
 * disband does not emit one event per member.
 */
public final class ClanMemberLeaveEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final ClanSnapshot clan;
    private final UUID playerId;

    public ClanMemberLeaveEvent(ClanSnapshot clan, UUID playerId) {
        this.clan = clan;
        this.playerId = playerId;
    }

    public ClanSnapshot getClan() { return clan; }
    public UUID getPlayerId() { return playerId; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}