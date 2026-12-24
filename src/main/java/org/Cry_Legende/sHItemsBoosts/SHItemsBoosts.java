package org.Cry_Legende.sHItemsBoosts;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHItemsBoosts.commands.SHIBCommand;
import org.Cry_Legende.socle.Couleurs;
import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.Socle;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class SHItemsBoosts extends JavaPlugin {

    private LocationManager locationManager;
    private ItemManager itemManager;
    private volatile YamlConfiguration config;
    private volatile YamlConfiguration messages;

    @Override
    public void onEnable() {
        Socle.demarrer(this);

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
     * Relit config.yml et messages.yml. Si l'un des deux est illisible, rien n'est appliqué (ni la config, ni les boosts posés) :
     * renvoie le fichier et ce qui ne va pas. Renvoie null quand tout est rechargé. locations.yml (les points d'apparition) n'est
     * pas relu : la mémoire fait foi, chaque ajout ou retrait l'écrit.
     */
    public String[] reloadPlugin() {
        YamlConfiguration newConfig;
        YamlConfiguration newMessages;
        String file = "config.yml";
        try {
            newConfig = readConfig();
            file = "messages.yml";
            newMessages = readMessages();
        } catch (IOException | InvalidConfigurationException e) {
            // le message donne déjà le nom du fichier : la cause seule, sans lui
            return new String[]{file, e.getCause() instanceof InvalidConfigurationException c ? c.getMessage() : String.valueOf(e.getMessage())};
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
            getLogger().severe(e.getMessage() + ". Réglages du jar et aucun boost en attendant.");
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
            getLogger().severe(e.getMessage() + ". Les textes du jar s'appliquent en attendant.");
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

    /** Un texte de messages.yml tel qu'écrit, à glisser dans un autre ; vide s'il n'existe pas. */
    public String text(String key) {
        String text = messages.getString(key);
        return text == null ? "" : text;
    }

    /** Un texte de messages.yml en composant, ses variables remplacées (paires %clé% / valeur). */
    public Component message(String key, String... replacements) {
        String text = text(key);
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return Couleurs.composant(text);
    }

    /** Envoie un texte de messages.yml ; un texte vidé n'est pas envoyé. */
    public void send(CommandSender to, String key, String... replacements) {
        Component message = message(key, replacements);
        if (!message.equals(Component.empty())) {
            to.sendMessage(message);
        }
    }

    public LocationManager getLocationManager() {
        return locationManager;
    }

    public ItemManager getItemManager() {
        return itemManager;
    }
}
