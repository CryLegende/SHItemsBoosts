package org.Cry_Legende.sHItemsBoosts;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Le nom d'un boost, en petit, au-dessus de son objet. Un texte affiché qui n'existe pas dans le monde : il est envoyé
 * par paquets aux seuls joueurs proches, deux paquets quand ils approchent, un quand ils s'éloignent, rien entre les deux.
 * Fil principal seulement.
 */
final class Label {

    private final Pont pont;
    private final World world;
    private final Object spawn, data, remove;
    private final Map<UUID, Player> viewers = new HashMap<>();

    Label(Pont pont, Location at, String text, float scale) {
        this.pont = pont;
        this.world = at.getWorld();
        TextDisplay display = world.createEntity(at, TextDisplay.class);
        display.text(LegacyComponentSerializer.legacySection().deserialize(text));
        display.setBillboard(Display.Billboard.VERTICAL);
        display.setDefaultBackground(false);
        display.setBackgroundColor(Color.fromARGB(0));
        display.setShadowed(true);
        display.setBrightness(new Display.Brightness(15, 15));
        display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(scale, scale, scale), new Quaternionf()));
        spawn = pont.apparition(display, at.getX(), at.getY(), at.getZ());
        data = pont.donnees(display);
        remove = pont.retrait(display);
    }

    /** Montre ou retire le nom chez ce joueur selon qu'il est proche ; rien n'est envoyé quand rien ne change. */
    void update(Player player, boolean near) {
        UUID id = player.getUniqueId();
        if (near) {
            if (viewers.put(id, player) != player) {
                pont.envoyer(player, spawn);
                pont.envoyer(player, data);
            }
        } else if (viewers.remove(id) != null) {
            pont.envoyer(player, remove);
        }
    }

    /** Le jeu du joueur a tout oublié (réapparition, changement de monde, départ). */
    void forget(UUID player) {
        viewers.remove(player);
    }

    void hide() {
        for (Player player : viewers.values()) {
            // hors de ce monde, son jeu l'a déjà oublié
            if (player.isOnline() && player.getWorld().equals(world)) {
                pont.envoyer(player, remove);
            }
        }
        viewers.clear();
    }
}
