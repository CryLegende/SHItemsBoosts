package org.Cry_Legende.sHItemsBoosts;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;

/** Objets de boost laissés par un arrêt brutal, noms flottants à renvoyer, et points d'un monde chargé après le démarrage. */
public class ChunkListener implements Listener {

    private final SHItemsBoosts plugin;
    private final ItemManager itemManager;

    public ChunkListener(SHItemsBoosts plugin, ItemManager itemManager) {
        this.plugin = plugin;
        this.itemManager = itemManager;
    }

    // Sur Paper les entités se chargent après le chunk : au ChunkLoadEvent, chunk.getEntities() est encore vide.
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Item item && itemManager.isOrphan(item)) {
                item.remove();
            }
        }
    }

    // Le jeu du joueur oublie les noms flottants quand il réapparaît, change de monde ou part
    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        itemManager.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        itemManager.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        itemManager.forget(event.getPlayer().getUniqueId());
    }

    // Un monde chargé après le démarrage (PhantomWorlds) : les points qui l'attendaient deviennent utilisables.
    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        plugin.getLocationManager().resolvePending();
    }
}
