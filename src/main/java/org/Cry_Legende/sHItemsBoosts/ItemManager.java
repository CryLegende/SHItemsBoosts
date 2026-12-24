package org.Cry_Legende.sHItemsBoosts;

import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public class ItemManager {

    private final SHItemsBoosts plugin;
    private final List<BoostType> boostTypes = new ArrayList<>();

    // CHANGEMENT MAJEUR : La structure de données principale.
    // On suit maintenant les boosts par leur point de spawn de base.
    // La valeur est notre nouvel objet qui contient le type de boost et l'UUID de l'item.
    private final Map<Location, ActiveBoost> activeBoosts = new ConcurrentHashMap<>();

    private final NamespacedKey boostItemKey;
    private BukkitTask spawnerTask;
    private BukkitTask pickupTask;

    // Réglages lus une fois au chargement (loadBoostTypes), plutôt qu'à chaque passage des tâches.
    private int maxItems;
    private double yOffset;
    private double pickupRadiusSquared;
    private boolean playSpawnSound;
    private Sound spawnSound;
    private float spawnSoundVolume;
    private float spawnSoundPitch;
    private double spawnSoundRadiusSquared;
    private boolean labelEnabled;
    private float labelScale;
    private double labelHeight;
    private double labelDistanceSquared;
    // Null sur un serveur dont les noms ont changé : les boosts restent, sans nom flottant
    private final Pont pont;

    public ItemManager(SHItemsBoosts plugin) {
        this.plugin = plugin;
        this.boostItemKey = new NamespacedKey(plugin, "shib_boost_item");
        Pont found = null;
        try {
            found = Pont.creer();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            plugin.getLogger().warning("Nom des boosts indisponible sur ce serveur : " + e);
        }
        this.pont = found;
    }

    /** Le jeu d'un joueur a oublié les noms qu'on lui montrait : ils lui seront renvoyés. */
    void forget(UUID player) {
        for (ActiveBoost boost : activeBoosts.values()) {
            if (boost.label != null) {
                boost.label.forget(player);
            }
        }
    }

    /**
     * Vérifie si un boost avec un UUID d'item spécifique est actuellement suivi par le manager.
     *
     * @param uuid L'UUID de l'entité Item à vérifier.
     * @return true si l'item est activement suivi, false sinon.
     */
    public boolean isBoostTracked(UUID uuid) {
        // On vérifie si l'un des objets ActiveBoost dans notre map contient cet UUID.
        return activeBoosts.values().stream().anyMatch(boost -> boost.getItemEntityId().equals(uuid));
    }

    public int boostTypeCount() {
        return boostTypes.size();
    }

    // --- spawnSingleItem() a été modifié pour utiliser la nouvelle structure ---
    private boolean spawnSingleItem() {
        // On vérifie la taille de notre nouvelle map
        if (activeBoosts.size() >= maxItems || boostTypes.isEmpty()) {
            return false;
        }

        // On utilise les clés de la nouvelle map pour savoir quels points sont occupés
        List<Location> availableLocations = new ArrayList<>(plugin.getLocationManager().getSpawnLocations().values());
        availableLocations.removeAll(activeBoosts.keySet());

        if (availableLocations.isEmpty()) {
            return false;
        }

        Location spawnLocation = availableLocations.get(ThreadLocalRandom.current().nextInt(availableLocations.size())); // C'est notre clé
        BoostType boostToSpawn = getRandomWeightedBoost();
        if (boostToSpawn == null) return false;

        Location itemSpawnLocation = spawnLocation.clone().add(0.5, yOffset, 0.5);

        // isChunkLoaded() ne charge rien, contrairement à getChunk() qui chargeait le chunk de façon synchrone.
        if (!itemSpawnLocation.isWorldLoaded() || !itemSpawnLocation.isChunkLoaded()) return false;

        // La création de l'item reste la même...
        ItemStack itemStack = new ItemStack(boostToSpawn.getItemType());
        ItemMeta meta = itemStack.getItemMeta();
        meta.setDisplayName(boostToSpawn.getDisplayName());
        if (boostToSpawn.isEnchanted()) {
            meta.addEnchant(Enchantment.LUCK_OF_THE_SEA, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        meta.getPersistentDataContainer().set(boostItemKey, PersistentDataType.BYTE, (byte) 1);
        itemStack.setItemMeta(meta);

        Item droppedItem = itemSpawnLocation.getWorld().dropItem(itemSpawnLocation, itemStack);
        droppedItem.setGravity(false);
        droppedItem.setUnlimitedLifetime(true);
        droppedItem.setPickupDelay(Integer.MAX_VALUE);
        droppedItem.setVelocity(new Vector(0, 0, 0));

        // On stocke le nouvel objet ActiveBoost dans notre map
        Label label = null;
        if (labelEnabled && pont != null) {
            try {
                label = new Label(pont, itemSpawnLocation.clone().add(0, labelHeight, 0), boostToSpawn.getDisplayName(), labelScale);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Nom du boost '" + boostToSpawn.getId() + "' non montré", e);
            }
        }
        activeBoosts.put(spawnLocation, new ActiveBoost(boostToSpawn, droppedItem.getUniqueId(), label));

        if (playSpawnSound) {
            playSoundOnSpawn(itemSpawnLocation);
        }
        return true;
    }

    // --- checkPlayerProximity() est la partie la plus lourdement modifiée ---
    private void checkPlayerProximity() {
        if (activeBoosts.isEmpty()) return;

        Iterator<Map.Entry<Location, ActiveBoost>> iterator = activeBoosts.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Location, ActiveBoost> entry = iterator.next();
            Location spawnPointKey = entry.getKey();
            ActiveBoost activeBoost = entry.getValue();

            // On essaie de récupérer l'entité via son UUID.
            Entity entity = Bukkit.getEntity(activeBoost.getItemEntityId());

            // CAS 1 : L'entité n'existe plus (supprimée par une commande, etc.)
            // CAS 2 (juste après) : ce n'est pas un Item
            if (entity == null || !entity.isValid() || !(entity instanceof Item item)) {
                activeBoost.hideLabel();
                iterator.remove();
                continue;
            }
            Location itemLocation = item.getLocation();

            // CAS 3 : Le chunk est déchargé. L'entité est valide mais inaccessible : on la garde pour plus tard.
            if (!itemLocation.isChunkLoaded()) {
                activeBoost.hideLabel();
                continue;
            }

            // CAS 4 : Tout est normal, le chunk est chargé, l'item est là.
            boolean taken = false;
            for (Player player : item.getWorld().getPlayers()) {
                double distance = player.getLocation().distanceSquared(itemLocation);
                if (activeBoost.label != null) {
                    activeBoost.label.update(player, distance <= labelDistanceSquared);
                }
                if (taken || distance > pickupRadiusSquared || player.isDead()
                        || (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE)) {
                    continue;
                }
                taken = applyBoost(player, activeBoost);
            }
            if (taken) {
                activeBoost.hideLabel();
                item.remove(); // On supprime l'entité physique
                iterator.remove(); // On supprime le boost de notre map de suivi
            }
        }
    }

    // --- cleanup() doit aussi être mise à jour ---
    public void cleanup() {
        if (spawnerTask != null) spawnerTask.cancel();
        if (pickupTask != null) pickupTask.cancel();

        for (ActiveBoost boost : activeBoosts.values()) {
            boost.hideLabel();
            Entity entity = Bukkit.getEntity(boost.getItemEntityId());
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }
        activeBoosts.clear();
        plugin.getLogger().info("Tous les items de boost actifs ont été supprimés.");
    }

    // --- Les autres méthodes n'ont pas besoin de changements majeurs ---
    // (loadBoostTypes, burstSpawnInitialItems, cleanupOrphanedItems, getRandomWeightedBoost, playSoundOnSpawn, applyBoost, startTasks)
    // Je les inclus pour que tu aies le fichier complet et fonctionnel.

    public void loadBoostTypes() {
        boostTypes.clear();
        loadSettings();
        ConfigurationSection boostSection = plugin.config().getConfigurationSection("boosts");
        if (boostSection == null) {
            plugin.getLogger().warning("La section 'boosts' est manquante dans config.yml !");
            return;
        }
        for (String key : boostSection.getKeys(false)) {
            try {
                String path = "boosts." + key + ".";
                Material itemType = NomsJeu.materiau(plugin.config().getString(path + "item-type", "STONE"),
                    plugin.getLogger(), "config.yml " + path + "item-type");
                if (itemType == null) {
                    plugin.getLogger().warning("Le boost '" + key + "' sera ignoré.");
                    continue;
                }
                String displayName = ChatColor.translateAlternateColorCodes('&', plugin.config().getString(path + "display-name", "Boost"));
                boolean enchanted = plugin.config().getBoolean(path + "enchanted");
                PotionEffectType effectType = NomsJeu.effet(plugin.config().getString(path + "effect-type", "SPEED"),
                    plugin.getLogger(), "config.yml " + path + "effect-type");
                int duration = plugin.config().getInt(path + "duration-seconds", 10);
                int amplifier = plugin.config().getInt(path + "amplifier", 0);
                int weight = plugin.config().getInt(path + "weight", 10);
                String pickupMessage = plugin.config().getString(path + "pickup-message", "");
                String rawPickupSound = plugin.config().getString(path + "pickup-sound", "ENTITY_EXPERIENCE_ORB_PICKUP");
                // Son inconnu : signalé ici, le boost reste mais sans son
                Sound pickupSound = silence(rawPickupSound) ? null
                    : NomsJeu.son(rawPickupSound, plugin.getLogger(), "config.yml " + path + "pickup-sound");
                float pickupVolume = (float) plugin.config().getDouble(path + "pickup-sound-volume", 0.35);
                float pickupPitch = (float) plugin.config().getDouble(path + "pickup-sound-pitch", 1.2);
                if (effectType == null) {
                    plugin.getLogger().warning("Type d'effet invalide pour le boost '" + key + "'. Ce boost sera ignoré.");
                    continue;
                }
                boostTypes.add(new BoostType(key, itemType, displayName, enchanted, effectType, duration, amplifier, pickupMessage, pickupSound, pickupVolume, pickupPitch, weight));
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Erreur lors du chargement du boost '" + key + "' depuis config.yml.", e);
            }
        }
        plugin.getLogger().info(boostTypes.size() + " types de boost chargés.");
    }

    private void loadSettings() {
        maxItems = plugin.config().getInt("settings.max-concurrent-items", 20);
        yOffset = plugin.config().getDouble("settings.spawn-height-offset", 1.0);
        pickupRadiusSquared = Math.pow(plugin.config().getDouble("settings.pickup-radius", 1.5), 2);
        playSpawnSound = plugin.config().getBoolean("sound.play-sound-on-spawn", true);
        String rawSpawnSound = plugin.config().getString("sound.spawn-sound", "ENTITY_EXPERIENCE_ORB_PICKUP");
        spawnSound = !playSpawnSound || silence(rawSpawnSound) ? null
            : NomsJeu.son(rawSpawnSound, plugin.getLogger(), "config.yml sound.spawn-sound");
        spawnSoundVolume = (float) plugin.config().getDouble("sound.spawn-sound-volume", 0.5);
        spawnSoundPitch = (float) plugin.config().getDouble("sound.spawn-sound-pitch", 1.5);
        spawnSoundRadiusSquared = Math.pow(plugin.config().getDouble("sound.spawn-sound-radius", 25), 2);
        labelEnabled = plugin.config().getBoolean("label.enabled", true);
        labelScale = (float) Math.max(0.1, plugin.config().getDouble("label.scale", 0.5));
        labelHeight = plugin.config().getDouble("label.height", 0.55);
        labelDistanceSquared = Math.pow(Math.max(1, plugin.config().getDouble("label.distance", 12)), 2);
    }

    /** Son vide ou "none" : pas de son voulu, ce n'est pas une erreur. */
    static boolean silence(String raw) {
        return raw == null || raw.isBlank() || raw.trim().equalsIgnoreCase("none");
    }

    public void startTasks() {
        if (spawnerTask != null) spawnerTask.cancel();
        if (pickupTask != null) pickupTask.cancel();
        long spawnInterval = plugin.config().getLong("settings.spawn-check-interval-seconds", 5) * 20;
        spawnerTask = new BukkitRunnable() {
            @Override
            public void run() {
                spawnSingleItem();
            }
        }.runTaskTimer(plugin, 100L, spawnInterval);
        long pickupInterval = plugin.config().getLong("settings.pickup-check-interval-ticks", 10);
        pickupTask = new BukkitRunnable() {
            @Override
            public void run() {
                checkPlayerProximity();
            }
        }.runTaskTimer(plugin, 100L, pickupInterval);
    }

    public void burstSpawnInitialItems() {
        boolean burstEnabled = plugin.config().getBoolean("settings.startup-burst", true);
        if (!burstEnabled) return;
        new BukkitRunnable() {
            @Override
            public void run() {
                int spawnedCount = 0;
                for (int i = 0; i < maxItems; i++) {
                    if (spawnSingleItem()) {
                        spawnedCount++;
                    } else {
                        break;
                    }
                }
                plugin.getLogger().info(spawnedCount + " items ont été générés lors du 'burst spawn'.");
            }
        }.runTaskLater(plugin, 20L);
    }

    public void cleanupOrphanedItems() {
        int cleanedCount = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Item item : world.getEntitiesByClass(Item.class)) {
                ItemMeta meta = item.getItemStack().getItemMeta();
                if (meta != null && meta.getPersistentDataContainer().has(boostItemKey, PersistentDataType.BYTE)) {
                    item.remove();
                    cleanedCount++;
                }
            }
        }
        if (cleanedCount > 0) {
            plugin.getLogger().info(cleanedCount + " items orphelins ont été supprimés.");
        }
    }

    private BoostType getRandomWeightedBoost() {
        if (boostTypes.isEmpty()) return null;
        int totalWeight = boostTypes.stream().mapToInt(BoostType::getWeight).sum();
        if (totalWeight <= 0) return null;
        int randomValue = ThreadLocalRandom.current().nextInt(totalWeight);
        int currentWeight = 0;
        for (BoostType type : boostTypes) {
            currentWeight += type.getWeight();
            if (randomValue < currentWeight) {
                return type;
            }
        }
        return null;
    }

    private void playSoundOnSpawn(Location loc) {
        // Son invalide : signalé une fois au chargement (loadSettings)
        if (spawnSound == null) return;
        for (Player player : loc.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(loc) <= spawnSoundRadiusSquared) {
                player.playSound(loc, spawnSound, spawnSoundVolume, spawnSoundPitch);
            }
        }
    }

    /**
     * Donne le boost. Faux quand le joueur a déjà mieux : le boost reste sur place, et on le lui dit une fois par boost.
     */
    private boolean applyBoost(Player player, ActiveBoost active) {
        BoostType boost = active.getBoostType();
        PotionEffect current = player.getPotionEffect(boost.getEffectType());
        if (current != null && Rules.alreadyBetter(current.getAmplifier(), current.getDuration(),
                boost.getAmplifier(), boost.getDurationSeconds() * 20)) {
            if (active.told.add(player.getUniqueId())) {
                String text = plugin.message("pickup.already-better",
                    "%boost_name%", ChatColor.stripColor(boost.getDisplayName()));
                if (!text.isEmpty()) {
                    player.sendMessage(text);
                }
            }
            return false;
        }
        player.addPotionEffect(new PotionEffect(boost.getEffectType(), boost.getDurationSeconds() * 20, boost.getAmplifier(), false, true));
        if (boost.getPickupSound() != null) {
            try {
                player.playSound(player.getLocation(), boost.getPickupSound(), boost.getPickupSoundVolume(), boost.getPickupSoundPitch());
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Son de ramassage invalide pour le boost '" + boost.getId() + "'.");
            }
        }
        if (boost.getPickupMessage() != null && !boost.getPickupMessage().isEmpty()) {
            String displayName = ChatColor.stripColor(boost.getDisplayName());
            String message = boost.getPickupMessage()
                .replace("%boost_name%", displayName)
                .replace("%duration%", String.valueOf(boost.getDurationSeconds()));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', message));
        }
        return true;
    }
}
