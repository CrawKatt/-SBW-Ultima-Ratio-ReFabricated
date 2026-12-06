# Comment peindre les textures de [SBW] Ultima Ratio

Guide pour les personnes et les IA qui dessinent les textures des véhicules d'Ultima Ratio (addon de Superb Warfare 0.8.9.2, Minecraft 1.20.1 / Forge).
Adapté du guide de textures d'AshVehicles : on garde son **style** (panneaux en pixel art), mais les **règles techniques** sont celles de SBW.
Les palettes ont été mesurées le 2026-12-04 sur les textures du mod (`tools/texture_stats.py`).

- Chapitres 1 à 3 : **ce que le jeu lit**. Les enfreindre casse l'affichage
- Chapitre 4 : **le style et les palettes françaises**
- Chapitres 5 à 7 : **procédure, erreurs courantes, validation**

---

## 0. À respecter avant tout (résumé)

1. Un véhicule = **un geo.json + un PNG séparé** (format Bedrock, pas de `.bbmodel` intégré comme chez AshVehicles)
2. Les **poly_mesh** sont rendus en cutout : alpha **0 ou 255 uniquement**. Seuls les **cubes** acceptent un alpha intermédiaire (verre)
3. Style **panneaux en pixel art** : une couleur par zone, lignes de 1 px qui suivent la structure, symétrie gauche-droite. Pas de dégradés réalistes ni de salissures
4. Les couleurs de fond sont **les teintes réelles de l'armée française** (chapitre 4) : Brun Terre de France, camouflage Centre-Europe OTAN, gris marine
5. Textes et insignes en **police pixel**, sans bord flou, **jamais en miroir**
6. La texture est une carte UV éparse : **une image générée par IA ou une photo ne s'aligne pas**. Référence seulement
7. Ne jamais modifier une texture ou un modèle de SBW d'origine : tout se passe dans `-SBW-Ultima-Ratio`

---

## 1. Où se trouvent les textures

| Cible | Emplacement | Remarques |
|---|---|---|
| Texture de véhicule | `src/main/resources/assets/ultimaratio/textures/bedrock/vehicle/<id>.png` | Une seule image par modèle |
| Variantes de peinture | `…/textures/bedrock/vehicle/<id>_<variante>.png` | Ex. `renault_logan_red.png`, `tigre_luftwaffe.png`. Déclarées par les `vehicle_skins` de SBW. **Mêmes UV** que la texture de base : on ne fait que repeindre |
| Modèle | `…/models/bedrock/vehicle/<id>.geo.json` | `texture_width` / `texture_height` dans `description` |
| Icône de conteneur | `…/textures/vehicle_icon/container/<id>.png` | |
| Icône de véhicule | `…/textures/vehicle_icon/<id>_icon.png` | |
| Source Blockbench | `Downloads/<id>.geo.json` + script `tools/<id>_geo.py` | Voir CLAUDE.md : le geo du mod est toujours **généré** par le script, jamais copié tel quel |

---

## 2. Règles lues par le jeu

### 2.1 Rendu (SBW `GeoVehicleRenderer`)

- **Cubes** : `RenderType.entityTranslucent`. L'alpha intermédiaire est rendu, et les faces sont visibles de dos (pas d'élimination des faces arrière)
- **poly_mesh** : `BedrockModelRenderTypes.polyMeshCutout`. Alpha éliminé par seuil : **0 ou 255 uniquement**
- Le translucide n'est pas trié par face : deux vitres semi-transparentes l'une derrière l'autre peuvent s'afficher dans le désordre. **Réserver l'alpha intermédiaire au verre**, une seule couche si possible. Tout le reste est à 255
- Faces visibles de dos : la face intérieure d'une coque vue à travers une vitre montre le motif extérieur. La peindre de la couleur de l'habitacle (4.7)

Mesures actuelles : le Tigre a des vitres à alpha 31 (teinte `#7B6394`), la verrière du Rafale est à alpha 74 à 152 (`#3B3E45`), les vitres du VBMR sont opaques (vert pâle `#92B7A5`).

### 2.2 Taille de l'image et unités UV

- Les UV comptent en unités de `texture_width` / `texture_height` du geo. **L'image peut être un multiple entier** de ces dimensions (Rafale : geo 1157×1285, image 2314×2570, soit 2 px par unité UV)
- Rester sur un **multiple entier**. Un rapport bâtard décale les limites de pixels
- Puissances de 2 recommandées (512, 1024, 2048) ; des tailles quelconques fonctionnent (SAMP/T : 516×1542) mais compliquent les mipmaps
- Ordres de grandeur : petits objets 128 à 256 ; véhicules terrestres et hélicoptères 512 ; gros véhicules et avions 1024 à 2048

### 2.3 UV des cubes (format Bedrock)

- **UV par face** : `"uv": {"north": {"uv": [u, v], "uv_size": [w, h]}, …}`. C'est le format à utiliser pour tout nouveau modèle
- **Box UV** : `"uv": [u, v]` (un seul point de départ, les 6 faces se déplient autour). Plusieurs modèles en contiennent encore (VBMR 76 cubes, SAMP/T 36). Pour peindre par script, convertir d'abord en UV par face dans Blockbench
- Un `uv_size` négatif retourne la face (Blockbench exporte souvent `up`/`down` en `[-w, -h]`). En tenir compte avant d'écrire du texte dessus
- Repère Bedrock : **l'avant du véhicule vers −z (nord)**, le haut vers +y. Le signe de x est inversé par rapport au bbmodel : **déterminer le côté gauche/droit par le rendu, pas par le nom du bone**

### 2.4 UV des poly_mesh

- Chaque sommet porte son propre UV (`mesh.uvs`, indexé par le 3ᵉ terme de chaque sommet de `polys`). Il n'y a pas de rectangle par face : on peint **triangle par triangle**, en interpolant la position monde dans le triangle
- Les normales sont réécrites par `tools/<id>_geo.py` (normale plate par face, voir CLAUDE.md). La texture n'y est pour rien si le shading est faux
- Le bone `hitbox` a des UV de taille nulle : ne pas lui attribuer de pixels

### 2.5 Résolution

- Revêtement : **1 unité du modèle = 1 pixel** (1 px ≈ 6 cm sur un véhicule à l'échelle 1)
- Habitacle visible (cockpit, poste de conduite) : 2 px par unité si la place le permet
- Le verre : 1 à 2 px par unité, suffisant puisqu'il est presque uni

---

## 3. Ce qu'il ne faut pas faire

- Ombrages réalistes, dégradés, salissures, variations de teinte d'un panneau à l'autre (« bruit »)
- Alpha intermédiaire hors du verre, ou n'importe où sur un poly_mesh
- Coller une photo ou une image d'IA sur la feuille
- Joints décalés à chaque ligne, découpage en grille aléatoire
- Plusieurs lignes parallèles sur un bord oblique (crénelage)
- Texte flou ou en miroir
- Peindre le pourtour de chaque vitre (effet de cage)
- Laisser deux cubes superposés sur la même face (Z-fighting)
- Repeindre une variante en changeant les UV : elle doit rester interchangeable avec la texture de base

---

## 4. Style graphique

### 4.1 Principe

À la résolution de Minecraft, un détail **défini au pixel près** (lignes de panneaux, trappes, pochoirs) se lit mieux qu'un ombrage lisse.
Références internes : **VBMR-L** (Brun Terre de France), **Tigre** et **SAMP/T NG** (camouflage OTAN), **Rafale C** (gris marine).

### 4.2 Les références UR en chiffres (2026-12-04, pixels opaques)

| Modèle | Feuille | Couleurs | 8 principales | 32 principales | Changements entre voisins | Écart moyen |
|---|---|---|---|---|---|---|
| VBMR-L | 512 | 444 | 75.6 % | 89.2 % | 15.9 % | 80 |
| VBMR-L MEPAC | 512×640 | 616 | 62.5 % | 82.3 % | 18.3 % | 75 |
| Tigre | 512 | 273 | 57.6 % | 84.1 % | 6.7 % | 66 |
| SAMP/T NG | 516×1542 | 776 | 51.8 % | 71.7 % | 17.7 % | 21 |
| Rafale C | 2314×2570 | 770 | 65.8 % | 81.5 % | 4.9 % | 72 |

Pour comparaison, les appareils validés d'AshVehicles atteignent 92 à 100 % sur les 32 principales. Les textures UR sont plus dispersées
(nuances voisines du fond : `#6D605A`, `#6E615B`, `#70625C`… sur le VBMR). **Objectif pour un nouveau véhicule : au moins 85 % sur les 32 principales**,
en regroupant ces nuances voisines en une seule teinte de fond, une teinte sombre et une teinte claire.

### 4.3 Brun Terre de France (VBMR-L, véhicules terrestres actuels)

Teinte unie de l'Armée de Terre depuis 2018 (Griffon, Jaguar, Serval). Mesures sur `vbmr.png` :

| Rôle | Couleur |
|---|---|
| Fond | `#7C6D66` |
| Fond ombré (dessous, panneaux en retrait) | `#6E615B` |
| Lignes de panneaux, joints | `#5C524E` |
| Bords clairs, arêtes | `#8A7B73` |
| Caoutchouc, pneus, parties noires | `#2C2C2C` / `#2A2A2A` |
| Métal nu, outillage | `#909090` |
| Vitres (opaques) | `#92B7A5`, reflet `#B2CCBF`, bord `#819D90` |
| Feux, catadioptres | orange `#FFB562`, rouge `#C8202A` |

Véhicules terrestres : **lignes à faible contraste**. Ligne sombre ×0.80 du fond, arête claire ×1.10. Pas de rivets.

### 4.4 Camouflage Centre-Europe OTAN (Tigre, SAMP/T NG)

Trois tons en grandes taches à bords en escalier (pas de 2 à 3 pixels). Mesures sur `tigre.png` :

| Rôle | Couleur |
|---|---|
| Vert (dominant, ~60 %) | `#505E47` |
| Vert sombre (ombre du vert) | `#3A4433` |
| Brun (~25 %) | `#584A42` |
| Brun sombre | `#423731` |
| Noir (~15 %, taches fines) | `#323136` |
| Noir sombre | `#252427` |
| Pièces mécaniques, rotor, pneus | `#1F1F1F` |
| Marquages clairs | `#8F8F8F` |

- Les taches traversent les limites de panneaux et **se raccordent d'une face à l'autre** : on les calcule à partir des **coordonnées monde**, jamais face par face (sinon chaque face a sa propre tache)
- Hachage déterministe des coordonnées monde (cellules de 8 à 12 unités, |x| pour la symétrie ou x signé si l'on veut un camouflage asymétrique réaliste)
- **SAMP/T NG** : le véhicule est surtout en vert uni `#565C51` (ombres `#454842`, `#40443C`, arêtes `#646B5F`), caoutchouc et équipements `#252525` / `#171717`. Le camouflage trois tons n'y est que sur une partie du véhicule
- Une ligne sombre se fait dans **la teinte de la tache** (vert → vert sombre, brun → brun sombre), pas dans un gris commun

### 4.5 Gris marine (Rafale C)

Gris bleuté uni de l'Armée de l'Air et de l'Espace et de la Marine. Mesures sur `rafale_c.png` :

| Rôle | Couleur |
|---|---|
| Fond | `#95A9B5` |
| Ligne de panneau | `#7B8B95` |
| Ombre de panneau, trappes | `#8FA2AD` |
| Bande claire des bords de la forme en plan | `#A5B5C0` |
| Détails sombres, découpes de gouvernes | `#5D6A72` |
| Marquages basse visibilité | `#687886` / `#42515E` |
| Radôme, pochoirs clairs | `#D7D5D3` |
| Entrées d'air, tuyères | `#363636` / `#181919` |
| Verrière | `#3B3E45` alpha 74 (cubes uniquement), reflet `#ECF8FD` |

Le reste du style avion d'AshVehicles s'applique tel quel :
- Bande claire de 1 px sur les bords de la forme en plan, **une seule** ligne sombre à 3 px vers l'intérieur
- Fuselage : quelques lignes longitudinales, séparations transversales à des stations fixes (2 px : sombre + clair)
- Gouvernes cernées selon leur forme. Rivets en pointillés espacés de 3 px, à 2 px des lignes
- Contraste des lignes plus fort que sur les véhicules terrestres (écart RVB 70 à 150)

### 4.6 Insignes et textes français

| Élément | Couleurs |
|---|---|
| Cocarde (avions) | bleu `#1F3F86`, blanc `#F2F2EE`, rouge `#C8202A` ; basse visibilité : `#687886` / `#42515E` |
| Drapeau, plaques tricolores | mêmes bleu, blanc, rouge |
| Immatriculation armée de terre (`6 xxxx xxx`) | noir `#1E1E1E` sur fond, ou blanc cassé `#D7D5D3` |
| Pochoirs (« DANGER », sièges éjectables, remorquage) | rouge `#C8202A`, jaune `#E3C12C`, noir |

- Police pixel 3×5 (1 colonne entre les lettres), échelle 2 pour les grands numéros, contour de 1 px
- **Jamais en miroir** : direction droite du texte r = u × n (u = haut du texte, n = normale extérieure)
  - Flanc droit du véhicule et flanc gauche : r est opposé. **Ne pas retourner l'image d'un côté**, recalculer r
- Uniquement sur des faces plates non tournées. Sur une face d'un cube tourné, incliner le texte du même angle ou déplacer l'insigne
- Vérifier le sens sur la face (`uv_size` négatif = face retournée)

### 4.7 Habitacle, verre et divers

| Pièce | Couleur |
|---|---|
| Habitacle avion / hélicoptère | gris foncé `#404040`, bords `#545454` |
| Siège | `#4B5342` (olive) ou `#323136` |
| Écrans MFD | fond `#080B2D`, symboles verts `#5DB230` ou cyan `#3FB7C9` |
| Intérieur de véhicule terrestre | fond de la caisse assombri ×0.80, ou vert sauge `#8F8C7D` |
| Pneus | `#2C2C2C`, rainures ×0.75 tous les 2 px |
| Jantes | fond du véhicule (terrestres) ou `#909090` |
| Tuyères, échappements | `#363636` / `#181919` |
| Armement (missiles) | corps `#DCDCD4` ou fond du véhicule, autodirecteur `#3A4A55` |

- Montants de verrière uniquement sur l'arceau, l'arrière et le rebord
- Faces intérieures de la coque vues à travers le verre : couleur de l'habitacle

---

## 5. Procédure

### 5.1 À la main (Blockbench)

1. Ouvrir `Downloads/<id>.geo.json` avec la texture
2. Convertir les cubes en **UV par face** si ce n'est pas déjà fait (`Box UV` décoché), puis « Auto UV » pour que chaque face ait son propre rectangle
3. Remplir les faces avec la couleur de fond, puis dessiner lignes, trappes et insignes à l'outil crayon, **pinceau sans anticrénelage, opacité 100 %**
4. Exporter le PNG dans `textures/bedrock/vehicle/<id>.png`, réexporter le geo dans `Downloads/` et relancer `python tools/<id>_geo.py`

### 5.2 Par script

Même méthode que le chapitre 5 du guide AshVehicles, avec les formules de Bedrock :

1. Attribuer un **matériau** à chaque cube ou triangle (`skin`, `glass`, `frame`, `interior`, `tyre`, `hub`, `missile`, `nozzle`…) à partir du nom du bone et de la position
2. Pour chaque pixel d'une face, calculer le point monde (position dans la face → rotations du cube puis des bones parents, de l'intérieur vers l'extérieur, chacune autour de son `pivot`)
3. Couleur = fonction du matériau et du point monde : fond (palette du chapitre 4), taches de camouflage (hachage du point monde), lignes de panneaux (distance au contour de la forme vue de dessus ou de côté), insignes projetés
4. Verre : couleur et alpha uniques, le reste à 255. Zones inutilisées à 0
5. Écrire le PNG, mesurer (chapitre 7), vérifier en jeu

### 5.3 Vérification en jeu

`gradlew build` puis `runClient` (avec Kotlin for Forge et SBW 0.8.9.2). Regarder le véhicule des 4 côtés, du dessus et de l'intérieur (siège conducteur).
Gradle ne fonctionne pas pendant que le jeu tourne. Fermer le client proprement : un arrêt forcé corrompt le monde.

---

## 6. Erreurs fréquentes

| Symptôme | Cause | Correction |
|---|---|---|
| « Flou », « bruité » | Nuances voisines du fond partout | Une couleur par zone, 85 % ou plus sur les 32 principales |
| Trous dans un poly_mesh | Alpha intermédiaire sur un poly_mesh (cutout) | Alpha 0 ou 255 |
| Vitres qui disparaissent selon l'angle | Plusieurs couches de verre translucide superposées | Une couche, ou verre opaque comme le VBMR |
| Taches de camouflage coupées net à chaque arête | Camouflage calculé face par face | Calculer à partir des coordonnées monde |
| Texte en miroir | Image retournée pour l'autre flanc, ou `uv_size` négatif | Recalculer r = u × n |
| La variante de peinture est décalée | UV différents de la texture de base | Repeindre sur une copie de la texture de base |
| Motif de l'extérieur visible depuis l'intérieur | Faces visibles de dos | Peindre la face intérieure de la couleur de l'habitacle |
| Shading faux sur une pièce | Normales du poly_mesh | Relancer `tools/<id>_geo.py`, ce n'est pas la texture |
| Scintillement | Cubes superposés sur la même face | Supprimer le cube en trop |

---

## 7. Critères de validation

- [ ] Alpha 0 ou 255 partout sauf le verre des cubes ; aucun alpha intermédiaire sur un poly_mesh
- [ ] Au moins 85 % des pixels opaques dans les 32 couleurs principales
- [ ] 5 à 20 % de changements entre voisins (avions vers le bas, terrestres vers le haut)
- [ ] Palette conforme au chapitre 4 pour la peinture choisie
- [ ] Découpage symétrique qui suit la forme du véhicule
- [ ] Insignes et textes lisibles, sans miroir, des deux côtés
- [ ] Les variantes gardent les UV de la texture de base
- [ ] Vérifié en jeu des 4 côtés, du dessus et de l'intérieur

Mesure :

```
python tools/texture_stats.py src/main/resources/assets/ultimaratio/textures/bedrock/vehicle/<id>.png
```

---

## 8. Références

- Rendu : `_sbw_extract/decompiled/com/atsuishio/superbwarfare/client/renderer/entity/GeoVehicleRenderer.java` (cubes en `entityTranslucent`, poly_mesh en `polyMeshCutout`)
- Textures de référence : `vbmr.png`, `tigre.png`, `samp_t_ng.png`, `rafale_c.png`
- Import de modèle et normales : `CLAUDE.md`, `tools/*_geo.py`
- Guide d'origine : guide de textures d'AshVehicles (1.21.1, `.bbmodel`), dont ce document reprend le style
