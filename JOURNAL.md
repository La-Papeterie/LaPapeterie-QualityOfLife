# Journal des modifications - Quality of Life

Entrées les plus récentes en haut. Avant la fusion : voir le `JOURNAL.md` de chaque module.

## 29/12/2026 - Version 2.33.0 (Yahiito, avec Claude) : clés, livraison, logement connecté, caméras, tableau de bord

- **Multimédia 1.25.0, Véhicules 1.16.0, Mobilier 1.6.0, Electricity 1.6.1.** Joueurs ET serveur, en même temps.
- **Essai en jeu avant publication** : 12 minutes en solo dans le monde « Test » (51 véhicules), sans plantage ; immatriculation et clés délivrées à la préfecture, téléphone et GPS ouverts. Tout le reste de la liste ci-dessous n'a pas encore été essayé en jeu, ni à plusieurs.

### Logement connecté, caméras, tableau de bord, éboueurs

- **Joueurs ET serveur** : nouvel objet (télécommande) et nouveaux paquets. MalisisDoors n'est pas modifié, la 1.4.3 convient.
- **Pas essayé en jeu.** Vérifié : compilation, tests des calculs (factures, tournées, quêtes, lumière) et aperçus hors jeu du tableau de bord et de la page Factures. Les nouvelles applis du téléphone, la télécommande en main et les sous-titres n'ont jamais été vus à l'écran.
- **Plan 3D des enceintes** (cinéma et boîte de nuit) : la pièce avec ses blocs, pour choisir la salle et la hauteur.
- **Caméras** (`cinematv/vue/Vues`, `client/vue`) : le serveur relève les blocs et les personnes devant la caméra, le joueur dessine l'image. D'où des caméras visibles loin de tout, mais des véhicules et meubles animés en simples volumes.
- **Ordinateur** : session gardée par joueur et par ordinateur, en mémoire chez le joueur.
- **Tableau de bord** (`server/ServerTableau`) et **signalement de bug** (`server/ServerBugs`) : droits vérifiés à chaque demande par le serveur (permission 2).
- **Télécommandes** (`portes/`) : l'objet porte un code, le serveur garde les codes dans `eco.portes`. Touche **L** : C est le klaxon d'Immersive Vehicles.
- **Conso** (`immo/Conso`, `Releve`) : un compteur appartient au logement où il est posé, ou qui est à 2 blocs.
- **Factures** (`immo/Factures`, `eco.factures`) : **la consommation d'avant la mise à jour n'est pas facturée**. Payer ne rouvre que les compteurs coupés par la facture, jamais ceux que la compagnie a coupés elle-même.
- **Sonnette** (`immo/Sonnettes`) : rangée dans le logement ; les sonnettes déjà posées s'ajoutent quand un habitant appuie dessus.
- **Éboueurs** (`server/Dechets`, `Tournee`) : la paie est de l'argent créé, comme les salaires de la ville. Une poubelle déjà posée s'inscrit quand sa zone est chargée.
- **Noir complet** (`noir/Portes`) : trappes et portes de garage fermées arrêtent le jour, sauf celles en verre. **Celles déjà fermées gardent leur ancienne lumière** : les ouvrir et les refermer une fois.
- **Urgences** : appels gardés dans `eco.urgences`, avec leur âge.
- **Quêtes** : prochaine consigne du GPS sur la carte, alerte aux administrateurs si un lieu manque.
- **Cinématique** : à revoir à la borne, avec sous-titres. Le texte des chapitres métier, logement, urgences, police et colonie vient d'une transcription automatique : à corriger s'il diffère de la voix.
- **Ne pas renommer** : les clés `eco.*` ci-dessus, `eco.tableau`, `eco.bugs` et `eco.dechets`, dans `multimedia.dat`.

### Carburants, clés, GPS, livraison, pistolet, carnet, stations

- **Plantage corrigé** : le jeu avec Sodium plantait devant un colombage (Domum Ornamentum) ; l'étagère de MineColonies a le même défaut. Correctif `TexturesHorsRenduMixin`, présent dans les deux classes ; le monde qui plantait en 40 secondes a tenu 12 minutes.
- **Moins de calcul** : une roue de véhicule ne compare plus sa position à toutes les pièces du monde (`Voisins`). Monde « Test », 51 véhicules, serveur local : 20,5 → 13,0 ms par tick sans joueur connecté, positions finales identiques, voiture posée sur une autre comprise. Côté affichage : compteurs des tableaux de bord dessinés hors du fil d'affichage et plus redessinés quand rien ne bouge, véhicules hors champ écartés avant tout calcul (gain non mesuré).
- Télécommande de porte : touche L au lieu de C, qui est le klaxon d'Immersive Vehicles.

- **Joueurs ET serveur.** Nouveaux objets (clés) et nouveaux paquets : les deux côtés doivent avoir la même version.
- **Carburant par véhicule** (`carburant/Regle`, `Carburant`, `CarburantMtsMixin`) : le moteur monté décide, sportives au SP98 seul, conversion E85 à la station (800 €, retour 300 €). Variable MTS `carburant_e85`, à ne pas renommer.
- **Compteur sur le tableau de bord**, au choix avec la clé ou le tournevis de MTS. Variable `compteur_style` : numéro dans `CompteurChoix.STYLES`, en ajouter à la fin seulement. Emblèmes dessinés pour les marques ; Ferrari, Lamborghini, Maserati et McLaren ont maintenant chacune leur compteur.
- **Clés** (`service/Cles`, `item/CleItem`, modèles faits par `tools/modeles/cles.py`) : à la préfecture pour le titulaire, la première est gratuite, y compris pour les véhicules déjà immatriculés ; doubles 80 € (3 au plus), clé perdue 120 €. Une cession ou une clé perdue annule les anciennes. Portée 30 blocs.
- **GPS** : mes véhicules sur la carte du téléphone et de CarPlay, avec leur dernière position, gardée dans les données d'immatriculation.
- **Faire livrer** (appli « Voiture », `Livraison`, `livraison/Transfert`, `livraison/Places`) : 150 € et 60 s, débités seulement si le véhicule arrive. Réglages `livraison.prix`, `delaiSecondes`, `distanceRoute`. Le véhicule est retiré puis recréé à partir de sa sauvegarde ; en cas d'erreur il revient à sa place.
- **Pistolet de la pompe** (`client/render/PistoletRendu`, `mts/Trappe`, étapes dans `PompeBlockEntity` et `PumpService.branche`) : en main, branché, rapporté. Rien ne coule avant le branchement ; sans branchement en 60 s (`station.attentePistolet`), départ ou mort du joueur, ou arrêt du serveur, l'argent d'avance est rendu. Les packs ne disent pas où est la trappe : elle est mise au-dessus de la roue arrière, du côté de la pompe.
- **Carnet d'entretien et rappels** (`services/Carnet`, `Rappels`) : rangé dans la fiche de la plaque (`carnet`, `total`, `rappel_*`). L'historique commence avec cette version.
- **Stations au GPS** (`station/StationsGps`, `services/Stations`) : fichier `data/lapapeterie_stations_gps.dat`, un point par totem, à sa position et avec ses prix, pas l'adresse MineBusiness. **Un totem déjà posé s'inscrit la première fois que sa zone est chargée** : passer une fois devant chacun.
- **À savoir** : au chargement d'un véhicule, MTS annule un carburant que son moteur n'accepte pas (par exemple de l'essence mise dans une électrique avant cette version). Ce n'est pas la livraison.
- Vérifié sur un serveur local sans joueur réel, avec 51 véhicules : chacun déplacé avec carburant (E85 compris), dégâts, verrou et coffres identiques ; refus sans argent ou occupé ; livraison d'un véhicule jamais chargé depuis le démarrage ; erreur provoquée à l'arrivée (remis à sa place, remboursé) ; arrêt brutal du serveur puis redémarrage, 51 véhicules, aucun doublon ; clés, clignotants, clé perdue, cession ; arrivée au bord droit d'une rue du GPS ; 51 cartes grises au format 2.32.0 relues sans perte (livraison refusée tant que le véhicule n'a pas été revu une fois).
- Vérifié de la même façon : pistolet pris, porté, branché, 10 L au prix juste, rapporté ; argent intact au centime près si le délai passe, si on arrête, si le véhicule bouge, si le joueur meurt ou si le serveur s'arrête pistolet en main ; point de branchement plausible sur les 51 véhicules ; totems inscrits, retirés, gardés au redémarrage sans charger leur zone ; proposition en réserve envoyée une fois, puis de nouveau après un plein ; carnet et rappels.
- **Pas essayé en jeu** : l'aspect des clés et des compteurs, l'écran de choix du compteur, les repères sur les cartes, les boutons des applis, un véhicule livré vu par un joueur. La conversion E85 et son paiement à la station, et le SP98 imposé à la pompe. Paiement par carte à la préfecture non essayé (seul le refus sans carte l'est). Le pistolet et son tuyau (main, première et troisième personne, branchement, camions et motos), le plein payé par carte, la carte CarPlay « En réserve », les pages Carnet et Stations.

## 29/12/2026 - Version 2.32.0 (Yahiito, avec Claude) : ordinateur de bord

- **Véhicules 1.15.0. Joueurs ET serveur** : le serveur fait les calculs et envoie un nouveau paquet (`bord`).
- **Ordinateur de bord** (`vehicules/.../bord`) : consommation instantanée et moyenne, autonomie, distance et durée du trajet, kWh pour les électriques. Bandeau au-dessus du compteur des voitures, et page « Voiture » de CarPlay pour tous les véhicules qui ont un écran.
- **Touche I** : court, montrer ou cacher ; long, remise à zéro (conducteur seulement, vérifié par le serveur). Pas « Page précédente » : MTS (zoom) et JEI s'en servent.
- **Sauvegarde** : variables MTS `bord_*` du véhicule. Ne pas les renommer, les trajets en dépendent.
- Les moteurs des packs consomment beaucoup : 60 à 100 L/100 km estimés à 90 km/h pour une RS3. Les chiffres sont ceux du réservoir ; `fuelUsageFactor` (`config/mtsconfig.json`) règle la consommation de tous les véhicules, non modifié ici.
- Les tests du module Véhicules (`vehicules/src/test`) tournent maintenant à la compilation.
- Vérifié : compilation, tests des calculs, aperçu du bandeau hors jeu. Accord de Yahiito, mais **pas essayé en jeu** : aucun lancement de l'instance de test depuis le 22/12, donc les compteurs des 2.30.0 et 2.31.0 non plus. À regarder en premier : la page « Voiture » de CarPlay, jamais vue à l'écran.

## 29/12/2026 - Version 2.31.0 (Yahiito, avec Claude) : compteurs par marque

- **Véhicules 1.14.0. Joueurs seulement** : rien ne change côté serveur.
- **Six compteurs numériques** (`client/CompteurStyles`) : Audi, BMW, Mercedes, Porsche, Tesla et supersport (Ferrari, Lamborghini, McLaren, Maserati). Dispositions inspirées des vrais, sans logo ni nom.
- **Véhicule → compteur** : `assets/lapapeterie_vehicules/compteurs.json` (43 véhicules) ; les autres ont le compteur par défaut. Un nouveau véhicule de pack est à y ajouter à la main.
- Un compteur est un `CompteurArt.Modele` : un fond, une couche allumée que les barres découvrent, la partie écrite, une aiguille.
- Vérifié : compilation, tests, aperçus hors jeu ; jar d'essai validé par Yahiito.

## 29/12/2026 - Version 2.30.0 (Yahiito, avec Claude) : compteur des voitures

- **Véhicules 1.13.0. Joueurs seulement** : rien ne change côté serveur, une 2.29.2 convient au serveur.
- **Compteur** (`vehicules/.../client/Compteur`, dessin dans `CompteurArt`, sans classe de Minecraft) : à la place du HUD de MTS au volant d'une voiture (`Garage.voiture`), caché par `CompteurMtsMixin`. Ni MTS ni les packs ne sont modifiés ; les compteurs du tableau de bord 3D restent.
- Le régulateur et le limiteur y sont montrés ; `SpeedHud` ne sert plus qu'aux autres véhicules.
- `MessageCompteurMixin` : les messages au-dessus de la barre d'objets passent au-dessus du compteur.
- Première des sept étapes véhicules demandées par Yahiito (ensuite : compteurs par marque, ordinateur de bord, carburants, clés, GPS, livraison).
- Vérifié : compilation, tests, aperçu hors jeu ; jar d'essai validé par Yahiito.

## 26/12/2026 - Version 2.29.2 (Bready, avec Claude) : le personnage d'abord, la cinématique ensuite

- **PersoManager 1.17.5, Mobilier 1.5.5.** Arrivée d'un nouveau joueur : l'éditeur de personnage, puis la cinématique dès que le serveur a accepté le personnage, où que soit le joueur. Même chose pour un personnage recréé après une remise à zéro.
- `ClientHandlers.tick` tient l'ordre chez le joueur ; `PersoClientApi.apresCreation` : ce qu'un autre module joue ensuite. La borne d'accueil attend `PersoClientApi.arrive()` et ne rejoue pas la cinématique lancée ainsi.
- Si un autre écran a remplacé l'éditeur (mort, pack de ressources), il se rouvre tant que le personnage n'est pas créé.
- Vérifié : compilation et tests. **Pas essayé en jeu.**

## 26/12/2026 - Version 2.29.1 (Bready, avec Claude) : titre et affiche des films d'Internet sur les panneaux de salle

- **Multimédia 1.24.1.** Une page web projetée au cinéma (YouTube, navigateur) peut recevoir un titre et une affiche, montrés par les panneaux de la salle à la place de « Projection en direct ». Le programme de toutes les salles montre le titre.
- Réglable dans la régie, sous la page ouverte, ou en cliquant sur un panneau de salle. Gardé par la salle (`CinemaRoom.webName`, `webImage`), effacé quand la page est fermée. Demandes `webname` et `webimage` : mêmes droits que la régie.
- `SignArt.poster` : place de l'affiche ; aperçus hors du jeu avec `SignArtTest` et la variable `APERCU`.
- Serveur et joueurs en même temps. **Pas essayé en jeu.**

## 26/12/2026 - Version 2.29.0 (Bready, avec Claude) : réseaux d'électricité et d'eau, ordinateur refait, maison connectée, TNT

- **Multimédia 1.24.0, Electricity 1.6.0. À installer avec Liquids+ 1.12.0.** Corrigé avant publication : `ServerBusiness.cleanType` refusait le type « eau ». Jamais essayé sur un serveur dédié ni à plusieurs.
- **Multimédia et Electricity. Serveur et joueurs en même temps** (nouveaux blocs, format des routes, paquet « reseau »). Aucun identifiant ni nom de sauvegarde changé. Nouveaux blocs : `electricity:substation`, `electricity:main_switchboard`.
- **GPS Studio** : on choisit une route toute prête et on la trace ; départ et arrivée par coordonnées. La route suit le sol (elle partait au niveau 0 quand le terrain n'était pas chargé) ; bouton pour réparer les anciennes. Ponts et tunnels sont des morceaux posés sur une route : les anciennes routes « pont » ou « tunnel » sont converties toutes seules.
- **Electricity** : poste, TGBT, compteur par logement (`Node.in` : côtés de l'arrivée ; 0 pour un ancien tableau, qui marche comme avant). Abonnement, prix du kWh, limite, relevé. Rien n'est débité automatiquement. Ligne en haute tension avant un poste (`Node.high`) ; un poste ou un TGBT disjoncte avant que ses câbles fondent.
- **Ordinateur** : Store (`PcApps`, `Store`), application « Réseau électrique » (`ReseauPc`, `Reseau`), type d'entreprise « energie ». **Les ordinateurs déjà posés n'ont plus que les applications de base** : reprendre les autres dans le Store, avec le Wi-Fi.
- **Entrée et sortie marquées** sur le poste, le TGBT et le compteur (48 kV ou 400 V, 230 V). Courant à sens unique (`Node.fed`). Les écrans montrent la puissance que le réseau peut vraiment donner (`Solver.available`).
- **Disjoncteurs** : le circuit en faute saute le premier et tout de suite ; la puissance souscrite n'est jamais dépassée. **Une installation existante dont un circuit était déjà trop chargé sautera à la mise à jour.** Chaque coupure est notée avec sa cause (`Incidents`, 60 dernières, dans la sauvegarde `electricity_grid`) et signalée aux gestionnaires devant un ordinateur (paquet « incident »).
- **Étiquettes nettes** : planche `marques.png` posée par-dessus la cuisson ; textures du poste, du TGBT et du compteur deux fois plus fines.
- **Tout l'ordinateur refait** avec le moteur lissé des menus : bureau, barre des tâches, menu Démarrer, fenêtres redimensionnables, Paramètres, Bloc-notes, Photos, Chrome, Lumi Studio, navigateur et tous les sites (`client/pc/`, `client/pc/sites/`). `Planche` : un logiciel ; `Page` : un site ; `Vitre` : l'affichage en jeu ; `Jeu` : tout ce qui touche à Minecraft. **Le navigateur du téléphone utilise les mêmes sites.** Les cartes d'identité et permis dessinés changent aussi (`Papiers`). Retiré : `Win`, `Pc`, le réglage « Police lisse » de l'ordinateur.
- Outil : `tools/apercu_pc/apercu.sh` dessine ces logiciels et ces sites hors du jeu, avec des données inventées (`faux/`).
- Livre d'électricien : une double page de plus (page 6), **muette** tant que Bready n'a pas réenregistré `narration/electricien.txt` ; les pistes suivantes sont décalées.
- Vérifié : compilation, 62 tests, aperçus hors du jeu. **Rien n'a été essayé en jeu.**
- **Câbles** (`Encastre`) : multimètre à gauche et câble à droite, on pose le câble dans un bloc déjà en place. Toutes les apparences : dalle, barrière, vitre, air, blocs de mods. Propriété `loose` ajoutée à `CableBlock`, `Cover` et `CoverData` dans sa sauvegarde.
- **Lumi, réveil** (`com.minephone.lumi.Reveil`) : « Lumi » doit ouvrir la phrase et l'écoute libre ne doit pas avoir entendu un autre mot. 0 réveil pour rien sur 380 phrases de synthèse, 72 appels entendus sur 72 (une seule voix, qui a aussi servi au réglage). À l'ancienne règle : 14 pour rien sur 140.
- **Lumi, voix** (`Voix`) : Piper reste ouvert, une phrase commence en 0,2 s au lieu de 2 s. **GPS** (`Annonces`) : distances d'annonce selon la vitesse, texte calculé au moment de parler, annonce dépassée jamais dite, arrivée qui coupe le reste.
- **Lumi, réponses** (`LumiCerveau`) : solde, mails, amendes, permis, emploi, livres de formation, sites de la ville. Autres questions : l'IA locale de MineColonies si le serveur l'a (`lumi_ask`, `lumi_answer`). « Recherche sur Internet : … » interroge Wikipédia depuis le PC du joueur, et DuckDuckGo, qui refuse souvent les programmes. **Rien de tout cela n'est encore essayé en jeu.**
- **Maison connectée** (`com.electricity.maison`, `compat/MaisonApp`) : remplace l'appli « Ambiance » (même identifiant). Groupes et horaires dans une nouvelle sauvegarde, `electricity_maison`. Les pièces déjà données aux lampes deviennent des groupes.
- **Piège à connaître** : une interface du mod ne doit jamais déclarer une méthode qui porte un nom de Minecraft (`getBlockPos`…). Ça compile, puis le jeu plante avec `AbstractMethodError`, car seul Minecraft est renommé dans le jar. Après un build : `java -cp asm.jar tools/controle/Interfaces.java build/libs/<jar>`.
- **Câbles et tuyaux** : un câble ne se pose plus dans un bloc de Liquids+ (il aurait effacé un tuyau). Liquids+ fait de même, et sait maintenant poser ses tuyaux dans un bloc : **à publier ensemble**.
- **Compteurs d'eau** (`com.electricity.eau`, `client/EauPc`) : bloc `electricity:water_meter`, enregistré seulement avec Liquids+, sauvegarde `electricity_eau`, application « Réseau d'eau », type d'entreprise « eau ».
- **Nouveaux blocs** : `electricity:roller_shutter`, `roller_shutter_part` (sans objet), `shutter_switch`, `shutter_switch_smart`, `outlet_smart`.
- **TNT** (`com.cinematv.Tnt`, `client/TntVue`, `tvos/tnt.js`) : adresses `tnt:1` à `tnt:25`. Chaînes, M6+, TF1+, France TV et RMC+ s'ouvrent dans l'espace commun du navigateur, pour une seule connexion. Les cookies sont refusés tout seuls quand la chaîne le permet ; M6+ et TF1+ laissent le choix au joueur. Son des lecteurs inclus d'un autre site : `WebBrowser.captureFrames`. Vu lire hors du jeu, sans compte : Arte, Public Sénat, BFM TV, CNews (jusqu'à une minute pour démarrer), LCI, franceinfo, T18, NOVO19, L'Équipe. Pas vu lire : les chaînes à compte (M6+, TF1+, France TV, RMC+) et CStar, qui n'ouvre que le site de Canal+.
- **Lumi** : `Lumi.module` laisse un autre module ajouter ses phrases (`MaisonLumi`, `TeleLumi`).

## 25/12/2026 - Version 2.28.0 (Bready, avec Claude) : noir complet, films 4K HDR, plan 3D du son

- **Multimédia 1.23.0, Electricity 1.5.1. Serveur et joueurs en même temps** (`ConfigureVideoScreenPacket` passe de 6 à 5 valeurs ; la lumière des portes se calcule des deux côtés). Aucun identifiant ni nom de sauvegarde changé.
- **Noir complet** (`src/main/java/.../noir/`) : une pièce fermée sans lampe est noire, avec ou sans shaders. Une porte pleine fermée arrête le jour (`Portes`, `LumierePortesMixin`). `ReglagesShaders` donne leurs valeurs de départ à Complementary, Rethinking Voxels, BSL, Bliss et Sildur ; un réglage choisi par le joueur est gardé.
- **Monde existant : ouvrir et fermer chaque porte une fois** pour que la pièce s'assombrisse. Des monstres peuvent apparaître dans une pièce noire, même le jour.
- **Plus de halo** : bloom des shaders coupé, halos des lampes et lueur des écrans retirés (réglage « Lueur autour » supprimé).
- **Écrans vidéo** (`EcranNet`) : image redessinée après les shaders et les agrandisseurs ; films HDR et 10 bits en 4K. La chute à 4 images/s pendant le téléchargement d'une grosse vidéo est corrigée ; en solo, le fichier est lu sur place.
- **Cinéma** : un film avance et les séances programmées partent sans joueur dans la salle ; heure de fin des panneaux fixée au départ. Régie, Son : plan 3D des enceintes, volume jusqu'à 300 %.
- Limites : trappes, portes de garage et portes ajourées laissent passer le jour ; le shader « La Papeterie - Réaliste » n'est pas couvert ; YouTube et les pages web au cinéma demandent toujours un gérant à côté.
- Vérifié : compilation et tests, pack complet en solo ; Bready a vu en jeu le noir complet, l'écran et un film 4K HDR. **Jamais essayé : serveur dédié, plusieurs joueurs.**

## 25/12/2026 - Version 2.27.0 (Bready, avec Claude) : quêtes d'accueil, cinq voix de plus

- **Multimédia 1.22.0, Mobilier 1.5.4. Serveur et joueurs en même temps** (paquets `quete_*` et `quetes`).
- **Quêtes d'accueil** (`quetes/`) : banque, mairie, explorer, « Fais ton choix ». Elles démarrent à la fin de la cinématique, vue ou passée, et se font dans l'ordre ; revoir la cinématique ne remet rien à zéro. `Mission` : règles sans classe de Minecraft, testées par `MissionTest`. Réglages et avancement dans `PhoneData.eco` (clé `quetes`).
- **Réglage** : GPS Studio, onglet « Quêtes », administrateurs seulement (vérifié par le serveur). **Banque et mairie n'ont pas de coordonnées au départ : tant qu'elles manquent, les joueurs restent sur la première mission.**
- Touche `ù` (apostrophe) : lancer le trajet du GPS ou valider une mission. Pas `J`, prise par MalisisDoors.
- **Livres de formation** : voix de plombier, garagiste, DJ, commerçant et policier. Il manque engins, éboueur, mairie, médecin, pompier et transport.
- Vérifié : compilation et tests hors jeu. **Rien n'a été essayé en jeu.**

## 25/12/2026 - Version 2.26.0 (Bready, avec Claude) : rayon « Métiers », livres de formation

- **Magasin.** `menu/rayons.txt` : rayon « Métiers », une allée par métier (médecin, police, pompier, garagiste, agent immobilier, mairie) et les livres de formation. Les objets déjà rangés ailleurs y sont montrés en plus.
- **Livres de formation** : policier, garagiste, pompier et mairie complétés avec les nouveautés RP. Nouveau livre : médecin (`multimedia:formation_medecin`, **donc serveur et joueurs en même temps**). Chaque double page peut être lue par une voix (`FormationScreen.parle`, bouton son). Textes à enregistrer dans `tools/formations/narration`, un paragraphe par double page ; `tools/formations/voix.py` découpe les MP3 sur les mots reconnus (vosk). Voix enregistrées : agriculteur, barman, électricien ; les onze autres manquent. Sans piste, le livre reste muet et le bouton n'apparaît pas.

## 25/12/2026 - Version 2.25.0 (Bready, avec Claude) : hygiène

- **Multimédia 1.20.0, Mobilier 1.5.3. Serveur et joueurs en même temps** (valeur `hygiene` dans le paquet `skills`).
- **`skills/Proprete`** : règles sans classe de Minecraft, testées par `PropreteTest`. **`skills/Hygiene`** : le serveur compte les jours de jeu passés connecté sans se laver (`crasse` dans `SkillData`) ; un joueur absent ne se salit pas.
- Se laver : douche et baignoire de Mobilier, et celles de Flowcraft (`mobilier/compat/Douche`). Le serveur ne connaît pas le niveau d'eau d'une cuve : une baignoire compte dès qu'elle est raccordée.
- Effets : moral, sociabilité, guérison des blessures, maladie, candidature refusée (`job_apply`). Réglable par `/stats`.
- Vérifié : compilation et tests hors jeu. **Pas essayé en jeu.**

## 24/12/2026 - Version 2.24.0 (Bready, avec Claude) : police, taxi, livraison, voiture, journal

- **Multimédia 1.19.0, PersoManager 1.17.4, Mobilier 1.5.2. Serveur et joueurs en même temps** (objets `multimedia:menottes`, `valise_diagnostic`, `kit_entretien`, paquets `justice*`, `taxi*`, `liv*`, `auto*`, `presse*`). Fin de la feuille de route RP.
- **`justice/ServerJustice`** : état du joueur dans `SkillData` (« justice »), plaintes, casiers et cellules dans `PhoneData.eco.justice`.
- **`services/`** : `ServerTaxi`, `ServerLivraison`, `ServerAuto`, `ServerJournal` ; `Tarifs` rassemble prix et durées (testé par `TarifsTest`). Taxi et dépannage passent par `ServerUrgences` (`Secours.TOUS`, `Secours.prestations`).
- Un poste d'entreprise donne accès au taxi et au dépannage, jamais au 15, au 17 ni au 18.
- **Cinématique d'accueil** : trois chapitres de plus (logement, urgences, police), 19 en tout, 175 s. `PersoClientApi.figurant` : `marche` négatif met les mains dans le dos.
- `PageApp` : base des applis à onglets ; `ServerPhone.nouvelle` ajoute une appli aux téléphones existants.
- Vérifié : compilation et tests hors jeu. **Rien n'a été essayé en jeu.**

## 24/12/2026 - Version 2.23.0 (Bready, avec Claude) : logement et agence immobilière

- **Multimédia 1.18.0, Mobilier 1.5.1. Serveur et joueurs en même temps** (bloc `multimedia:panneau_immobilier`, objet `multimedia:metre_laser`, paquets `immo*`).
- **`immo/Logements`** : tout le serveur, données dans `PhoneData.eco.immo`. `Bail` : règles d'argent et de durée, testées par `BailTest`.
- **Compatibilités** (`immo/compat`) : `Regions` (WorldGuard) et `Serrures` (MalisisDoors) ne sont chargées qu'avec leur mod ; `Colonies` passe par réflexion. **Deux jars de plus pour compiler** : `lapapeterie_malisisdoors-fabric-*` et `lapapeterie_worldguard-fabric-*`, déjà dans le pack.
- Panneau, sonnette et boîte aux lettres : le clic d'un visiteur part du client dans notre paquet, car WorldGuard le refuserait au serveur.
- La touche « Secourir » de la 2.22.0 est `G` : `J` est la touche de verrouillage de MalisisDoors.
- Vérifié : compilation et tests hors jeu. **Rien n'a été essayé en jeu.**

## 24/12/2026 - Version 2.22.0 (Bready, avec Claude) : santé et SAMU

- **Multimédia 1.17.0, Mobilier 1.5.0, PersoManager 1.17.3, Véhicules 1.12.2. Serveur et joueurs en même temps** (objets `multimedia:bandage`, `attelle`, `pommade`, `defibrillateur`, bloc `lapapeterie_mobilier:lit_hopital`, paquets `sante*`).
- **`sante/ServerSante`** : l'état (« sante » dans `SkillData`) est séparé de la posture ; la boucle recouche tout inconscient qui n'est assis nulle part, donc connexion, téléportation et descente de véhicule n'ont pas de cas à part. `Blessure` : règles sans classe de Minecraft, testées par `BlessureTest`.
- **Posture** : `SeatEntity.INCONSCIENT`, qui tombe s'il n'y a rien dessous et suit son porteur, calculé aussi chez les clients. `PlayerAnim` lève les bras du porteur.
- **Véhicules** : `MtsBridge.place` et `installe` (place passager libre la plus proche).
- `ServerUrgences.clot` ferme l'appel au 15 quand le blessé est réveillé ou décédé.
- Modèles : `tools/modeles/sante.py` et `lit_hopital` dans `mobilier/tools/blender/meubles2.py`.
- Vérifié : compilation et tests hors jeu. **Rien n'a été essayé en jeu.**

## 24/12/2026 - Version 2.21.0 (Bready, avec Claude) : appels d'urgence

- **Multimédia 1.16.0. Serveur et joueurs en même temps** (nouveaux paquets `urg*`). Premier morceau de la feuille de route RP.
- **Urgences** : `Secours` (numéros, motifs, métiers reconnus, testé par `SecoursTest`), `ServerUrgences` (alertes, en mémoire seulement), `ClientUrgences`, `UrgencesApp`. `ServerUrgences.alerte` peut servir aux autres modules.
- La planche d'icônes est pleine : une nouvelle appli a son image à part (`Icons.SEULES`).
- Vérifié : compilation et tests hors jeu. **Rien n'a été essayé en jeu.**

## 24/12/2026 - Version 2.20.0 (Bready, avec Claude) : cinématique d'accueil, livres de formation

- **Mobilier 1.4.0, Multimédia 1.15.0, PersoManager 1.17.2. Serveur et joueurs en même temps** (bloc `lapapeterie_mobilier:borne_accueil`, objets `multimedia:formation_*`, paquet de réglage).
- **Borne d'accueil** : la cinématique part quand un joueur entre dans la zone (rayon et hauteur de 1 à 64 blocs, 6 et 4 au départ). Elle ne repart que s'il sort puis revient. Espace ou Échap maintenu pour passer. Réglage au clic droit, administrateurs seulement ; incassable en survie.
- **Cinématique** (`Cinematique`) : 16 chapitres dessinés en direct, 144 s. Le choix « rester à Los Peritos ou partir à la conquête » et MineColonies y ont chacun leur chapitre. Un objet d'un mod absent n'est pas dessiné.
- Racontée par une voix ElevenLabs (« Hugo - Punchy French Creator », montage dans `tools/accueil/voix.py`) sur « Funin and Sunin » de Kevin MacLeod (CC BY 4.0 : garder la mention à la fin de la cinématique et dans le README). Changer une durée se fait dans les deux fichiers. Les deux MP3 (narration de Bready, musique) ne sont pas dans Git.
- `Decor` accepte une caméra libre ; le décor « L'établi » (catégorie Atelier) n'apparaît pas dans le catalogue. `PersoClientApi.figurant` dessine un inconnu.
- **13 livres de formation** : `FormationItem`, `FormationScreen`, un fichier texte par métier. Validés une fois à l'école (`ServerSkills.formation`, vérifié par le serveur).
- Éboueur : le mod n'a pas de collecte des déchets, le livre décrit une tournée avec les objets existants.
- Pas essayé : multijoueur.

## 24/12/2026 - Version 2.19.0 (Bready, avec Claude) : magasin « Quality », établi, liste de courses

- **Mobilier 1.3.0. Serveur et joueurs en même temps** (nouveau bloc `lapapeterie_mobilier:grand_etabli`). **Retirer JEI et `mezz_config`** des dossiers mods : le livre les remplace.
- **Magasin** (`client/menu/EcranMagasin`, `Magasin`, `Recettes`) : à la place du créatif, de l'inventaire de survie et de la table de craft. `Menus.remplace` fait l'échange ; en cas d'erreur, l'écran de Minecraft revient.
- **Rangement** : `menu/rayons.txt`, une règle par ligne, première qui convient. Contrôle hors du jeu : `tools/rayons/Verifie.java`. Les véhicules passent par `Garage`. `OngletVue` et les catégories d'`Onglet` ont disparu.
- **Établi** : la table de craft de Minecraft se pose en `grand_etabli` (`EtabliPoseMixin`) et le rend quand on le casse. Celles déjà dans les mondes restent sur un bloc, avec un modèle assorti (`assets/minecraft/meshes/index.json`), et ne cachent plus leurs voisins (`canOcclude`).
- **Fabrication** (`mobilier/.../AtelierVue`) : caméra, ingrédients, outils et bras du joueur. Seulement à l'image : l'objet est pris à la fin, par un clic normal. Outils : `tools/blender/meubles2.py`. La scène de Cinematic Interaction est coupée pour la table seulement (`SceneTableMixin`).
- `RecettesConnuesMixin` : une recette jamais débloquée se pose aussi, sauf avec la règle `doLimitedCrafting`.
- **Liste de courses** (`Courses`) : `config/lapapeterie_courses.json`, par monde ou serveur, sur l'ordinateur du joueur.
- Vérifié en solo avec tout le pack : créatif, survie, établi, huit métiers, liste, casse. Pas essayés : multijoueur, boutons −, + et ✕ de la liste dans l'inventaire d'origine, objet glissé sur plusieurs cases.

## 24/12/2026 - Version 2.18.1 (Bready, avec Claude) : repères des véhicules

- **Véhicules 1.12.1. Joueurs seulement** : rien ne change côté serveur.
- **Aide à la visée** : le cadre doré n'apparaît plus que sur le point visé. Les petits cubes posés sur tous les points à portée sont retirés (`Points.proches`, `PointsClient`).
- **Non testé** en jeu.

## 24/12/2026 - Version 2.18.0 (Bready, avec Claude) : flottaison des bateaux, flotteur réglable, ballast

- **Electricity 1.5.0. Serveur et joueurs en même temps** (nouveaux blocs `ship_floater` et `ballast_pump`). Liquids+ reste en 1.11.0.
- **Flotteurs d'Eureka** : Eureka ne les applique que si une barre Eureka est à bord. `EurekaControleMixin` les compte aussi sans barre.
- **Coque** (`electricity/.../bord`) : `Releve` lit les blocs par lots, `Coque` calcule l'air retenu (sans classe de Minecraft, testé par `CoqueTest`), `Flottaison` règle seuils, flotteurs et ballast. Tout passe par le `buoyantFactor` du navire, jamais par une force : il tient quand le jeu rame.
- Le contenu des coffres pèse 0,1 t par pile (`Releve.PILE`). Le ballast et le fret comptent comme de la place perdue : la masse de Valkyrien Skies n'est pas touchée.
- **Pompe** : suit les tuyaux de Flowcraft (`compat/PompeRaccordee`, chargée seulement avec lui). L'eau est comptée dans la pompe, `PompeRenderer` n'en dessine que la surface.
- **Écran** : cinquième touche « Flottaison », modèle `boat_display` refait.
- Une coque noyée par-dessus bord garde son air (`shortcut:` dans `Coque`).
- Vérifié : compilation, tests de calcul (équilibre, coque trouée, flotteur, ballast). **Rien n'a été essayé en jeu** : premier essai à faire, une coque en planches sans flotteur.

## 24/12/2026 - Version 2.17.0 (Bready, avec Claude) : CarPlay, radios, rétroviseurs, Clio, motos et vélos

- **Véhicules 1.12.0, Multimédia 1.14.0. Serveur et joueurs en même temps** (nouveau paquet, nouveaux véhicules).
- **CarPlay** (`multimedia/.../client/CarPlay`, `CarPlayScreen`, `Radios` ; `vehicules/.../client/CarPlayVue`) : dessiné une fois dans une image, posée ensuite sur l'écran du véhicule. Les joueurs à moins de 12 blocs en reçoivent une copie réduite par le serveur (`ServerSpeaker.ecran`).
- `SaisieCarPlayMixin` relâche les touches de conduite pendant qu'on écrit ; `ClicCarPlayMixin` donne le clic à l'écran avant MTS.
- **Écrans et glaces** : `assets/lapapeterie_vehicules/habitacles.json`, une entrée par véhicule. Un véhicule absent n'a ni l'un ni l'autre. Refaire avec `vehicules/tools/habitacles` (voir son LISEZMOI) ; les véhicules du mod y sont écrits par `tools/routiers/pack_routiers.py`.
- **Écran arrière** (Classe V : `grand` et `fond` dans `habitacles.json`, `CarPlayVue.grand`) : le clip est l'image de la page qui joue déjà le son (`client/Clip`, `web/feed.js` avec `S.any`), rien n'est ouvert en plus. `web/clip.js` remplace la version « son seul » d'un titre par son clip officiel, chez le conducteur ; les passagers reçoivent alors l'identifiant du clip. `fastVideo` doit être appelé à la création de l'onglet, sinon YouTube interdit la liaison avec le jeu.
- **Son à haute vitesse** : le serveur ne donne la place d'un autoradio que deux fois par seconde ; `ClientBt.distance` la prend sur le véhicule du client. Le moteur, lui, est corrigé dans Immersive Vehicles (`InterfaceSound.onIVFrame`) : **les deux jars vont ensemble**.
- **Catégorie « Véhicules »** (`vehicules/.../mts/Garage`, `client/OngletVue`) : marque tirée du nom technique, noms particuliers dans `Garage.NOMS`. `OngletsMtsMixin` retire les onglets des packs. `vehicules/tools/icones.py` écrit les fiches d'icône que des packs n'ont pas (cases violettes) : le relancer si un pack change.
- **Rétroviseurs** (`client/Retros`) : petit moteur de rendu à part (tronçons proches, entités, véhicules), pas un second rendu du monde. `Retros.actifs` les coupe.
- **Nouveaux véhicules** : modèles faits pour le mod d'après des photos (Wikimedia Commons), rien de téléchargé. `vehicules/tools/routiers` : `coque.py` (carrosseries), `voitures.py`, `motos.py`, puis `pack_routiers.py`. Le pack `lapapeterie_engins` garde son identifiant, seul son nom affiché change.
- **Vélos** (`client/DeuxRoues`) : l'angle du pédalier est une variable MTS (`velo_manivelle`) calculée par chaque client ; la pose vise les vraies places des pédales et du guidon (`deux_roues.json`). `ServerPermit` ne fait pas descendre les cyclistes.
- Les sons des moteurs et des portes viennent du pack `gvp` : sans lui, les véhicules marchent mais sont muets.
- Vérifié en jeu, avec Complementary : les dix véhicules (conduite, freinage, virage, ouvrants, feux de nuit), CarPlay (clic, conduite panneau ouvert, saisie, radio), vélo sans permis et moto refusée sans permis. Serveur dédié local, deux joueurs : le passager voit l'écran et entend la radio sans coupure, chacun voit l'autre pédaler. Pack complet : Clio 3 et 5, vélo de ville, images et conduite.
- Images par seconde (Complementary) : 100 avec et sans rétroviseurs ; huit Clio 5 à l'écran 105, huit Civic du pack `gvp` 79. Pack complet sans shader : 57 sans voiture, 48 avec huit Clio 4.
- Les Clio et les deux-roues ont été **refaits après ces essais** : le pack complet a tourné plus d'une heure avec eux sans plantage, mais leurs images par seconde n'ont pas été remesurées.
- **Non testé** : clip officiel mis à la place d'un titre « son seul » (essayé dans un navigateur seulement), clip vu par un passager, liste des marques de la catégorie « Véhicules », appels et messages depuis CarPlay avec de vraies cartes SIM, sons des moteurs à l'oreille, rendu avec MetalUpscaler (il a tourné sans erreur, mais ses images n'ont pas pu être capturées). Pas de rétroviseurs extérieurs sur quelques bus coréens.
- Essais : deux clients sur le même PC se partagent le navigateur caché (`~/.minephone/web`) et se coupent la musique ; donner un `-Duser.home` différent au second.

## 24/12/2026 - Version 2.16.0 (Bready, avec Claude) : jardin, arrosoir animé, bateaux électriques

- **Mobilier 1.2.0, Electricity 1.4.0. Serveur et joueurs en même temps**, avec **Liquids+ (Flowcraft) 1.11.0** : tuyau d'arrosage en 3D, pompe à pression, enrouleur.
- **Jardin** (`mobilier/`) : `Culture` (règles), `Plante` et `plantes.json` (75 plantes, écrites par `tools/plantes.py` ; l'identifiant est celui de l'objet récolté), `FleurBlock` (8 fleurs, sans entité). La terre a quatre états, rien ne meurt. Un bac ou une jardinière sans donnée `Humide` date d'avant : il garde ses anciennes plantes.
- **Arrosoir** : le serveur mène le geste (`Arrosoir.avance`), `client/ArrosoirVue` le dessine. Son eau est dans `BlockEntityTag.Litres`. L'événement passe après les protections de terrain (phase `jardin`).
- **Catalogue** : rayons Multimédia et Bricolage. `tools/articles.py` lit le coût dans les recettes : le relancer quand l'une change. Les nouveaux rayons s'ajoutent à la fin de `CATS`, l'onglet créatif compte dessus.
- **Bateaux** (`electricity/.../bord`) : moteur hors-bord, moteur à arbre, batteries marines, volant, manette, écran, console, feux, borne de quai, établi à moteurs. Valkyrien Skies, Eureka et Clockwork restent facultatifs (`electricity.eureka.mixins.json`, non requis). Mode d'emploi dans `electricity/README.md`.
- Vérifié : jardin, arrosoir et catalogue en jeu, en solo, avec le pack et des shaders ; règles sur serveur d'essai. **Non testé** : plusieurs joueurs ; pour les bateaux, la vitesse corrigée, le moteur à arbre avec Clockwork, la barre d'Eureka, l'établi, la borne, les feux, l'ancre, le cap tenu, la corne, les pages Carte et Moteurs, la remise à sec.

## 24/12/2026 - Version 2.15.0 (Bready, avec Claude) : engins de chantier, pompiers, aide à la visée des véhicules

- **Véhicules 1.11.0. Serveur et joueurs en même temps** (nouveaux blocs, objets et paquets). Le jar contient maintenant un pack Immersive Vehicles, `lapapeterie_engins` : rien à installer en plus.
- **Chantier** (`vehicules/.../chantier`) : pelleteuse, semi-remorque benne, bloc `tas_vrac`. `Engins` : tout est décidé par le serveur, le client n'envoie que ses touches (`EnginPacket`). Un bloc creusé = une unité, comptée dans des variables MTS `vrac_a`...`vrac_h`, dans l'ordre de `Vrac` : **ne jamais changer cet ordre**, ajouter à la fin.
- Creuser et verser demandent `PlayerBlockBreakEvents.BEFORE` : WorldGuard et les autres protections s'appliquent.
- **Pompiers** (`vehicules/.../pompiers`) : borne reliée aux tuyaux Flowcraft (`compat/BorneEau`), tuyau de remplissage, lance, citerne du Megatruck (32 seaux) et semi-remorque citerne (64). L'eau versée de Flowcraft n'existe que chez les joueurs : `Reseau` accepte ce qu'annonce le joueur le plus proche, avec une distance et une durée limitées.
- Le canon du Megatruck garde sa visée, mais ses tirs de fumée sont coupés dans la définition en mémoire (`Citerne.retireFumee`) : le pack d'origine n'est pas modifié.
- **Aide à la visée** (`mts/Points`, `client/PointsClient`) : marche pour tous les véhicules, à partir des actions écrites dans leurs définitions. Un nom de variable inconnu donne « Actionner » : compléter `Points.commande`.
- `Visee.devant` : texte prioritaire sur celui du bloc derrière.
- Modèles : `vehicules/tools/chantier/engins.py` (Blender) et `pack.py`. Les pivots sont aussi dans `Bras.java` et `Engins.java` : changer les deux.
- Le permis de conduire (`ServerPermit`) s'applique aussi aux engins : un joueur en survie sans permis est éjecté de la pelleteuse.
- Vérifié en jeu : solo, et serveur dédié local avec deux joueurs, sans le reste du pack. **Non testé** : pack complet, shaders, vraie zone WorldGuard, attelage de la benne à la main.

## 23/12/2026 - Version 2.14.0 (Bready, avec Claude) : Electricity dans le mod, plomberie, onglet unique, optimisation

- **Nouveau module Electricity 1.3.0** (`electricity/`, espace de noms `electricity`), repris du dépôt `LaPapeterie-Electricity`, qui ne sert plus. **Retirer l'ancien jar Electricity du dossier mods. Create devient obligatoire.** `provides` : `electricity` et `lapapeterie_mobilier` ajoutés, rien de retiré.
- Multimédia 1.13.0, PersoManager 1.17.1, Économie 1.7.1, Véhicules 1.10.1, Temps 1.0.4, Mobilier 1.1.0. **Serveur et joueurs en même temps.**
- **Onglet unique** (`Onglet`, `OngletVue`) : un module y met ses objets avec `Onglet.ajoute`, `Onglet.page` choisit la catégorie. Les onglets de Flowcraft sont retirés par `OngletsFlowcraftMixin`.
- **Aide à la visée** (`client/Visee`, `client/Actions`) : ce que fait le clic, sur les meubles, robinets, prises, lampes, interrupteurs, télés et pylônes.
- **Eau et courant** : éviers, douches et baignoires suivent Flowcraft (arrivée et évacuation), lampes et télés suivent Electricity (câbles, ampoule, prise). Pas les écrans de cinéma ni de DJ. L'étiquette « Missing power » de MrCrayfish est retirée.
- **Pylônes** : trois formes, câble tendu en cliquant l'un puis l'autre. Dessinés dans le tronçon (`PylonModel`), seuls les fils restent dans un rendu à part.
- **Mémoire** : `ClubDeviceBlock` passe de 254 000 à 45 000 états. Une propriété n'existe que sur les appareils qui s'en servent ; les anciennes valeurs en trop sont ignorées à la lecture.
- **Images** : jamais de nom finissant par `_n` ou `_s`, Iris les retire (`logo_tel_n` devenu `logo_tel_fonce`).
- Vérifié : serveur d'essai (anciens blocs relus, courant, eau), et en jeu en solo avec le pack complet et Complementary Unbound. **Non testé** : boîte de nuit avec musique et faisceaux, plusieurs joueurs.

## 23/12/2026 - Version 2.13.0 (Bready, avec Claude) : meubles, peinture, état psychologique, modèles refaits

- **Nouveau module Mobilier 1.0.0** (`mobilier/`, espace de noms `lapapeterie_mobilier`), Multimédia 1.12.0, PersoManager 1.17.0, Économie 1.7.0, Véhicules 1.10.0. **Serveur et joueurs en même temps.** Electricity 1.2.0 convient.
- **194 meubles** : données dans `mobilier/catalogue.json`, écrites par `mobilier/tools/catalogue.py`. Un rangement compte toujours des rangées de 9 cases.
- **Diegesis** (facultatif) : il n'ouvre que depuis le client et sur le bloc maître ; un clic sur le haut d'un grand meuble est rejoué dessus (`StationVue`).
- **Peinture** : sauvegarde `lapapeterie_peinture`, une couleur par face. Les faces sont recolorées à la construction du tronçon (Fabric Renderer API ; avec Sodium, il faut Indium) : ne pas reposer une couche par-dessus, elle scintille avec les shaders.
- **État psychologique** (`skills/Mental`) : le portique antivol compte comme un vol.
- **Tous les anciens modèles refaits dans Blender** : `tools/modeles` (lire son README). `Remplace` met les nouvelles formes à la place des anciennes ; **les fichiers JSON d'origine restent nécessaires** (pose en main, variantes, particules). Ne pas changer un modèle dans son JSON : changer le script Blender, cuire, puis `index.py`.
- Compilation : le jar de Diegesis du pack est copié dans `.gradle/tiers` sans son numéro de Loom.
- Vérifié : serveur d'essai (meubles, contenu, sommeil, courant, cuisson, vol), et en jeu avec le pack complet et des shaders (peinture, frigo, tiroirs, catalogue, galerie des modèles). **Non testé en jeu** : lumières et enceintes avec musique, vidéo sur les télés, machines de sport en séance, réparation des véhicules, tuyaux d'eau, plusieurs joueurs.

## 22/12/2026 - Version 2.12.0 (Bready, avec Claude) : affiches et panneaux de cinéma

- Multimédia 1.11.0. **Serveur et joueurs en même temps** : trois nouveaux blocs et un nouveau paquet (`CineSignPacket`). Electricity 1.2.0 convient.
- **Blocs** (`CineSignBlock`) : `cinema_poster`, `cinema_billboard`, `cinema_board`. Une seule entité de bloc, `cinema_sign`. Tailles, décalages et pieds en demi-blocs. Dessinés en entier par `CineSignRenderer` ; les modèles de `gen_cinema.py` ne servent qu'aux objets.
- **Images du web** (`ImageFetch`, `WebImages`) : téléchargées par chaque joueur. Une page donne son image d'aperçu (`og:image`). Adresses locales et réseaux privés refusés, 12 Mo au plus : garder ces contrôles, le lien vient d'un autre joueur.
- **WebP** : bibliothèque TwelveMonkeys 3.12.0 (BSD), incluse dans le jar. Le lecteur de jcodec est incomplet.
- **Panneau de salle** : contenu calculé par le serveur toutes les 2 s (`CinemaBook.board`), envoyé seulement s'il change ; heures mises en forme chez le joueur (`SignView`), dessin en Java2D (`SignArt`, sans classe de Minecraft : aperçus hors du jeu). « En cours » demande que la salle soit chargée.
- Réglage réservé au poseur, à ses associés d'une entreprise de cinéma et aux admins ; vérifié par le serveur.
- Vérifié hors jeu : pose, bornes, sauvegarde et séances sur un serveur d'essai, images des panneaux et des réglages. **Non testé en jeu.**

## 22/12/2026 - Version 2.11.0 (Bready, avec Claude) : chaque salle de cinéma chez elle, groupes de lumières

- Multimédia 1.10.0. **Serveur et joueurs en même temps, avec Electricity 1.2.0** (`breaks` dans les deux mods : l'un sans l'autre, le jeu ne démarre pas). Electricity reste facultatif.
- **Zone d'une salle** (`CinemaZone`) : on avance dans l'air depuis l'écran de chaque salle ; murs, vitres et portes arrêtent, l'écran le plus proche l'emporte si deux salles communiquent. Gardée trois secondes. Appeler `CinemaZone.forget()` si un écran change de salle.
- **Régie** : elle montre ce qui est relié à la salle ou posé dedans. Ce qui est libre et hors de toute salle est derrière un bouton ; ce qui est dans une autre salle n'est jamais montré (`CinemaScreen.place`).
- Une lampe posée rejoint la salle où elle est, et plus l'ordinateur le plus proche. « Relier toutes les lampes de la salle » (`detect`) corrige aussi celles rattachées à la mauvaise salle : **à faire une fois par salle déjà construite**.
- **Groupes** (`CinemaRoom.groups`, 8 au plus) : niveau, couleur et ambiance de chaque étape. Demandes `gdim`, `gadd`, `gname`, `gdel` et `lights` (plusieurs lampes à la fois) ; `setscene` porte maintenant une liste de niveaux. Anciennes sauvegardes relues.
- Vérifié hors jeu : deux salles, une cabine et un couloir sur un serveur d'essai avec Electricity (relier, corriger, groupes, sauvegarde), la page dans un navigateur. **Non testé en jeu.**

## 22/12/2026 - Version 2.10.0 (Bready, avec Claude) : cinéma à l'heure du monde, menus de la régie

- Multimédia 1.9.0. **Serveur et joueurs en même temps** : les séances changent de format.
- **Séances** (`CineTime`) : date et heure du calendrier de Temps partout (régie, Mineciné, distributeur, billets, écran d'attente), plus celles du PC. Un instant est stocké en millisecondes du calendrier : il suit une nuit passée à dormir, `/temps date set` et un serveur éteint. La lecture du film reste en temps réel.
- Une séance tombée pendant une nuit sautée démarre du début si des joueurs sont dans la salle.
- Délais au calendrier : contrôle des billets 6 h avant (18 min réelles), annulation jusqu'à 2 h avant (6 min réelles).
- **Reprise** : une séance d'avant la 2.10 est ramenée au calendrier au premier passage. Les places déjà vendues sont remboursées.
- `Cal` cherchait l'ancien calendrier de MinePhone : tickets et abonnements affichaient « Jour N ». Corrigé. Caméras, moniteurs, table DJ et accueil des télés affichent aussi l'heure du monde.
- **Régie** (`cinema/pc.html`) : les listes (film, salle, zone d'une lampe), l'heure et la couleur ne s'ouvraient pas. Le navigateur caché n'envoie que l'image de la page : une fenêtre du système n'y est jamais. Elles sont dessinées dans la page (`drop`), à la souris et au clavier.
- Vérifié hors jeu : la page dans un navigateur (listes, heure, couleur, envoi d'une séance), jar comparé à la 2.9.0. **Non testé en jeu**, à regarder : départ d'une séance à l'heure du monde, reprise des anciennes séances, billets.

## 22/12/2026 - Version 2.9.0 (Yahiito, avec Claude) : cheveux, visages et écrans du personnage

- PersoManager 1.16.0. **Serveur et joueurs en même temps** : un serveur plus ancien ne garde pas les nouveaux choix.
- **Coiffures** (`HairLayer`) : les 24 refaites, mèches taillées, cheveux longs qui suivent le buste. Noms et numéros inchangés.
- **Visages** (`FaceHD`) : tout est redessiné en formes calculées, à deux finesses. `FaceBuilder` ne peint plus que la peau et les cheveux.
- **Textures** (`SkinTinter`, `SkinTexture`) : 512 à moins de 16 blocs, 256 au-delà, avec versions réduites jusqu'à 64. Première apparition dessinée tout de suite (environ 1,8 ms), le reste sur un fil d'arrière-plan (environ 6 ms). Libérées après une minute sans être vues : ne jamais garder le `ResourceLocation` rendu par `PersoClientApi.skin`, le redemander à chaque image.
- **Nouveaux choix** : maquillage, bijoux, rouge à lèvres, second œil, couleur de barbe, âge. Enregistrés à part (tableau `style`), absents = valeurs neutres. Nouvelles formes ajoutées **à la fin** des listes : ne jamais changer l'ordre.
- `PersoApi.randomLook` garde ses anciennes bornes : les PNJ ne changent pas de visage.
- **Écrans** (`CharacterScreen`, `DressingScreen`, `Ui`) : style des menus, du HUD et des inventaires.
- Images sans lancer le jeu : `persomanager/tools/apercu_cheveux`, `apercu_visages`, `apercu_ecrans`.
- Vérifié hors jeu : images, 2 000 personnages enregistrés puis relus. **Non testé en jeu**, à regarder : passage de la version simple à la fine, shaders, casque sur les coiffures.

## 22/12/2026 - Version 2.8.0 (Bready, avec Claude) : salle IMAX, son 3D et fauteuils 4D

- Multimédia 1.8.0. **Serveur et joueurs en même temps** : nouveaux blocs, et `ConfigureVideoScreenPacket` porte maintenant les réglages d'image.
- **Écran IMAX** (`imax_screen`) : un « Screen » (même entité de bloc, `VideoScreenBlockEntity`) jusqu'à 48 blocs. Courbure et rendu (`Look`) sur l'écran, clés `Curve` et `Look` ; réglables à la régie (demande `picture`) et à l'outil de réglage. Tout « Screen » les a, neutres par défaut.
- **Image** (`VideoSurface`) : noirs, couleurs, netteté et lueur se font à la conversion de la vidéo, pas dans le monde : sans effet sur les shaders. `GlState` garde et remet l'état OpenGL ; à utiliser pour tout dessin direct.
- **Mode fluide** : deux images du film gardées, mouvements cherchés sur la carte graphique (480 points de large, 5 niveaux), une image calculée par image du jeu. Préparation étalée sur plusieurs images du jeu. Se coupe au-delà de 5 ms. Hors jeu : 39,7 dB contre 25,5 pour un simple fondu.
- `feed.js` : l'heure des images suit `mediaTime` ; celle de Chrome avance par pas de 16 ms.
- **Écrans trop sombres** : `entitySolid` ombre selon la normale (26 % en moins face au nord et au sud, 50 % à l'est et à l'ouest). Une image allumée a maintenant une normale vers le haut.
- **Son 3D** (`Atmos`, `AtmosRoom`, blocs `atmos_speaker` et `atmos_sub`) : voix, ambiance et basses séparées de la stéréo, ou vraies voies 5.1. Chaque enceinte prend sa voie selon sa place face à l'écran, puis est placée autour de la tête (retard, ombre de la tête, hauteur).
- **Films en 5.1** : seules les deux premières voies étaient capturées, donc sans la centrale (les voix). Capture à 48 kHz quelle que soit la carte son.
- La régie prévient si le son d'un film est en Dolby ou DTS : Chrome le lit muet.
- **Fauteuil 4D** (`cinema_seat_4d`, `Motion4D`) : option joueur `vibrations4D`.
- Régie : le bouton 16:9 ouvrait la page web.
- Limite : une vidéo 10 bits (HDR) repasse par l'ancienne capture.
- Vérifié hors jeu : images calculées, son par oreille, réglages de la régie, blocs sur un serveur sans fenêtre. **Non testé en jeu.**

## 22/12/2026 - Version 2.7.1 (Bready, avec Claude) : inventaire créatif d'origine

- Multimédia 1.7.1. Côté joueur seulement : un serveur en 2.7.0 convient.
- **Créatif** : `CreativeSkin` et `CreativeScreenMixin` reviennent à la 2.6.1 (disposition de Minecraft, seul le dessin change). Demandé par Bready : ne plus déplacer les onglets, les pages ni les cases. La survie garde ses trois cartes.
- **Trinkets** : cases toujours visibles et fenêtres coupées en survie seulement. En créatif, fenêtre au survol, peinte par `TrinketWindowMixin`. La survie déplace les cases d'origine : `TrinketHome` les remet en place avant d'ouvrir un onglet créatif.
- **Non testé en jeu.**

## 22/12/2026 - Version 2.7.0 (Bready, avec Claude) : s'asseoir, toilettes, inventaires, JEI

- Multimédia 1.7.0, PersoManager 1.15.0. **Serveur et joueurs en même temps** : nouveau son (`multimedia:toilet.fart`), nouveau paquet (`multimedia:sit`), et deux données de plus sur le siège (`SeatEntity`).
- **Retirer Sitting Plus** du serveur et de tous les joueurs : `Sit` et `SeatEntity` le remplacent (touche X). Le jar est retiré du modpack.
- **S'asseoir** : poses dans `persomanager/client/Sitting`. Au sol, le siège reste tant qu'un bloc touche l'emprise du joueur. `Morph.hip` et `sole` suivent maintenant une jambe tournée sur le côté.
- **Toilettes** (`DecorBlock` et `ToiletBlock`) : `Sit.toilet`, on s'assoit toujours, X fait péter.
- **Marche et tapis** : `PlayerAnim` fait les deux ; `GymAnim.tread` ne donne plus que la phase et l'allure. `PlayerAnim.apply` remet à zéro les valeurs du modèle que Minecraft n'efface pas (il sert à tous les joueurs).
- **HUD** : jauges rondes en survie, rien à gauche en créatif (`SkillHud.height()` y vaut 0).
- **Inventaires** : les cases sont déplacées à l'écran seulement (`InventorySkin.layout`, `CreativeSkin.layout`), à chaque image. Places à ne pas bouger : liste créative à (9, 18) au pas de 18 (bandeaux MTR France), gauche du créatif libre (filtres Immersive Vehicles et meubles), case « dos » à (77, 44) (Traveler's Backpack). Trinkets : cases toujours visibles, fenêtres au survol coupées. Livre de recettes retiré.
- **JEI** : dessiné par `JeiSkin` (greffes `Jei*Mixin`, noms du jeu en clair car JEI n'est pas une dépendance ; sans effet si JEI change). Les images du pack `multimedia:hud` ne servent plus que pour les icônes et les flèches.
- Vérifié hors jeu : images, greffes appliquées avec les mods du pack, démarrage et arrêt d'un serveur. **Non testé en jeu.**

## 22/12/2026 - Version 2.6.1 (Bready, avec Claude) : deux crashs

- Multimédia 1.6.1, PersoManager 1.14.4. Côté joueur seulement, aucun paquet modifié.
- **Page web du cinéma et table DJ** : Java s'arrêtait dans le pilote de la carte graphique (`nvoglv64.dll`, `glTexSubImage2D`). La planche des menus (`Rendu.charge`) laisse `GL_UNPACK_SKIP_ROWS` actif, et `VideoSurface.id()` envoyait son premier pixel avec. Il remet maintenant ces réglages à zéro. À faire avant tout envoi direct à OpenGL. Reproduit puis corrigé hors du jeu, sur une vraie carte graphique.
- **« Pose stack not empty »** : `PlayerRendererMixin` arrêtait le rendu du joueur au début pour le relancer à sa taille. Cinematic Interaction ouvre un dessin au début (joueur assis au feu de camp) et le ferme à la fin : il restait ouvert. Le rendu est maintenant enveloppé (`@WrapMethod`). Cause déduite du code des deux mods ; **non testé en jeu**.

## 22/12/2026 - Version 2.6.0 (Bready, avec Claude) : HUD, inventaires et JEI au style des menus, FaceTime

- Multimédia 1.6.0. Contient la 2.5.2. Changements côté joueur seulement : aucun paquet modifié depuis la 2.5.1.
- **Style commun** (`HudDraw`) : couleurs de `menu/ui/Ui`, `plate` (panneau) et `chosen` (cadre doré). Police Outfit par `Hd.menu()` et `font/menu*.json` ; le téléphone et le chat gardent Noto Sans.
- **HUD** (`SkillHud.card`) : une seule carte en bas à gauche ; en créatif, nom et niveau seulement. `height()` compte aussi en créatif : le chat et la mini-carte se placent au-dessus.
- **Inventaire créatif** : `CreativeSkin` et `CreativeScreenMixin`. Les cases sont lues dans le menu, rien ne change de place. Survie : textes agrandis (`InventorySkin`).
- **Infobulles** : `TooltipMixin`, dans tout le jeu.
- **JEI** : images et `colors.json` dans le pack intégré `multimedia:hud`, avec les flèches de page de Fabric. Elles se refont avec `python tools/pack_jei.py` ; ne pas les retoucher à la main.
- **FaceTime** : champ de 106° devant, 95° derrière et 88° téléphone en main. L'objectif n'est remis à l'avant qu'en fin d'appel. Un menu ouvert garde la caméra allumée. Objectif arrière, téléphone en main : vue du joueur (`captureView`). Dans l'image filmée, le bras n'est plus tendu.
- Coffres, fours et autres fenêtres : encore l'ancien style. Une recette JEI d'un mod qui écrit en gris foncé peut être difficile à lire.
- Dessins vérifiés hors jeu. **Non testé en jeu.**

## 22/12/2026 - Version 2.5.2 (Yahiito, avec Claude) : joueurs en sous-vêtements à la connexion

- PersoManager 1.14.3. Contient la 2.5.1.
- **Bug** : en rejoignant le serveur, les joueurs déjà présents apparaissaient en sous-vêtements. Leurs vêtements (Cardinal Components) partaient avant la liste des emplacements (Trinkets) : le jeu les ignorait.
- **Correction** (`PersoManager`, côté serveur) : à la fin du tick de connexion, les vêtements des joueurs suivis sont renvoyés au nouveau venu.
- La 2.5.1 devant être chez les joueurs et sur le serveur en même temps, la 2.5.2 aussi. La correction est côté serveur seulement : un joueur resté en 2.5.1 peut rejoindre un serveur 2.5.2 (aucun paquet ni contrôle de version ajouté ; non testé en jeu).
- **Non testé en jeu.** À vérifier avec un jeu **fraîchement lancé** (un reconnect sans redémarrer peut masquer le bug), en rejoignant près d'un joueur habillé.
- Même cause probable, **non corrigée** : les PNJ habillés (`club_npc`, zombies) visibles dès la connexion. Le renvoi serveur ne suffit pas pour eux, le jeu ne recrée les emplacements que des joueurs.

## 22/12/2026 - Version 2.5.1 (Bready, avec Claude) : crash des flex, YouTube et navigateur au cinéma

- Multimédia 1.5.1, PersoManager 1.14.2.
- **Serveur et joueurs doivent passer à la 2.5.1 en même temps** : la page web du cinéma passe par un nouvel emplacement de diffusion (7), que les versions d'avant refusent.
- **Crash des flex** : Emote Tweaks cherche un son `emotes/<nom de l'animation>.wav`, et « Flex : … » n'est pas un nom de fichier valable sous Windows. Ne jamais mettre `< > : " / \ | ? *` dans le nom d'une animation.
- **Page web de la salle** (`CinemaRoom.web*`, `ClubDeviceBlockEntity.WebHost`, `CinemaWebScreen`) : le navigateur tourne chez le gérant ; image et son partent aux autres seulement une fois la page projetée. Une séance lancée ou programmée la ferme, comme le départ du gérant (96 blocs).
- Les séances programmées restent réservées aux fichiers : elles doivent pouvoir partir sans gérant.
- Page de gestion vérifiée hors jeu. **Non testé en jeu.**

## 22/12/2026 - Version 2.5.0 (Bready, avec Claude) : table DJ, casque du DJ, vidéo partagée des télés, accroupi

- Multimédia 1.5.0, PersoManager 1.14.1. Contient la 2.4.1.
- **Serveur et joueurs doivent passer à la 2.5.0 en même temps** : `BroadcastChunkPacket` a un nouveau type 2 (vidéo encodée), qu'une version plus ancienne prend pour du JPEG.
- **Table DJ** : `DjView` (dessin et gestes, sans classe de Minecraft, avec la `Toile` des menus) et `DjScreen` (lien avec le jeu). `DjWidgets` est supprimé. `Rendu`, `toile()` et `envoie()` sont devenus publics pour ça.
- **`DeckLink`** : la page de chaque platine donne sa position 10 fois par seconde. Repères, vitesse fine et SYNC restent chez le DJ. **`Wave`** : forme d'onde en 3 bandes, BPM et place des temps ; elle se remplit pendant la lecture.
- **Casque** (`Phones`) : préécoute avant le volume et le crossfader, dans le son du DJ seulement. Coupé à plus de 8 blocs de la table. `DjPhones` le dessine sur la tête du DJ.
- **Table du monde** (`DjBooth`) : plateaux, potards, curseurs, voyants et petits écrans, avec les seules données déjà synchronisées.
- **Vidéo partagée** (`web/feed.js`, `VideoFeed`, `BroadcastManager`, `cinema/relay.html`) : la page de celui qui contrôle l'écran encode en H.264 (VP8 sinon), 720p et 2,5 Mbit/s ; celle des spectateurs décode. Le JPEG ne sert plus qu'aux menus et en secours, une image par seconde.
- **Lecture YouTube chez le spectateur** : elle ne remplace l'image partagée qu'après 15 s sans accroc, et on y renonce au premier blocage. YouTube coupe souvent la vidéo d'un joueur sans compte.
- **PersoManager** : le haut des cuisses reste soudé au bassin (`Joints.fold`) et la semelle reste à plat. Accroupi, assis, marche et course.
- Interface, table, casque, BPM et vidéo partagée vérifiés hors jeu. **Non testé en jeu.**

## 22/12/2026 - Version 2.4.1 (Yahiito, avec Claude) : adresse la-papeterie.fr

- Le bouton « Site web » ouvre `la-papeterie.fr`.
- Écran « Déconnecté » : un lien envoyé par le serveur (mod Accès 1.0.1) devient une entrée cliquable, avec confirmation.
- Côté joueur seulement. **Non testé** en jeu.

## 22/12/2026 - Version 2.4.0 (Yahiito, avec Claude) : menus redessinés et onglet Nouveautés

- Paquet `fr.lapapeterie.qualityoflife.client.menu`. Contient la 2.3.1 ; modules inchangés.
- **Dessin** (`menu/ui`, sans classe de Minecraft) : lettres, coins ronds et icônes calculés à la taille exacte des pixels dans une planche de 2048 px, police Outfit (licence OFL dans le jar). Indépendant de la taille d'interface du jeu.
- **Accueil et connexion** : l'écran d'origine reste en place et il est recouvert (`Menus`), car PersoManager y dessine le personnage. Ne pas remplacer `TitleScreen`.
- **Échap et options** : remplacés dans `Minecraft.setScreen` (`MenuMinecraftMixin`). `EcranPause` reste un `PauseScreen`. Chaque ligne d'options pilote le vrai réglage de Minecraft (`Reglages`). Les réglages complets de Sodium, les shaders et l'écran de chaque mod gardent leur propre écran.
- **Nouveautés** : `config/fancymenu/assets/lapapeterie/nouveautes.json`, distribué avec le modpack. Ajouter une note en haut à chaque mise à jour d'un mod.
- **Nuanceur** `shaders/core/menu` : ceux de Minecraft jettent les pixels peu opaques, donc les bords lisses. Garder ce fichier sans accents.
- Une erreur dans ces menus est journalisée (« Menus de La Papeterie désactivés ») et ceux de Minecraft reviennent.
- **À installer avec la nouvelle mise en page FancyMenu** du modpack (`title_screen_layout.txt`, fond seul). Avec l'ancienne, les anciens boutons restent visibles derrière.
- `config/lapapeterie_menu_solo.txt` (vide ou non) ajoute « Solo (test) » à l'accueil. Ne pas le distribuer.
- Vérifier sans lancer le jeu : `tools/apercu_menu`.
- Changement côté joueur seulement : un serveur en 2.3.1 accepte la 2.4.0.
- Accueil, Options, Nouveautés et écran de connexion ouverts en jeu sans erreur (essai sur la base 2.2.6). **Non testé** : le menu Échap, l'arrivée en ville, le mode VR, les cartes graphiques AMD et Intel.

## 22/12/2026 - Version 2.3.1 (Bready, avec Claude) : crash du PC de gestion, dossiers Papeflix, vidéos préchargées

- Multimédia 1.4.1.
- **Crash** : `CinemaScreen.init` prenait la première salle d'une liste vide quand on ouvrait le PC de gestion sans salle de cinéma autour.
- **Dossiers** (`MediaNames`) : `cinematv_media/papeflix/films/Titre.mp4` et `papeflix/series/NomDeLaSerie/[Saison/]episode1.mp4`, créés au démarrage du serveur. Le nom d'un média est maintenant son chemin depuis `cinematv_media` : `MediaStore.clean` nettoie chaque dossier et refuse tout nom qui commence par un point. Les fichiers posés à la racine restent des films.
- Papeflix (télés et écrans) : Films, Séries, une rangée par série et par saison. PC de gestion : vidéos groupées de la même façon.
- **Préchargement** (`MediaCache.preload`) : toutes les vidéos dès la connexion, une par une, les plus légères d'abord. 1,2 Mo/s par joueur et 4,8 Mo/s pour le serveur ; ce que le joueur attend passe devant. Reprise d'un téléchargement coupé (`.part` nommé avec la taille). 5 Go restent libres sur le disque. Réglage joueur `prechargerVideos`.
- Durée lue aussi dans les MP4 en fragments et les WebM sans durée ; extension `.m4v` acceptée.
- Serveur et joueurs doivent passer à la 2.3.1 en même temps.
- Noms, chemins piégés, durées et pages vérifiés hors jeu. Téléchargement et écran Papeflix **non testés en jeu**.

## 22/12/2026 - Version 2.3.0 (Bready, avec Claude) : cinéma, vidéo 4K et corps articulé

- Multimédia 1.4.0, PersoManager 1.14.0, Économie 1.6.6. Contient la 2.2.6 (écran titre).
- **Cinéma** (`com/cinematv/cinema/`) : bloc `cinema_computer`, séances programmées, vidéos avant le film, phases et fondus de lumière. Tout se calcule depuis l'heure du serveur et `CinemaRoom.start` : une salle rechargée ou un serveur relancé retombe au bon endroit. Clé `Cinema` de l'ordinateur.
- **Lecture chez chaque joueur** (`CinemaClient`, emplacement 5) : chacun télécharge le film et le lit calé sur l'horloge du serveur. Télés et écrans : pareil pour YouTube et la médiathèque (`ScreenBlockEntity.replay`, emplacement 6) ; l'ancienne diffusion ne sert plus que de repli.
- **Images brutes** (`VideoFeed`, `VideoSurface`, `web/feed.js`) : la vidéo passe de Chrome au jeu sans JPEG, jusqu'en 4K à 30 images/s. Le JPEG perdait une image sur deux. Réglages joueur `qualiteVideo` et `carteGraphique`. Chrome ne garde que le dernier `--disable-features` : n'en mettre qu'un.
- Écrans : l'image était lue sans lissage ; elle a maintenant des mipmaps.
- **Logiciel de gestion refait** (`cinema/pc.html`, `CinemaScreen`, `ClubPanel`). `ComputerScreen`, `ConsoleScreen` et `ShopPickerScreen` sont supprimés.
- **Type d'entreprise** (`type` : `cinema`, `club` ou vide) : ouvre le côté cinéma ou boîte de nuit. Déduit de l'activité pour les anciennes, réglable une fois par le patron, puis par la mairie.
- **Billetterie** (`CinemaBook`, sauvegarde `multimedia_cinemas`) et appli Mineciné. Places remboursées si la séance est supprimée, coupée ou impossible. Horaires en heure réelle.
- **Snacks** : machine à pop-corn, distributeur, 7 produits. Caisse d'Économie : type Magasin, Boîte de nuit ou Cinéma (clé `cinema`). Les ventes du bar, des tickets et des snacks vont à l'entreprise reliée, sinon au gérant.
- Téléchargement des médias : au plus 1 Mo en route par joueur, pour ne pas saturer sa connexion.
- Modèles et textures : `multimedia/tools/gen_cinema.py`.
- **Corps articulé** (PersoManager, `Joints`, `PlayerAnim`) : coudes et genoux qui plient en arrondi, biceps, avant-bras, cuisse et mollet ; vêtements, armures et objets tenus suivent. Animations refaites : repos, marche, course, accroupi, saut, chute, échelle, assis, frappe, repas. Le sport (`GymAnim`) et les emotes des danseuses utilisent les mêmes articulations.
- **Emotes** : 6 poses de flex pour Emotecraft (`assets/persomanager/emotes`, `tools/gen_emotes.py`).
- **Sous-vêtements** plus bas sur les hanches. Armoire : « Tout enlever » et retrait de chaque couche. Sans sous-vêtements, le corps est lisse et le personnage doit avoir 18 ans (clé `bare`, vérifié par le serveur).
- **FaceTime** : 208 x 416 à 20 images/s au plus, et l'appel continue téléphone en main (`Selfie`).
- Serveur et joueurs doivent passer à la 2.3.0 en même temps.
- Vérifié hors jeu : séances (26 cas), synchro de deux Chrome (moins de 50 ms), 4K jusqu'à la carte graphique, une séance sur serveur sans joueur. **Non testé en jeu** : le son des télés chez les autres joueurs, YouTube chez les spectateurs, les achats, les remboursements, les animations du corps (surtout les mains sur le volant) et FaceTime.

## 22/12/2026 - Version 2.2.6 (Yahiito, avec Claude) : le personnage sur l'écran titre (PersoManager 1.13.0)

- Sur `TitleScreen`, à droite : corps, visage, cheveux, vêtements et formes du joueur, qui suit la souris (`TitleCharacter`). Indépendant de FancyMenu.
- Sans monde ni joueur : dessiné depuis un instantané (`Snapshot`, `config/persomanager_menu/<compte>_<serveur>.nbt`), enregistré en jeu quand l'apparence change. Rien en solo ni en LAN. Ni nom ni état civil dedans.
- Seul le serveur `minecolonies.boxtoplay.com` est montré, à l'adresse exacte (pas par IP). Il faut s'y être connecté une fois avec cette version.
- Toute erreur au menu est journalisée une fois et coupe l'affichage.
- `ClothingLayer` dessine maintenant à partir d'un `Look`, sans entité ; `Morph` et `SkinTinter` acceptent une forme toute prête.
- Armure, cape et objets tenus ne sont pas montrés.
- Compilé seulement, **non testé en jeu** : à vérifier, le menu avec FancyMenu, Sodium et Iris, en plusieurs tailles de fenêtre.

## 22/12/2026 - Version 2.2.5 (Bready, avec Claude) : entreprises dans MineTravail et le GPS, Papeflix réparé

- Multimédia 1.3.3. Contient la 2.2.4 (zoom).
- **MineBusiness** : adresse obligatoire à la création (lieu du GPS ou position du joueur), clé `addr` de l'entreprise. Celles déjà créées n'en ont pas : le patron l'ajoute dans l'appli (`biz_addr`).
- **GPS** : les entreprises acceptées sont ajoutées à l'envoi (`ServerBusiness.gpsPlaces`), jamais copiées dans `gpsPlaces`. GPS Studio les montre mais ne peut pas les modifier.
- **MineTravail** (minetravail.fr) : le patron voit ses entreprises et gère leurs postes, candidatures et employés. Clé `biz` de l'offre ; nom et adresse viennent toujours de MineBusiness. Droits vérifiés par le serveur à chaque action (`ServerJobs.manages`).
- **Salaires d'entreprise** payés par le compte de l'entreprise, sans découvert : s'il est vide, le salaire n'est pas versé. Ceux de la ville ne changent pas.
- Un patron ne peut pas prendre le préfixe d'un autre employeur (`#Police`). 20 postes au plus par entreprise. Entreprise fermée : ses offres et ses postes sont retirés.
- **Papeflix** : une vidéo locale restait bloquée à 0 s, car Chrome interdit la capture du son d'un fichier local. Option `--allow-file-access-from-files` ajoutée dans `Web.launch`.
- Papeflix : un fichier déposé à la main avec une apostrophe ou des crochets dans son nom s'ouvre ; un téléchargement coupé par une déconnexion repart.
- Serveur et joueurs doivent passer à la 2.2.5 en même temps.
- Papeflix vérifié hors jeu avec Chrome. Le reste est compilé seulement, **non testé**.

## 22/12/2026 - Version 2.2.4 (Yahiito, avec Claude) : zoom réparé

- Multimédia (`com/cinematv/mixin/GameRendererMixin`) : le zoom de WI Zoom (touche V) ne marchait pas, car notre code réécrivait le champ de vision à chaque image, même sans rien changer. Sur `getFov`, n'appeler `setReturnValue` que si la valeur change.
- Pendant une vue caméra ou l'ivresse, le zoom reste bloqué.
- Versions des modules inchangées : pas de mise à jour de MineOS.
- Compilé, **non testé en jeu**.

## 22/12/2026 - Version 2.2.3 (Bready, avec Claude) : ouvrir la page de la télé sur le PC

- Multimédia 1.3.2 : bouton « Ouvrir sur le PC » dans `BrowserControlScreen` (page web ouverte avec la télécommande). Il ouvre la même fenêtre que la connexion du téléphone (`Web.login`).
- Une télé a son propre espace (cookies à part). À la fermeture de la fenêtre, elle reprend donc les cookies du site qui y était ouvert, et seulement de ce site (`WebBrowser.importSession`).
- Télés et platines : un onglet dont le navigateur caché a été fermé est recréé (`WebBrowser.alive`). Avant, l'image pouvait rester figée si la fenêtre était refermée vite.
- YouTube TV s'ouvre en version normale dans la fenêtre. À vérifier : YouTube TV peut demander sa propre connexion.
- Changement côté joueur seulement ; garder quand même la même version partout.
- Copie de session vérifiée hors jeu avec Chrome, compilé et comparé à la 2.2.2. Non testé en jeu.

## 22/12/2026 - Version 2.2.2 (Bready, avec Claude) : Bluetooth réparé

- Multimédia 1.3.1.
- **Enceinte toujours « hors de portée »** : `ClientPhone.action()` met l'UUID du téléphone dans `id`, et `ServerSpeaker` le prenait pour l'identifiant d'un appareil externe. Il ne regarde plus que les `id` en texte.
- **Voiture, enceinte et téléphone sans AirPods entendus seulement par leur propriétaire** : depuis Multimédia 1.0.12, le navigateur caché des auditeurs (`ClientBt`) était en version mobile. YouTube mobile ne charge la vidéo qu'après un appui sur l'écran. Il reste maintenant en version ordinateur. Ne pas y remettre `setDevice(PHONE)`.
- Notes du téléphone : `nouveautes.txt` ne contient plus que la 1.3.1 ; celles de la 1.2.0 et de la 1.3.0 sont passées dans `historique.txt`.
- **Pas résolu** : le son des télés entendu seulement par celui qui les contrôle. Capture et compression vérifiées hors jeu, cause pas trouvée.
- Serveur et joueurs doivent passer à la 2.2.2 en même temps.
- Vérifié hors jeu avec Chrome (mobile : jamais de lecture ; ordinateur : lecture), compilé et comparé à la 2.2.1. Non testé en jeu.

## 22/12/2026 - Version 2.2.1 (Yahiito, avec Claude) : changer de sexe

- PersoManager 1.12.0 : `/perso ouvrir <joueur>` permet de choisir le sexe (détails ci-dessous). Multimédia inchangé : pas de mise à jour de MineOS.
- Serveur et joueurs doivent passer à la 2.2.1 en même temps.
- Compilé et comparé à la 2.2.0. Non testé en jeu.

## 22/12/2026 - PersoManager (Yahiito, avec Claude) : changer le sexe d'un joueur

- `/perso ouvrir <joueur>` ajoute Homme / Femme dans l'onglet Informations. Création, `/perso` et `autoriser` : inchangés.
- Le serveur n'accepte le changement que pour une édition ouverte par un admin, à usage unique (perdue à la reconnexion).
- Vêtements et sous-vêtements réservés à l'autre sexe remplacés par un équivalent (`Equivalents`) ; les originaux restent à l'armoire. Carte d'identité (dossier et cartes sur le joueur, dans son inventaire ou son coffre de l'Ender) mise à jour ; le permis ne mentionne pas le sexe.
- Une carte d'identité rangée ailleurs ou donnée à un autre joueur garde l'ancien sexe. La barbe n'est pas retirée d'office : elle se règle dans l'onglet Visage.
- Compilé seulement, **non testé en jeu**.

## 22/12/2026 - Version 2.2.0 (Yahiito, avec Claude) : téléphone redessiné et commande /stats

- Réunit les deux entrées Multimédia ci-dessous (Multimédia 1.3.0).
- Serveur et joueurs doivent passer à la 2.2.0 en même temps.
- Compilé et comparé à la 2.1.0. Non testé en jeu.

## 22/12/2026 - Multimédia (branche `multimedia`, Yahiito, avec Claude) : téléphone redessiné

- **Base commune** : `App` (barre de titre, onglets, listes, boutons, écran vide, chargement), `Ui` (couleurs, tailles, texte ajusté à la place), `Icons` (pictogrammes : `phone_icons.png`, `app_icons.png` et leurs versions `_small`). Une nouvelle appli doit s'en servir au lieu de dessiner ses propres boutons ou d'écrire des symboles (‹ ✕ ⚡).
- **Toutes les applis** y passent : accueil, verrouillage, Réglages, Store, Téléphone, Messages, Photos, MineGram, MineChats, CréditCraft, GPS, Météo, Calendrier, Santé, Safari, navigateurs et musique, Mail, Notes, Lumi, MineBusiness, MineTravail, outils et jeux. L'appareil photo aussi (`CameraMode`).
- **Revenir à l'ancienne version d'une seule appli** : `git checkout 06ad1dc -- <chemin de son .java>`, puis recompiler. Vérifié : les anciennes applis compilent avec la nouvelle base. Ne pas annuler un commit entier : celui de la Météo contient aussi des pictogrammes utilisés ailleurs.
- **Échelles d'interface** : net à l'échelle 3 (écran 1080p), lisible à la 2. À la 1 (fenêtre de moins de 684 pixels de haut), les petits textes sont gardés entiers, donc plus souvent coupés.
- **Défauts corrigés** : notes et mails longs coupés, mots ou montants qui débordent, barre du bas blanche sur blanc, champ de recherche noir dans Safari, boutons de Chrome sous la barre d'accueil, écrans vides ou en chargement sans explication.
- Météo : prévisions gardées quelques secondes au lieu d'être recalculées à chaque image.
- Aucun identifiant, réglage, message réseau ni donnée enregistrée n'a changé.
- Contrôlé hors jeu, en images fabriquées avec le vrai code des écrans. **Non testé en jeu** : FaceTime, carte du GPS, appareil photo, pages web, parties à deux, images par seconde.

## 22/12/2026 - Multimédia (Yahiito, avec Claude) : commande admin `/stats <joueur>`

- Menu pour changer compétences, muscles, hydratation, envie pressante et limite de sport du jour d'un joueur, connecté ou déjà venu. Serveur : `AdminStats`. Menu : `StatsScreen`.
- Le serveur revérifie la permission 2, le joueur et les bornes à chaque enregistrement, n'applique que les valeurs changées et écrit chaque changement dans son journal (`[Stats]`). La limite du jour n'est ni appliquée ni consommée.
- « Tout à 0 » et « Tout au maximum » ne touchent que les compétences et les muscles : une hydratation à 0 blesse le joueur.
- Fixer un niveau remet l'avancement vers le niveau suivant à zéro.
- Serveur et joueurs doivent avoir la même version. Compilé, menu contrôlé en image ; **non testé en jeu**, ni l'aperçu du personnage.

## 22/12/2026 - Version 2.1.0 (Yahiito, avec Claude) : santé, muscles et FaceTime

- Réunit les deux entrées ci-dessous : Multimédia 1.2.0 et PersoManager 1.11.0. Lien entre les deux : `fr.lapapeterie.qualityoflife.Musculature`.
- Serveur et joueurs doivent passer à la 2.1.0 en même temps.
- Compilé et comparé à la 2.0.1. Non testé en jeu.

## 22/12/2026 - PersoManager (Yahiito, avec Claude) : muscles, poitrine, fessiers et armures

- Une seule forme du corps (`BodyShape`), appliquée au moment où un membre est dessiné (`Morph`, mixin sur `ModelPart.render`) à toutes les couches : peau, vêtements, armure, ornements, enchantement. Les couches gardent donc leur écart. `Bust` et `BustLayer` sont supprimés.
- Muscles lus dans `Musculature.client`, zone par zone ; 0 partout = rendu de Minecraft, inchangé. Relief peint sur la peau par paliers d'un huitième. Fessiers complets pour les personnages féminins, légers pour les autres.
- Poitrine refaite en deux volumes doux, même réglage de taille ; aussi sur les PNJ. Cape et élytres reculent avec le dos et les fessiers. Culottes et slips couvrent le haut des cuisses, derrière.
- Armures au modèle spécial (rendu Fabric propre, GeckoLib) : volume réduit dessous.
- Prévu pour Sodium (mixin de priorité 500, donc avant le sien) et pour les emotes d'Emotecraft (pliage de bendy-lib repris dans `Bend`).
- Commun : trois lignes de plus dans l'accesswidener (faces des boîtes de modèle).
- Contrôle hors jeu : `persomanager/tools/apercu_corps` dessine le corps avec les mêmes calculs et compte ce qui traverse dans 8 poses. **Non testé en jeu** : ni les mixins, ni Sodium, Iris ou Emotecraft.
- Jupes, robes et bas de manteau suivent maintenant les cuisses (`Skirt`) en courant, accroupi, assis ou en nageant. Restent de petits bouts de cuisse visibles assis jambes écartées ou en pleine course, surtout avec un manteau court.

## 22/12/2026 - Multimédia (branche `multimedia`, Yahiito, avec Claude) : muscles, appli Santé, visages, FaceTime

- **Muscles** : 6 zones de 0 à 1, sauvegardées dans `multimedia_skills` (clés `muscles` et `sport_day` ajoutées, rien de perdu). Au plus 2,5 % par zone et par jour du calendrier, soit 40 jours. Force, Endurance et Agilité : 5 000 XP par jour. Vitesse : jambes + 10 %, 15 % au total avec l'Agilité. Valeurs dans `ServerSkills`. Envoyées à tous les clients, puis `Musculature.setClient`.
- **Appli Santé** (`sante`) ajoutée d'office aux téléphones, anciens compris. Panneau de compétences en bas à droite, écran et touche F9 supprimés (la ligne de `TouchesParDefaut` aussi). L'icône micro de Simple Voice Chat passe dans le coin en bas à droite.
- **Visages** : `Faces` dessine la tête PersoManager en texture (HUD, chat, cartes, sites ANTS). L'apparence d'un joueur loin ou déconnecté est demandée au serveur (`ServerLooks`, lue dans `playerdata/`, sans état civil).
- **FaceTime** : pendant l'appel à l'écran, la caméra du jeu devient celle du téléphone (`CameraMixin`, priorité 1500). Image 176 x 352, 8 par seconde, 14 Ko au plus, envoyée au seul correspondant. Glisser sur l'écran oriente le téléphone. Bras tendu chez les autres joueurs.
- Compilé seulement. Rien n'a été testé en jeu, ni avec Iris, Sodium et BetterThirdPerson.
- Attention : le serveur et les clients doivent avoir la même version.

## 21/12/2026 - Version 2.0.1 (Yahiito, avec Claude) : une touche par action

- `J` et `K` servaient chacune à deux actions du mod, et aussi à MalisisDoors (verrouiller, toquer). Nouvelles touches par défaut : compétences `F9`, couvre-chef `F8`, régulateur `Fin`, limiteur `Début`, vitesse + et - `Inser` et `Suppr`.
- Commun : `TouchesParDefaut` fait passer une seule fois les joueurs déjà installés sur les nouvelles touches, seulement pour celles restées sur l'ancien réglage. Repère : `config/lapapeterie_qualityoflife_touches.txt`.
- PersoManager 1.10.5, Véhicules 1.9.1. Multimédia reste en 1.1.0, pour ne pas imposer une mise à jour de MineOS à tous les téléphones.
- Avant de choisir une touche : vérifier aussi celles d'Immersive Vehicles (`config/mtsconfigclient.json`), par exemple `G` pour les phares.
- Compilé et comparé à la 2.0.0 : rien de perdu. Non testé en jeu.

## 21/12/2026 - Documentation (Yahiito, avec Claude)

- README principal complet (contenu des cinq modules, touches, commandes, réglages, compilation). README des modules nettoyés : plus d'installation séparée ni de Forge, noms de commandes et de fichiers corrigés d'après le code (`/multimedia` au lieu de `/minephone`, `cinematv-common.properties`, `multimedia.dat`). Aucun changement de code.
- À savoir : les touches `J` et `K` servent chacune à deux actions par défaut (couvre-chef et régulateur, compétences et limiteur).

## 21/12/2026 - Version 2.0.0 (Yahiito, avec Claude) : vraie fusion

- Le code des cinq mods est réuni dans ce projet, un dossier par module, et compilé en un seul mod et un seul jar. La 1.0.0 emballait encore cinq jars.
- Base : Multimédia 1.1.0, PersoManager 1.10.4, Économie 1.6.5, Véhicules 1.9.0, Temps 1.0.4. Seul changement de code : la version affichée par MineOS et la table de DJ vient de `lapapeterie:modules` dans `fabric.mod.json`.
- Les anciens noms de mods sont déclarés dans `provides` : Casino, MTR et MineColonies les demandent.
- Fabric uniquement. Le code Économie et Véhicules est la version Fabric, qui était traduite depuis le code Forge à chaque compilation. Il se modifie maintenant directement.
- Vérifié avec `tools/comparer.py` : aucun fichier, identifiant ni mixin perdu par rapport aux cinq jars séparés.
- Non testé en jeu ni sur le serveur.
- Attention : retirer les anciens jars du dossier `mods`, et faire une sauvegarde du monde avant.

## 21/12/2026 - Version 1.0.0 (Yahiito, avec Claude)

- Un seul jar pour Multimédia 1.1.0, PersoManager 1.10.4, Économie 1.6.5, Véhicules 1.9.0 et Temps 1.0.4, inclus sans modification.
- Vérifié : les cinq jars inclus sont identiques à leurs releases, et Multimédia 1.1.0 garde tous les blocs et objets de la 1.0.25.
- Non testé en jeu ni sur le serveur.
- Attention : retirer les cinq jars séparés du dossier `mods`, et faire une sauvegarde du monde avant.
