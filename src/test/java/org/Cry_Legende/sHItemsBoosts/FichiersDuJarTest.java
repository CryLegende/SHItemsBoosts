package org.Cry_Legende.sHItemsBoosts;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** messages.yml et le code disent la même chose : ni texte manquant, ni texte que rien n'envoie. */
class FichiersDuJarTest {

    @Test
    void chaqueTexteExisteEtSert() throws Exception {
        YamlConfiguration jar = new YamlConfiguration();
        jar.load(new File("src/main/resources/messages.yml"));
        Set<String> ecrits = new TreeSet<>(jar.getKeys(true));
        ecrits.removeIf(jar::isConfigurationSection);
        Set<String> employes = new TreeSet<>();
        Pattern cle = Pattern.compile("(?:message\\(|send\\(\\w+, |\\? )\"([a-z.-]+)\"(?: : \"([a-z.-]+)\")?");
        try (Stream<Path> fichiers = Files.walk(Path.of("src/main/java"))) {
            for (Path fichier : fichiers.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher m = cle.matcher(Files.readString(fichier, StandardCharsets.UTF_8));
                while (m.find()) {
                    employes.add(m.group(1));
                    if (m.group(2) != null) {
                        employes.add(m.group(2));
                    }
                }
            }
        }
        assertEquals(employes, ecrits);
    }
}
