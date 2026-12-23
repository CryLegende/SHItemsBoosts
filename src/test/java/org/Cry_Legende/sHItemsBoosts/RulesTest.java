package org.Cry_Legende.sHItemsBoosts;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RulesTest {

    @Test
    void plusFortReste() {
        assertTrue(Rules.alreadyBetter(2, 40, 1, 200));
    }

    @Test
    void plusFaibleEstPris() {
        assertFalse(Rules.alreadyBetter(0, 6000, 1, 200));
    }

    @Test
    void memeNiveauSelonLaDuree() {
        assertTrue(Rules.alreadyBetter(1, 201, 1, 200));
        assertTrue(Rules.alreadyBetter(1, 200, 1, 200));
        assertTrue(Rules.alreadyBetter(1, -1, 1, 200));
        assertFalse(Rules.alreadyBetter(1, 60, 1, 200));
    }
}
