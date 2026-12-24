package org.Cry_Legende.sHItemsBoosts;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.Cry_Legende.socle.Couleurs;
import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/** Pose les boosts sur leurs points, montre leur nom, et les donne à qui s'en approche. Fil principal, sauf {@link #forget}. */
public class ItemManager {

    private final SHItemsBoosts plugin;
    private final List<BoostType> boostTypes = new ArrayList<>();
    /** Boosts posés, par point d'apparition. */
    private final Map<Location, ActiveBoost> activeBoosts = new ConcurrentHashMap<>();

    private final NamespacedKey boostItemKey;
    private BukkitTask spawnerTask;
    private BukkitTask pickupTask;

    // Réglages lus une fois au chargement (loadBoostTypes), plutôt qu'à chaque passage des tâches.
    private int maxItems;
    private double yOffset;
    private double pickupRadiusSquared;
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

    // ------------------------------------------------------------------ réglages

    /** Relit les réglages et les boosts de config.yml ; un boost mal écrit est dit et ignoré. */
    public void loadBoostTypes() {
        boostTypes.clear();
        loadSettings();
        ConfigurationSection boosts = plugin.config().getConfigurationSection("boosts");
        for (String id : boosts == null ? List.<String>of() : boosts.getKeys(false)) {
            ConfigurationSection boost = boosts.getConfigurationSection(id);
            if (boost != null) {
                loadBoost(id, boost, "config.yml, boosts." + id + ".");
            }
        }
        plugin.getLogger().info(boostTypes.size() + " types de boost chargés.");
    }

    private void loadBoost(String id, ConfigurationSection boost, String where) {
        Material item = NomsJeu.materiau(boost.getString("item-type", "STONE"), plugin.getLogger(), where + "item-type");
        PotionEffectType effect = NomsJeu.effet(boost.getString("effect-type", "SPEED"), plugin.getLogger(), where + "effect-type");
        if (item != null && (item.isAir() || !item.isItem())) {
            plugin.getLogger().warning(where + "item-type : « " + boost.getString("item-type") + " » n'est pas un objet.");
            item = null;
        }
        if (item == null || effect == null) {
            plugin.getLogger().warning("Le boost « " + id + " » est ignoré tant que ce n'est pas corrigé.");
            return;
        }
        Component name = Couleurs.composant(boost.getString("display-name", "Boost"));
        boostTypes.add(new BoostType(id, item, name, PlainTextComponentSerializer.plainText().serialize(name), boost.getBoolean("enchanted"), effect,
            boost.getInt("duration-seconds", 10), boost.getInt("amplifier", 0), boost.getString("pickup-message", ""),
            sound(boost.getString("pickup-sound", "ENTITY_EXPERIENCE_ORB_PICKUP"), where + "pickup-sound"),
            (float) boost.getDouble("pickup-sound-volume", 0.35), (float) boost.getDouble("pickup-sound-pitch", 1.2),
            Math.max(0, boost.getInt("weight", 10))));
    }

    private void loadSettings() {
        YamlConfiguration config = plugin.config();
        maxItems = config.getInt("settings.max-concurrent-items");
        yOffset = config.getDouble("settings.spawn-height-offset");
        pickupRadiusSquared = Math.pow(config.getDouble("settings.pickup-radius"), 2);
        spawnSound = config.getBoolean("sound.play-sound-on-spawn") ? sound(config.getString("sound.spawn-sound"), "config.yml, sound.spawn-sound") : null;
        spawnSoundVolume = (float) config.getDouble("sound.spawn-sound-volume");
        spawnSoundPitch = (float) config.getDouble("sound.spawn-sound-pitch");
        spawnSoundRadiusSquared = Math.pow(config.getDouble("sound.spawn-sound-radius"), 2);
        labelEnabled = config.getBoolean("label.enabled");
        labelScale = (float) Math.max(0.1, config.getDouble("label.scale"));
        labelHeight = config.getDouble("label.height");
        labelDistanceSquared = Math.pow(Math.max(1, config.getDouble("label.distance")), 2);
    }

    /** Null pour un son vide, « none », ou inconnu (dit dans la console). */
    private Sound sound(String raw, String where) {
        return raw == null || raw.isBlank() || raw.trim().equalsIgnoreCase("none") ? null : NomsJeu.son(raw, plugin.getLogger(), where);
    }

    public int boostTypeCount() {
        return boostTypes.size();
    }

    // ------------------------------------------------------------------ tâches

    public void startTasks() {
        stopTasks();
        long spawnInterval = Math.max(1, plugin.config().getLong("settings.spawn-check-interval-seconds")) * 20;
        long pickupInterval = Math.max(1, plugin.config().getLong("settings.pickup-check-interval-ticks"));
        spawnerTask = Bukkit.getScheduler().runTaskTimer(plugin, this::spawnSingleItem, 100L, spawnInterval);
        pickupTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkPlayerProximity, 100L, pickupInterval);
    }

    private void stopTasks() {
        if (spawnerTask != null) spawnerTask.cancel();
        if (pickupTask != null) pickupTask.cancel();
    }

    /** settings.startup-burst : tous les boosts possibles d'un coup, un par point dont le chunk est chargé. */
    public void burstSpawnInitialItems() {
        if (!plugin.config().getBoolean("settings.startup-burst")) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            int spawned = 0;
            while (spawnSingleItem()) {
                spawned++;
            }
            plugin.getLogger().info(spawned + " boosts posés d'un coup.");
        }, 20L);
    }

    /** Pose un boost sur un point libre dont le chunk est chargé. Faux s'il n'y a rien à poser, ou nulle part où le poser. */
    private boolean spawnSingleItem() {
        if (activeBoosts.size() >= maxItems) {
            return false;
        }
        List<Location> free = new ArrayList<>(plugin.getLocationManager().getSpawnLocations().values());
        // isChunkLoaded() ne charge rien, contrairement à getChunk()
        free.removeIf(point -> activeBoosts.containsKey(point) || !point.isWorldLoaded() || !point.isChunkLoaded());
        BoostType type = free.isEmpty() ? null : randomBoost();
        if (type == null) {
            return false;
        }
        Location point = free.get(ThreadLocalRandom.current().nextInt(free.size()));
        Location at = point.clone().add(0.5, yOffset, 0.5);

        ItemStack stack = new ItemStack(type.itemType());
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(type.displayName());
        if (type.enchanted()) {
            meta.addEnchant(Enchantment.LUCK_OF_THE_SEA, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        meta.getPersistentDataContainer().set(boostItemKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);

        Item item = at.getWorld().dropItem(at, stack);
        // Jamais écrit avec le monde : un arrêt brutal ne laisse pas d'objet que personne ne peut ramasser
        item.setPersistent(false);
        item.setGravity(false);
        item.setUnlimitedLifetime(true);
        item.setPickupDelay(Integer.MAX_VALUE);
        item.setVelocity(new Vector(0, 0, 0));

        activeBoosts.put(point, new ActiveBoost(type, item.getUniqueId(), label(type, at)));
        playSpawnSound(at);
        return true;
    }

    private Label label(BoostType type, Location at) {
        if (!labelEnabled || pont == null) {
            return null;
        }
        try {
            return new Label(pont, at.clone().add(0, labelHeight, 0), type.displayName(), labelScale);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Nom du boost « " + type.id() + " » non montré", e);
            return null;
        }
    }

    private void playSpawnSound(Location at) {
        if (spawnSound == null) return;
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= spawnSoundRadiusSquared) {
                player.playSound(at, spawnSound, spawnSoundVolume, spawnSoundPitch);
            }
        }
    }

    /** Un boost au hasard, selon les poids ; null s'il n'y en a aucun. */
    private BoostType randomBoost() {
        int total = boostTypes.stream().mapToInt(BoostType::weight).sum();
        if (total <= 0) return null;
        int drawn = ThreadLocalRandom.current().nextInt(total);
        for (BoostType type : boostTypes) {
            drawn -= type.weight();
            if (drawn < 0) return type;
        }
        return null;
    }

    // ------------------------------------------------------------------ ramassage

    private void checkPlayerProximity() {
        for (Iterator<ActiveBoost> boosts = activeBoosts.values().iterator(); boosts.hasNext(); ) {
            ActiveBoost boost = boosts.next();
            // Objet retiré par une commande, ou parti avec son chunk : son point est de nouveau libre
            if (!(Bukkit.getEntity(boost.item()) instanceof Item item) || !item.isValid()) {
                boost.hideLabel();
                boosts.remove();
                continue;
            }
            if (nearOf(item, boost)) {
                boost.hideLabel();
                item.remove();
                boosts.remove();
            }
        }
    }

    /** Montre le nom du boost aux joueurs proches et le donne au premier qui le touche. Vrai s'il est pris. */
    private boolean nearOf(Item item, ActiveBoost boost) {
        Location at = item.getLocation();
        boolean taken = false;
        for (Player player : item.getWorld().getPlayers()) {
            double distance = player.getLocation().distanceSquared(at);
            if (boost.label() != null) {
                boost.label().update(player, distance <= labelDistanceSquared);
            }
            if (!taken && distance <= pickupRadiusSquared && canTake(player)) {
                taken = applyBoost(player, boost);
            }
        }
        return taken;
    }

    /** Un membre du staff invisible ne fait pas disparaître un boost sous les yeux des joueurs. */
    private static boolean canTake(Player player) {
        return !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
            && player.getMetadata("vanished").stream().noneMatch(MetadataValue::asBoolean);
    }

    /**
     * Donne le boost. Faux quand le joueur a déjà mieux : le boost reste sur place, et on le lui dit une fois par boost.
     */
    private boolean applyBoost(Player player, ActiveBoost active) {
        BoostType boost = active.type();
        PotionEffect current = player.getPotionEffect(boost.effectType());
        if (current != null && Rules.alreadyBetter(current.getAmplifier(), current.getDuration(),
                boost.amplifier(), boost.durationSeconds() * 20)) {
            if (active.told().add(player.getUniqueId())) {
                plugin.send(player, "pickup.already-better", "%boost_name%", boost.plainName());
            }
            return false;
        }
        player.addPotionEffect(new PotionEffect(boost.effectType(), boost.durationSeconds() * 20, boost.amplifier(), false, true));
        if (boost.pickupSound() != null) {
            player.playSound(player.getLocation(), boost.pickupSound(), boost.pickupSoundVolume(), boost.pickupSoundPitch());
        }
        if (!boost.pickupMessage().isEmpty()) {
            player.sendMessage(Couleurs.composant(boost.pickupMessage()
                .replace("%boost_name%", boost.plainName())
                .replace("%duration%", String.valueOf(boost.durationSeconds()))));
        }
        return true;
    }

    // ------------------------------------------------------------------ retrait

    /** Arrêt ou rechargement : tous les boosts posés sont retirés. */
    public void cleanup() {
        stopTasks();
        activeBoosts.values().forEach(this::remove);
        activeBoosts.clear();
    }

    /** Le point vient d'être supprimé : le boost posé dessus part avec lui. */
    public void removeAt(Location point) {
        ActiveBoost boost = activeBoosts.remove(point);
        if (boost != null) {
            remove(boost);
        }
    }

    private void remove(ActiveBoost boost) {
        boost.hideLabel();
        Entity entity = Bukkit.getEntity(boost.item());
        if (entity != null) {
            entity.remove();
        }
    }

    /** Le jeu d'un joueur a oublié les noms qu'on lui montrait (tout fil du jeu) : ils lui seront renvoyés. */
    void forget(UUID player) {
        for (ActiveBoost boost : activeBoosts.values()) {
            if (boost.label() != null) {
                boost.label().forget(player);
            }
        }
    }

    // ------------------------------------------------------------------ objets laissés par un arrêt brutal

    /** Vrai pour l'objet d'un boost, posé ou oublié. */
    public boolean isBoostItem(Item item) {
        return item.getItemStack().getPersistentDataContainer().has(boostItemKey, PersistentDataType.BYTE);
    }

    /** Vrai pour l'objet d'un boost que plus rien ne suit. */
    boolean isOrphan(Item item) {
        return isBoostItem(item) && activeBoosts.values().stream().noneMatch(boost -> boost.item().equals(item.getUniqueId()));
    }

    public void cleanupOrphanedItems() {
        int cleaned = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Item item : world.getEntitiesByClass(Item.class)) {
                if (isBoostItem(item)) {
                    item.remove();
                    cleaned++;
                }
            }
        }
        if (cleaned > 0) {
            plugin.getLogger().info(cleaned + " objets de boost oubliés ont été retirés.");
        }
    }

    /**
     * Objets flottants impossibles à ramasser, sans la marque des boosts, à 3 blocs d'un point au plus : ceux d'une version du
     * plugin d'avant la marque. Plus loin, c'est l'objet d'un autre plugin.
     *
     * @return combien ont été retirés
     */
    public int cleanupOldItems(World world) {
        List<Location> points = plugin.getLocationManager().getSpawnLocations().values().stream().filter(point -> world.equals(point.getWorld())).toList();
        int cleaned = 0;
        for (Item item : world.getEntitiesByClass(Item.class)) {
            if (item.getPickupDelay() > 30000 && !isBoostItem(item)
                    && points.stream().anyMatch(point -> point.distanceSquared(item.getLocation()) <= 9)) {
                item.remove();
                cleaned++;
            }
        }
        return cleaned;
    }
}
