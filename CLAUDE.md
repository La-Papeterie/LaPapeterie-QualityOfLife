# Consignes pour Claude (La Papeterie - Quality of Life)

Ce dépôt assemble cinq mods dans un seul jar. Il ne contient pas leur code : chaque module se modifie dans son dépôt et dans sa conversation.

1. **Données du monde** : ne jamais changer l'identifiant d'un module, son espace de noms, ni ses noms de sauvegarde. Ne jamais retirer un module sans l'accord de Yahiito : ses blocs et objets disparaîtraient du monde.
2. **Après chaque `git pull`** : lire les nouvelles entrées de `JOURNAL.md` et les résumer.
3. **Nouvelle version d'un module** : augmenter `version` dans `modules.json`, lancer `python tools/construire.py`, mettre à jour README et JOURNAL, pousser, publier, puis supprimer l'ancienne release.
4. **Ne pas installer** un module séparé à côté de Quality of Life.
5. Commits signés `--author="Yahiito <Yahiito@users.noreply.github.com>"`. Jamais de secrets. Écrire en français.
