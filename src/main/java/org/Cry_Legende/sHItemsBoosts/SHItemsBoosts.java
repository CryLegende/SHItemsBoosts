package org.Cry_Legende.sHItemsBoosts;

import org.Cry_Legende.sHItemsBoosts.commands.SHIBCommand;
import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.Socle;
import org.bukkit.ChatColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class SHItemsBoosts extends JavaPlugin {

    private static SHItemsBoosts instance;
    private LocationManager locationManager;
    private ItemManager itemManager;
    private volatile YamlConfiguration config;
    private volatile YamlConfiguration messages;

    @Override
    public void onEnable() {
        Socle.demarrer(this);
        instance = this;

        // Chargement de la configuration : les options nouvelles du jar sont ajoutées aux fichiers du serveur
        loadConfigAtStartup();
        loadMessagesAtStartup();

        // Initialisation des gestionnaires
        this.locationManager = new LocationManager(new File(getDataFolder(), "locations.yml"), getLogger());
        this.itemManager = new ItemManager(this);

        itemManager.cleanupOrphanedItems();

        // Chargement des données
        locationManager.loadLocations();
        itemManager.loadBoostTypes();

        // Démarrage des tâches du gestionnaire d'items
        itemManager.startTasks();

        itemManager.burstSpawnInitialItems();

        // Enregistrement des commandes
        PluginCommand command = getCommand("shitemsboosts");
        SHIBCommand executor = new SHIBCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);

        getServer().getPluginManager().registerEvents(new ChunkListener(this, this.itemManager), this);

    }

    @Override
    public void onDisable() {
        // Arrêt des tâches et nettoyage
        if (itemManager != null) {
            itemManager.cleanup();
        }

    }

    /**
     * Relit config.yml et messages.yml. Si l'un des deux a une erreur de syntaxe, rien n'est appliqué (ni la config,
     * ni les boosts posés) : renvoie le fichier et la première ligne de l'erreur. Renvoie null quand tout est rechargé.
     * locations.yml (les points d'apparition) n'est pas relu : la mémoire fait foi, chaque ajout ou retrait l'écrit.
     */
    public String[] reloadPlugin() {
        YamlConfiguration newConfig;
        try {
            newConfig = readConfig();
        } catch (IOException | InvalidConfigurationException e) {
            return new String[]{"config.yml", firstLine(e).replaceFirst("^config\\.yml : ", "")};
        }
        YamlConfiguration newMessages;
        try {
            newMessages = readMessages();
        } catch (IOException | InvalidConfigurationException e) {
            return new String[]{"messages.yml", firstLine(e).replaceFirst("^messages\\.yml : ", "")};
        }

        // Retire les boosts posés, applique la nouvelle configuration puis repose les boosts
        itemManager.cleanup();
        config = newConfig;
        messages = newMessages;
        itemManager.loadBoostTypes();
        itemManager.startTasks();
        itemManager.burstSpawnInitialItems();
        getLogger().info("SHItemsBoosts a été rechargé.");
        return null;
    }

    // ------------------------------------------------------------------ config

    /** config.yml du serveur, complété par les options nouvelles du jar ; « boosts » ne reçoit jamais les exemples du jar. */
    private YamlConfiguration readConfig() throws IOException, InvalidConfigurationException {
        return FichierConfig.charger(this, "config.yml", "boosts");
    }

    private void loadConfigAtStartup() {
        try {
            config = readConfig();
        } catch (IOException | InvalidConfigurationException e) {
            // Fichier laissé tel quel : réglages du jar, aucun boost tant qu'il n'est pas corrigé
            getLogger().warning("config.yml illisible, réglages par défaut et aucun boost : " + firstLine(e));
            config = new YamlConfiguration();
            config.setDefaults(jarFile("config.yml"));
        }
    }

    /** Configuration en cours (config.yml). */
    public YamlConfiguration config() {
        return config;
    }

    // ------------------------------------------------------------------ messages

    private void loadMessagesAtStartup() {
        try {
            messages = readMessages();
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().warning("messages.yml illisible, textes par défaut utilisés : " + firstLine(e));
            messages = jarFile("messages.yml");
        }
    }

    private YamlConfiguration jarFile(String name) {
        try (InputStream in = getResource(name)) {
            if (in != null) {
                return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            getLogger().warning(name + " du jar illisible : " + e.getMessage());
        }
        return new YamlConfiguration();
    }

    /** messages.yml du serveur, complété par les textes nouveaux du jar ; les clés absentes retombent sur le texte du jar. */
    private YamlConfiguration readMessages() throws IOException, InvalidConfigurationException {
        return FichierConfig.charger(this, "messages.yml");
    }

    private static String firstLine(Exception e) {
        String text = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        int end = text.indexOf('\n');
        return (end < 0 ? text : text.substring(0, end)).trim();
    }

    /** Texte de messages.yml avec ses variables remplacées (paires %clé% / valeur) et ses codes couleur &. */
    public String message(String key, String... replacements) {
        String text = messages.getString(key);
        if (text == null) {
            text = "";
        }
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    public static SHItemsBoosts getInstance() {
        return instance;
    }

    public LocationManager getLocationManager() {
        return locationManager;
    }

    public ItemManager getItemManager() {
        return itemManager;
    }
}
