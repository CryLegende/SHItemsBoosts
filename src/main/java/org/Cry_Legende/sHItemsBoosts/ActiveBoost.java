package org.Cry_Legende.sHItemsBoosts;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Un boost posé dans le monde.
 *
 * @param item  entité de son objet
 * @param label nom au-dessus, ou null
 * @param told  joueurs à qui l'on a déjà dit qu'ils ont mieux
 */
record ActiveBoost(BoostType type, UUID item, Label label, Set<UUID> told) {

    ActiveBoost(BoostType type, UUID item, Label label) {
        this(type, item, label, new HashSet<>());
    }

    void hideLabel() {
        if (label != null) {
            label.hide();
        }
    }
}
