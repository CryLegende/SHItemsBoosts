package org.Cry_Legende.sHItemsBoosts;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Représente un boost actuellement actif dans le monde : son type, l'UUID de l'objet posé, son nom flottant et les
 * joueurs à qui l'on a déjà dit qu'ils ont mieux.
 */
public class ActiveBoost {
    private final BoostType boostType;
    private final UUID itemEntityId;
    final Label label;
    final Set<UUID> told = new HashSet<>();

    ActiveBoost(BoostType boostType, UUID itemEntityId, Label label) {
        this.boostType = boostType;
        this.itemEntityId = itemEntityId;
        this.label = label;
    }

    public BoostType getBoostType() {
        return boostType;
    }

    public UUID getItemEntityId() {
        return itemEntityId;
    }

    void hideLabel() {
        if (label != null) {
            label.hide();
        }
    }
}
