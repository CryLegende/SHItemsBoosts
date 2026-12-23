package org.Cry_Legende.sHItemsBoosts;

/** Ce qu'un joueur a-t-il déjà ? */
final class Rules {

    private Rules() {
    }

    /**
     * Vrai quand le boost n'apporterait rien et doit rester sur place : le joueur a déjà le même effet plus fort, ou au
     * même niveau pour au moins aussi longtemps.
     *
     * @param currentAmplifier niveau en cours (0 = I)
     * @param currentTicks     durée restante en ticks, négative pour un effet sans fin
     */
    static boolean alreadyBetter(int currentAmplifier, int currentTicks, int boostAmplifier, int boostTicks) {
        if (currentAmplifier != boostAmplifier) {
            return currentAmplifier > boostAmplifier;
        }
        return currentTicks < 0 || currentTicks >= boostTicks;
    }
}
