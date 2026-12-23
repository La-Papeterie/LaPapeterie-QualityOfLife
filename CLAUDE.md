# Consignes pour Claude (La Papeterie - Quality of Life)

Un seul mod et un seul jar, avec un dossier de code par module : `multimedia/`, `persomanager/`, `economie/`, `vehicules/`, `temps/`, `mobilier/`, `electricity/`. Les anciens dépôts séparés ne servent plus.

1. **Données du monde** : ne jamais changer ni retirer un identifiant (blocs, objets, espaces de noms), un nom de sauvegarde, un dossier du monde, ni la ligne `provides` de `fabric.mod.json`. Ils viennent des anciens mods, et les mondes en dépendent.
2. **Chaque conversation reste dans le dossier de son module.** Fichiers communs (`build.gradle`, `gradle.properties`, `src/main/resources/`) : modifications minimales. Un seul fichier `mineable/axe.json` et `mineable/pickaxe.json`, commun, dans `src/main/resources`.
3. **Travail à plusieurs** : `git pull --rebase` avant de commencer et avant de pousser. Ajouter ses fichiers un par un (pas de `git add -A` ni de `commit -a`), car une autre conversation peut avoir des changements en cours dans le même dossier. Ne pas lancer deux compilations en même temps.
4. **Après chaque `git pull`** : lire les nouvelles entrées de `JOURNAL.md` et les résumer à l'utilisateur. **Après chaque push** : ajouter une entrée en haut, avec le nom du module.
5. **Publier** : suivre « Publier une version » du README, garder une seule release, puis remplacer le jar partout où il est installé (un seul par dossier).
6. Rendu et mémoire : une propriété de bloc multiplie les états gardés en mémoire (`ClubDeviceBlock` en faisait 254 000) ; ne l'ajouter que si elle sert. Un rendu qui dépasse de son bloc se trie avec `client/Champ`. Jamais de texture finissant par `_n` ou `_s` : Iris les prend pour des reliefs.
   Mixins : une classe ordinaire ne doit jamais être dans un paquet `mixin`.
7. Commits signés `--author="Yahiito <Yahiito@users.noreply.github.com>"`, mods attribués à Bready. Jamais de secrets. Écrire en français.
