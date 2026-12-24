package org.Cry_Legende.sHItemsBoosts;

import org.Cry_Legende.socle.FichierYaml;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Les points d'apparition (locations.yml), numérotés dans l'ordre du fichier. Un numéro garde son point jusqu'au redémarrage : dans
 * la liste affichée dans le chat, un second clic sur « supprimer » ne vise jamais un autre point.
 */
public class LocationManager {

    private final Logger logger;
    private final File locationsFile;

    private final Map<Integer, Location> spawnLocations = new ConcurrentSkipListMap<>();
    // Points dont le monde n'est pas encore chargé (PhantomWorlds) : gardés tels quels et réécrits à chaque sauvegarde.
    private final List<Map<?, ?>> pendingLocations = new ArrayList<>();
    private int nextId = 1;

    LocationManager(File locationsFile, Logger logger) {
        this.locationsFile = locationsFile;
        this.logger = logger;
    }

    public void loadLocations() {
        spawnLocations.clear();
        pendingLocations.clear();

        // Lecture brute : la désérialisation Bukkit rendrait null (et la sauvegarde suivante effacerait) les points d'un monde pas encore chargé.
        List<?> rawList = null;
        if (locationsFile.exists()) {
            try {
                rawList = FichierYaml.lire(locationsFile.getName(), Files.readString(locationsFile.toPath())).get("locations") instanceof List<?> list ? list : null;
            } catch (IOException e) {
                // la prochaine sauvegarde réécrirait un fichier vide : on en garde une copie
                logger.severe(e.getMessage() + ". Une copie est gardée sous le nom locations.yml.illisible, à corriger puis à remettre serveur éteint.");
                try {
                    Files.copy(locationsFile.toPath(), locationsFile.toPath().resolveSibling("locations.yml.illisible"),
                        StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException copyError) {
                    logger.log(Level.SEVERE, "Copie de locations.yml impossible", copyError);
                }
            }
        }
        if (rawList == null) {
            nextId = 1;
            logger.info("Aucun point d'apparition : /shitemsboosts add en pose un.");
            return;
        }

        int currentId = 1;
        for (Object obj : rawList) {
            if (!(obj instanceof Map<?, ?> raw)) continue;
            Location location = deserialize(raw);
            if (location != null) {
                spawnLocations.put(currentId++, location);
            } else {
                pendingLocations.add(raw);
            }
        }
        nextId = currentId;
        logger.info((nextId - 1) + " points d'apparition chargés.");
        if (!pendingLocations.isEmpty()) {
            logger.info(pendingLocations.size() + " points d'apparition en attente du chargement de leur monde.");
        }
    }

    /** Location lue depuis la map YAML, ou null si son monde n'est pas (encore) chargé. */
    @SuppressWarnings("unchecked")
    private Location deserialize(Map<?, ?> raw) {
        try {
            return Location.deserialize((Map<String, Object>) raw);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Un monde vient de se charger : résout les points en attente, sans relire le fichier ni toucher aux autres. */
    public void resolvePending() {
        if (pendingLocations.isEmpty()) return;
        int resolved = 0;
        for (Iterator<Map<?, ?>> it = pendingLocations.iterator(); it.hasNext(); ) {
            Location location = deserialize(it.next());
            if (location != null) {
                spawnLocations.put(nextId++, location);
                it.remove();
                resolved++;
            }
        }
        if (resolved > 0) {
            logger.info(resolved + " points d'apparition retrouvés après le chargement de leur monde.");
        }
    }

    private void saveLocations() {
        // Points résolus + points en attente, pour ne rien perdre tant qu'un monde n'est pas chargé.
        List<Object> locationList = new ArrayList<>(spawnLocations.values());
        locationList.addAll(pendingLocations);
        YamlConfiguration locationsConfig = new YamlConfiguration();
        locationsConfig.set("locations", locationList);
        try {
            locationsConfig.save(locationsFile);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Impossible de sauvegarder le fichier locations.yml", e);
        }
    }

    public int addLocation(Location location) {
        int newId = nextId++;
        spawnLocations.put(newId, location);
        saveLocations();
        return newId;
    }

    /** @return le point retiré, ou null si ce numéro n'existe pas */
    public Location removeLocation(int id) {
        Location removed = spawnLocations.remove(id);
        if (removed != null) {
            saveLocations();
        }
        return removed;
    }

    public Location getLocation(int id) {
        return spawnLocations.get(id);
    }

    /** Copie des points, par numéro. */
    public Map<Integer, Location> getSpawnLocations() {
        return new TreeMap<>(spawnLocations);
    }
}
