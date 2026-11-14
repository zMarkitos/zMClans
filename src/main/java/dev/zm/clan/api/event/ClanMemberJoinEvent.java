package dev.zm.clan.api.event;

import dev.zm.clan.api.ClanSnapshot;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/**
 * Fired after a player joins a clan through an invitation or public join.
 *
 * This event is synchronous, runs on the server thread and is not
 * cancellable. Clan creation does not emit this event for the founder.
 */
public final class ClanMemberJoinEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final ClanSnapshot clan;
    private final UUID playerId;

    public ClanMemberJoinEvent(ClanSnapshot clan, UUID playerId) {
        this.clan = clan;
        this.playerId = playerId;
    }

    public ClanSnapshot getClan() { return clan; }
    public UUID getPlayerId() { return playerId; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}