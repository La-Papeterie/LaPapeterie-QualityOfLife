> Module de **[La Papeterie - Quality of Life](../README.md)**. Installation, touches, compilation et versions : voir le README principal.

<div align="center">

# 🕰️ La Papeterie - Temps

**Choisissez la durée d'une journée, laissez le soleil suivre les saisons, et partagez un seul calendrier entre tous les mods La Papeterie.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4)
![Java](https://img.shields.io/badge/Java-17-007396)
![Langue](https://img.shields.io/badge/langue-fran%C3%A7ais-1F3E8C)

</div>

---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Prise en main](#-prise-en-main)
- [Commandes et configuration](#-commandes-et-configuration)
- [Fonctionnement technique](#-fonctionnement-technique)
- [Crédits et licence](#-crédits-et-licence)

## ✨ Fonctionnalités

### ⏱️ Durée des journées
- Une journée complète (24 h dans le jeu) dure le temps réel que vous choisissez : `/temps 48` = 48 minutes réelles (72 par défaut, contre 20 dans Minecraft).
- Le temps avance en douceur, sans saut d'heure.
- **Pause** et reprise du temps en une commande.
- `/time set` ne remonte jamais le temps : il avance jusqu'à la prochaine heure demandée, le calendrier continue.

### 🌅 Saisons
- Le soleil se lève et se couche **selon la période de l'année** : en été il fait jour de **6h à 22h**, en hiver de **8h30 à 18h** (réglable).
- Entre les deux, la longueur du jour change un peu chaque jour, comme dans la réalité.
- Le jour le plus long tombe le **21 juin** par défaut. Les saisons suivent les solstices et équinoxes : été au 21 juin, automne trois mois plus tard, hiver au 21 décembre, printemps au 21 mars.

### 🌦️ Météo
- **Météo planifiée par saison** : Temps décide lui-même du beau temps, de la pluie et des orages (plus d'orages l'été, longues pluies l'automne et l'hiver), et connaît la météo **environ 5 jours à l'avance**.
- **Prévisions** : début et fin de chaque pluie, orage ou éclaircie, en heure et en jour du calendrier (`/meteo`, et dans l'API pour Multimédia and More).
- Un `/weather` reste possible : il devient la météo en cours et les prévisions sont recalculées à partir de sa fin.
- **Neige d'hiver** : en hiver, la pluie tombe en neige même dans les biomes tempérés (plaine, forêt…), mais **rien ne reste au sol** : ni couche de neige, ni glace. Les biomes chauds (jungle, savane) gardent la pluie. Désactivable (`winterSnow`).
- Température qui suit l'heure **et la saison** (plus chaud l'été, plus froid l'hiver), état du ciel (ensoleillé, pluie, neige, orage, nuit claire), pour Multimédia and More et les autres mods.

### 📅 Calendrier du monde
- Un seul calendrier pour tout le serveur : un jour du jeu = un jour du calendrier, le jour change à **minuit**.
- Mois, jours de la semaine, longueur des mois et année de départ réglables.
- Annonce de la date dans le chat à chaque nouveau jour (« Bonne année » au 1er janvier).
- C'est ce calendrier que MinePhone et les autres mods de la suite utilisent (repris de MinePhone : ses réglages sont importés automatiquement).

### 🛏️ Sommeil
- Dormir passe la nuit jusqu'au **lever du soleil du jour**, quelle que soit la saison (règle `playersSleepingPercentage` respectée).

## 🎮 Prise en main

1. Tapez `/date` : la date, l'heure et les heures de lever et de coucher du soleil s'affichent.
2. Un admin règle la durée d'une journée : `/temps 48` (une journée = 48 minutes réelles).
3. Pour choisir la date du jour : `/temps date set 21 6 2010`.
4. Les autres réglages (heures du soleil en été et en hiver, noms des mois…) se font dans `config/lapapeterie-temps.json`, puis `/temps reload`.

## 💬 Commandes et configuration

| Commande | Qui | Effet |
|---|---|---|
| `/date` | Tous | Date, heure, lever et coucher du soleil du jour. |
| `/meteo` | Tous | Prévisions météo : prochaines périodes avec début et fin. |
| `/temps` ou `/temps info` | Admin | Résumé : date, soleil, durée d'une journée, réglages été/hiver. |
| `/temps <minutes>` (ou `/temps duree <minutes>`) | Admin | Durée réelle d'une journée complète (1 à 10000). |
| `/temps pause` / `/temps reprendre` | Admin | Arrête ou relance le temps. |
| `/temps date set <jour> <mois> <année>` | Admin | Choisit la date du jour. |
| `/temps reload` | Admin | Relit `config/lapapeterie-temps.json`. |
| `/time set <heure>` | Admin | Avance jusqu'à la prochaine heure demandée (ne remonte jamais le temps, le calendrier continue). |

`config/lapapeterie-temps.json` :

| Clé | Défaut | Rôle |
|---|---|---|
| `dayLengthMinutes` | `72` | Durée réelle d'une journée de 24 h. |
| `paused` | `false` | Temps arrêté. |
| `summerSunrise` / `summerSunset` | `6.0` / `22.0` | Lever et coucher au jour le plus long (heures, `8.5` = 8h30). |
| `winterSunrise` / `winterSunset` | `8.5` / `18.0` | Lever et coucher au jour le plus court. |
| `summerDay` / `summerMonth` | `21` / `6` | Date du jour le plus long. |
| `startYear`, `monthsPerYear`, `daysPerMonth` | `2010`, `12`, `30` | Calendrier. |
| `months`, `weekdays`, `firstWeekday` | noms français, `0` | Noms des mois et des jours. |
| `offsetDays` | `0` | Décalage de date (réglé par `/temps date set`). |
| `announce` | `true` | Annonce du nouveau jour dans le chat. |
| `seasonTempAmplitude` | `8` | Écart de température (°C) entre la moyenne et le plein été / plein hiver. |
| `winterSnow` | `true` | Neige d'hiver dans les biomes tempérés (affichage seulement). |
| `weatherForecast` | `true` | Météo planifiée par Temps avec prévisions (coupe `doWeatherCycle`). |

## 🔧 Fonctionnement technique

- **Soleil fluide** : le serveur envoie l'heure aux joueurs à chaque changement (tick par tick) au lieu d'une fois par seconde, le soleil et la lune avancent sans à-coups, même avec les shaders.
- Le mod coupe `doDaylightCycle` et fait avancer lui-même le temps du monde.
- Il tient une **horloge** (1000 ticks = 1 h, 0 = 6h) : le lever du soleil est placé à l'instant Minecraft 0 et le coucher à 12000, donc le soleil avance plus lentement le jour en été et plus vite en hiver.
- Pour les autres mods, l'heure se lit avec `fr.lapapeterie.temps.Horloge` (`text(level)`, `hour(dayTime)`, `minuteOfDay(dayTime)`) et la date avec `fr.lapapeterie.temps.WorldCalendar` (même API que l'ancien calendrier de Multimédia and More). Ne pas calculer l'heure directement depuis `getDayTime()`.
- Saison : `fr.lapapeterie.temps.Saison.of(dayTime)` (`PRINTEMPS`, `ETE`, `AUTOMNE`, `HIVER`, champ `nom`). Météo : `fr.lapapeterie.temps.Meteo` (`temperature(level, pos)`, `temperature(base, dayTime, pluie)`, `ciel(level, pos)`, `snow`, `isDay`).
- Lever et coucher du soleil du jour : `Horloge.sunriseMinute(dayTime)` / `sunsetMinute(dayTime)` (minute de la journée), `sunriseText` / `sunsetText` (« 06:00 »).
- Prévisions : `Meteo.previsions()` (liste de `Prevision` : `type()` CLAIR/PLUIE/ORAGE, `debut()` / `fin()` en dayTime, `jourDebut()` / `jourFin()`, `texte()`), `Meteo.actuelle(dayTime)`, `Meteo.prochainePluie(dayTime)`, `Meteo.prochaine(dayTime, type)`, `Meteo.typeA(dayTime)`. Synchronisées aux clients.
- Météo : le mod coupe `doWeatherCycle` et applique la période prévue. Il remet les compteurs vanilla à 0 : un compteur non nul (ou un changement de pluie/orage) signale un `/weather`, dont la durée remplace la période en cours.
- Neige d'hiver : un mixin client sur `Biome#getPrecipitationAt` renvoie la neige au lieu de la pluie, uniquement sur le fil de rendu. Le serveur (même intégré en solo) voit toujours de la pluie : `shouldSnow` / `shouldFreeze` ne sont pas touchés, donc aucune neige ni glace ne se forme.
- Le serveur envoie ses réglages aux clients à la connexion et à chaque changement.

## 📄 Crédits et licence

Mod développé par **Yahiito** pour la suite La Papeterie.

© Yahiito — Tous droits réservés.
