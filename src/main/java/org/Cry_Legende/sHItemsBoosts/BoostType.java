package org.Cry_Legende.sHItemsBoosts;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.potion.PotionEffectType;

/**
 * Un boost de config.yml.
 *
 * @param plainName   le nom sans ses couleurs, pour les messages
 * @param amplifier   niveau de l'effet, 0 = I
 * @param pickupSound son de celui qui le prend, ou null
 * @param weight      chances face aux autres boosts, 0 = n'apparaît jamais
 */
record BoostType(String id, Material itemType, Component displayName, String plainName, boolean enchanted, PotionEffectType effectType,
                 int durationSeconds, int amplifier, String pickupMessage, Sound pickupSound, float pickupSoundVolume,
                 float pickupSoundPitch, int weight) {
}
