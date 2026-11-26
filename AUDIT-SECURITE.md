# Audit de sécurité — [SBW] Ultima Ratio

Date : 2026-11-26 · Périmètre : `src/main/java` (138 fichiers), `build.gradle`, `libs/`.
Menace considérée : un joueur avec un client modifié sur un serveur multijoueur (packets forgés, spam, vol de drone).

## Résumé

Le code réseau est globalement propre : chaque paquet client → serveur revérifie côté serveur
(sender non nul, valeurs finies, distances, chunk chargé avant `getBlockState`, siège du véhicule).
Aucune faille critique (pas d'exec, pas de désérialisation Java, pas d'I/O fichier piloté par le réseau,
pas de commande). Trois points à corriger, le reste est mineur.

| # | Gravité | Sujet |
|---|---------|-------|
| 1 | Moyenne — **corrigé** | Un drone dont le lien coupe redevient libre : n'importe qui peut le voler |
| 2 | Moyenne — **corrigé** | `GcsRefreshMessage` sans limite de débit : scan de toutes les entités par paquet |
| 3 | Faible — **en partie** | Un drone posé n'a pas de propriétaire avant la première prise en main |
| 4 | Faible  | `openGcs` lit `POWERED` sans vérifier que le bloc est une GCS |
| 5 | Info    | Jars locaux dans `libs/` sans somme de contrôle |

## 1. Vol de drone après coupure du lien — Moyenne

`Vsr700Entity.disconnectOperator` (`entity/Vsr700Entity.java:197`) met `controller = null`
(hors de portée, crash, signal perdu). Or `canBeOperatedBy` (`Vsr700Entity.java:286`) accepte
**tout joueur** quand le drone n'a pas d'équipe et `controller == null`.

Scénario : A pilote son MQ-9 depuis une GCS, dépasse la portée → lien coupé → B, à une autre GCS dans
la portée, sélectionne le drone et en devient le contrôleur (il peut tirer les Hellfire de A).
Même chose pour `loiterVehicleOf` (`event/VsrRemote.java:96`) : B peut changer l'orbite via la carte tactique.

À noter : `releaseGcs` (touche descendre) garde le contrôleur, donc seule la coupure involontaire perd la propriété.

Correction proposée : séparer « propriétaire » et « lien actif » — `disconnectOperator` ne vide plus
`controller`, il coupe seulement le lien GCS (`GCS_LINKS`/`PILOTS`). Le contrôleur reste le propriétaire.

## 2. Spam de `GcsRefreshMessage` — Moyenne (DoS serveur)

`VsrRemote.refreshGcs` → `openGcs` (`event/VsrRemote.java:129`) appelle
`serverLevel().getEntities(EntityTypeTest.forClass(Vsr700Entity.class), …)` : parcours de **toutes** les
entités du monde, tri, puis envoi d'un paquet. Le client légitime l'envoie 1×/s, mais rien n'empêche un
client modifié d'en envoyer des milliers par seconde tant qu'il est à 6 blocs d'une GCS alimentée.

Correction proposée : ignorer le paquet si le dernier refresh du joueur date de moins de ~10 ticks
(une `Map<UUID, Long>` de game time, vidée au logout comme les autres).

**Corrigé :** champ `owner` sauvegardé (`VsrOwner`), fixé au premier lien GCS et jamais effacé par une coupure. Un drone sans équipe ne peut plus être repris que par son propriétaire. Les anciennes sauvegardes reprennent `VsrController` comme propriétaire.

## 3. Drone sans propriétaire au départ — Faible

`controller` n'est affecté que dans `selectFromGcs` (`VsrRemote.java:149`). Un drone posé par A, sans
équipe scoreboard, peut être pris en premier par B s'il est plus rapide à une GCS. À régler en même temps
que le #1 : affecter `controller` au joueur qui pose/déploie le drone.

**Corrigé :** `VsrRemote.refreshGcs` ignore un refresh arrivé moins de 10 ticks après le précédent (map `LAST_REFRESH`, vidée au logout).

## 4. `openGcs` sans contrôle du bloc — Faible

`VsrRemote.java:125` : `getBlockState(pos).getValue(GcsBlock.POWERED)` lève une exception si le bloc
n'est pas une GCS. Seul appelant actuel : `GcsBlock.use` (`block/GcsBlock.java:90`), donc pas exploitable
aujourd'hui (`refreshGcs` passe par `atGcs` d'abord). Risque si un futur appelant passe une position client.

## 5. Dépendances — Info

Dépôts Maven tous en HTTPS. Les jars de `libs/` (SBW, FCP, DH, MAE…) sont référencés sans checksum ;
acceptable pour un projet solo, à garder en tête si le build passe en CI.

## Points vérifiés et sains

- `ReaperAimMessage` : valeurs finies, direction non nulle, caméra ≤ 64 blocs du drone, pilote vérifié.
- `VsrMarkMessage` : drone piloté, item en main secondaire, coordonnées finies, ≤ 600 blocs du drone, pas de chargement de chunk.
- `GcsSelectMessage` : `atGcs` (≤ 6 blocs, chunk chargé, bloc GCS alimenté) + `canFlyFromGcs` (portée, pilote libre, équipe).
- `VbmrDecoyMessage` : vérifie le véhicule monté et l'index du siège.
- `DroneSelectMessage` : l'ID client est stocké tel quel, mais revalidé à chaque usage (`loiterVehicleOf`).
- `SbwPilotMessagesMixin` / `LoiterMessagesMixin` : redirigent vers le drone uniquement si le lien GCS est revalidé à chaque tick.
- `GcsLink` revalidé chaque tick (vivant, pas épave, à la GCS, contrôleur = joueur) ; maps nettoyées au logout.
- Chunk ticket opérateur : rayon 3, durée 60 ticks, renouvelé seulement pendant le pilotage.
- Paquets serveur → client : `DistExecutor` côté client, aucune action sensible.
- Aucun `Runtime.exec`, `ObjectInputStream`, I/O fichier, réflexion pilotée par le réseau (seul `Class.forName` fixe dans `VoxyFar`).
