package org.Cry_Legende.sHItemsBoosts;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les numéros de la liste affichée dans le chat : un second clic sur « supprimer » ne vise jamais un autre point. */
class LocationManagerTest {

    private static final Logger MUET = Logger.getAnonymousLogger();

    static {
        MUET.setUseParentHandlers(false);
    }

    private static LocationManager points(File dossier) {
        return new LocationManager(new File(dossier, "locations.yml"), MUET);
    }

    private static List<Integer> x(Map<Integer, Location> points) {
        return points.values().stream().map(Location::getBlockX).toList();
    }

    @Test
    void retirerUnPointNeRenumerotePasLesAutres(@TempDir File dossier) {
        LocationManager points = points(dossier);
        for (int x : new int[] {30, 10, 20}) {
            points.addLocation(new Location(null, x, 64, 0));
        }
        assertEquals(10, points.removeLocation(2).getBlockX());
        assertNull(points.removeLocation(2), "un second clic ne retire rien");
        assertEquals(List.of(1, 3), List.copyOf(points.getSpawnLocations().keySet()));
        assertEquals(20, points.getLocation(3).getBlockX());
        assertEquals(4, points.addLocation(new Location(null, 40, 64, 0)));
    }

    @Test
    void lesPointsReviennentDansLeMemeOrdre(@TempDir File dossier) {
        LocationManager points = points(dossier);
        for (int x : new int[] {30, 10, 20}) {
            points.addLocation(new Location(null, x, 64, 0));
        }
        points.removeLocation(1);
        LocationManager relus = points(dossier);
        relus.loadLocations();
        assertEquals(List.of(10, 20), x(relus.getSpawnLocations()));
        assertEquals(List.of(1, 2), List.copyOf(relus.getSpawnLocations().keySet()));
    }

    @Test
    void unFichierIllisibleEstGarde(@TempDir File dossier) throws Exception {
        Files.writeString(new File(dossier, "locations.yml").toPath(), "locations:\n- x: '1\n");
        LocationManager points = points(dossier);
        points.loadLocations();
        assertTrue(points.getSpawnLocations().isEmpty());
        assertNotNull(points.addLocation(new Location(null, 1, 2, 3)));
        assertEquals("locations:\n- x: '1\n", Files.readString(new File(dossier, "locations.yml.illisible").toPath()));
    }
}
