<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHItemsBoosts

*Ajoute des boosts d'items dans une arène.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Ajoute des boosts d'items dans une arène.

Des items flottants apparaissent sur des points d'apparition posés par les admins (`locations.yml`) et donnent un effet de potion au joueur qui s'en approche. Les boosts, leurs poids et leurs sons se règlent dans `config.yml`.

Utilisé sur : **Opale**.

## Ce que voit le joueur

- Le nom du boost flotte **en petit** au-dessus de l'objet, dans sa couleur, pour les joueurs à 12 blocs au plus (`label` de `config.yml`). Il n'existe pas dans le monde : deux paquets quand on approche, un quand on s'éloigne, rien entre les deux. Il disparaît avec l'objet.
- Un boost que le joueur a déjà **en plus fort**, ou aussi fort pour au moins aussi longtemps, reste sur place pour un autre. Le joueur le lit une fois (`pickup.already-better` de `messages.yml`). Le même niveau avec moins de temps restant est pris : il rafraîchit la durée.
- Il faut être en survie ou en aventure pour le prendre ; un membre du staff invisible ne le prend pas.

## Commandes

Commande `/shitemsboosts`. Chaque sous-commande a sa permission, `shitemsboosts.admin` les donne toutes.

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/shitemsboosts add` | `/shib add` | Ajoute un point d'apparition à votre position. | `shitemsboosts.admin.add` |
| `/shitemsboosts remove <id>` | `/shib remove <id>` | Supprime un point d'apparition et le boost posé dessus. Les autres points gardent leur numéro jusqu'au redémarrage. | `shitemsboosts.admin.remove` |
| `/shitemsboosts list` | `/shib list` | Liste les points (cliquable pour se téléporter ou supprimer). | `shitemsboosts.admin.list` |
| `/shitemsboosts tp <id>` | `/shib tp <id>` | Vous téléporte à un point. | `shitemsboosts.admin.tp` |
| `/shitemsboosts forcecleanup [monde]` | `/shib forcecleanup [monde]` | Supprime d'un monde, à 3 blocs des points au plus, les items d'une ancienne version du plugin ; ceux des autres plugins ne sont pas touchés. | `shitemsboosts.admin.forcecleanup` |
| `/shitemsboosts inspect` | `/shib inspect` | Affiche les infos de l'item le plus proche. | `shitemsboosts.admin.inspect` |
| `/shitemsboosts reload` | `/shib reload` | Recharge `config.yml` et `messages.yml`, retire puis repose les boosts. | `shitemsboosts.admin.reload` |

`list`, `remove`, `reload` et `forcecleanup <monde>` marchent aussi depuis la console. `locations.yml` n'est pas relu par `reload` : il est réécrit à chaque ajout ou retrait.

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shitemsboosts.admin` | Toute l'administration (parent des permissions ci-dessous). | `op` |
| `shitemsboosts.admin.add` | `add`. | `op` |
| `shitemsboosts.admin.remove` | `remove`. | `op` |
| `shitemsboosts.admin.list` | `list`. | `op` |
| `shitemsboosts.admin.tp` | `tp`. | `op` |
| `shitemsboosts.admin.forcecleanup` | `forcecleanup`. | `op` |
| `shitemsboosts.admin.inspect` | `inspect`. | `op` |
| `shitemsboosts.admin.reload` | `reload`. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHItemsBoosts/
├── <a href="src/main/resources/config.yml">config.yml</a>      boosts, poids, sons, limites
├── <a href="src/main/resources/messages.yml">messages.yml</a>    messages du chat
└── locations.yml     points d'apparition (créé par le plugin)
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
