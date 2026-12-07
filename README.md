# DoliStocks Android

Le document de référence du projet est l’[étude de faisabilité DoliStock 2026–2027](docs/Etude_Faisabilite_DoliStock_2026-2027.docx).

## Travailler page par page

- À chaque écran ou étape cohérente vérifiée, créer un commit conventionnel puis pousser la branche de travail sur `origin`. Exemple de message : `feat(saisie): ajouter le choix de l’entrepôt`.
- Développer chaque écran sur une branche dédiée. La page Connexion se trouve sur `feature/interface-connexion`.
- Partir du sujet de SAE, des retours client dans `docs/` et du cadre Figma correspondant. Demander une précision lorsqu’une règle métier manque.
- Conserver les images de référence et les captures du rendu Android dans `capture maquette/`, avec le numéro de page et leur provenance.

## Organisation du code

- Java 17, fragments AndroidX et vues XML. MainActivity héberge la barre de titre et le conteneur de fragments.
- Regrouper les écrans par fonctionnalité sous `ui/`. Garder le réseau et le stockage dans `data/remote/` et `data/local/`. Les fichiers package-info.java précisent les tâches en attente pour la connexion.
- Utiliser des noms explicites en anglais, UpperCamelCase pour les classes, lowerCamelCase pour les méthodes et snake_case pour les ressources. Indenter de quatre espaces et limiter les lignes Java à 80 colonnes, commentaires et tests compris. Le fichier `.editorconfig` fixe cette marge dans Android Studio.
- Le [cours Android, pages PDF 18–24](<docs/Cours Android BUT 3 D 2026.pdf#page=18>), recommande les ressources de chaînes pour les textes affichés, les unités `dp` pour la mise en page et `sp` pour la taille des caractères. Donner un identifiant aux vues manipulées depuis Java et placer les dimensions réutilisées dans une ressource.
- Centraliser les libellés français et les styles réutilisés dans les ressources. Associer les libellés aux champs et vérifier la saisie au clavier.
- Donner une responsabilité précise à chaque classe. Commenter les intentions et les contraintes difficiles à déduire du code. Documenter les intégrations en attente par un TODO précis.
- Suivre les exemples de commentaires du [cours Android, pages PDF 29–34 et 48–49](<docs/Cours Android BUT 3 D 2026.pdf#page=29>) et du [cours sur les fragments, pages PDF 9–11](<docs/C1 - Fragments Onglets.pdf#page=9>). Décrire en français le rôle de la classe et l’action de l’utilisateur. Pour un attribut, employer une courte description de sa fonction. Pour une méthode, préciser le sens des paramètres, du résultat et des valeurs particulières avec `@param` et `@return`, et documenter les exceptions avec `@throws` lorsqu’il y en a. Dans le corps d’une méthode, utiliser `//` pour expliquer une étape de traitement ou la réaction à un événement.
- Dans le parcours statique, « Se connecter » ouvre la page Synchronisation. Le statut « Connecté » illustre la maquette. Aucune donnée saisie ne doit être envoyée ou journalisée.
- La validation client limite la synchronisation aux entrepôts. Dans la maquette, « Synchroniser maintenant » ouvre « Appareil prêt », puis « Accéder à l’accueil » ouvre l’accueil connecté. Les quantités, les dates et l’activité récente sont des exemples fixes.
- Depuis l’accueil, « Nouvelle liste » ouvre la saisie de l’entrepôt, du libellé et du mode. La saisie des articles accepte une référence tapée ou lue par une douchette clavier. La recherche illustrée par référence ou désignation commence à trois caractères. Les résultats apparaissent sous ce même champ, sur téléphone et tablette. Choisir un résultat renseigne la référence et place le curseur dans la quantité.
- La file permet de modifier une liste, de supprimer une sélection et de confirmer un envoi groupé. Le résultat détaille chaque ligne. Dans la démonstration, les lignes réussies quittent la file et les erreurs restent corrigeables. Les articles, quantités et résultats sont simulés en mémoire pendant la session.
- Après la première synchronisation, choisir **☰ → Travailler hors ligne** pour continuer la saisie sans recherche distante ni envoi, même avec du réseau. Le choix reste actif pendant la navigation et les rotations. **☰ → Revenir en ligne** réactive le suivi de la connexion réelle. En l’absence de réseau, l’application reste hors ligne.
- Dans les paramètres, choisir un dépôt par défaut ou « Aucun dépôt par défaut ». Ce réglage et l’initialisation sont conservés sur la tablette. Le branchement REST, la conservation durable des listes et la gestion réelle des identifiants restent à réaliser.

## Interface responsive

- Après « Enregistrer sur l’appareil », la file affiche sous chaque liste ses références et leurs quantités. La désignation accompagne les références connues, y compris lors de la consultation hors ligne.

- Dans « Listes », cocher une seule liste puis « Modifier la liste sélectionnée » pour retrouver son entrepôt, son libellé, son mode et ses articles. « Enregistrer les modifications » revient à la file. Pour un envoi ou une suppression, la fenêtre de confirmation récapitule toute la sélection et permet d’annuler.

- Pendant la saisie connectée, la référence et la quantité actualisent un aperçu du stock prévu selon le mode Ajout ou Remplacement. Hors ligne, la référence reste saisissable sans estimation de stock distant.

- Les écrans partagent les mêmes repères visuels : action principale pleine, actions secondaires à contour, champs avec bordure de focus et état réseau toujours écrit. La file d’envoi souligne les listes cochées ; les confirmations et résultats regroupent les informations dans des cartes.

- Après la synchronisation initiale, le bouton de menu dans la barre de titre donne accès à Accueil, Listes et Paramètres sur téléphone et tablette. Le bouton Retour ferme le menu ouvert.

- Adapter les écrans à la largeur disponible de la fenêtre, en portrait et en paysage. Utiliser les dp pour la disposition, les sp pour le texte et une hauteur de contenu flexible.
- Pour Connexion et Synchronisation, conserver 16 dp de marge latérale. La colonne occupe la largeur restante sur téléphone et se centre à 484 dp dès que la fenêtre atteint 516 dp.
- Garder les champs et les boutons accessibles par défilement lorsque le clavier réduit la hauteur disponible ou que le texte est agrandi. Prévoir au moins 48 dp pour les cibles tactiles.
- Pour chaque nouvel écran, vérifier le parcours sur téléphone compact (360 × 800 dp) et sur fenêtre large, puis contrôler le retour arrière et la rotation. Avec plusieurs émulateurs ouverts, sélectionner la cible avec `adb -s <numéro-de-série>`.

## Vérification

Depuis la racine sous Windows, exécuter `.\gradlew.bat :app:assembleDebug :app:testQaUnitTest`. Les tests JUnit 4 sur la JVM simulent Dolibarr pour vérifier le dépôt, les quantités, les reprises et les erreurs.

Avec un émulateur démarré, exécuter `.\gradlew.bat :app:connectedQaAndroidTest`. Les tests JUnit 4 instrumentés vérifient la persistance des listes, leur isolation par compte et le parcours de connexion. Espresso pilote les vues Android. La variante QA utilise l’identifiant `fr.dolistocks.app.qa` pour isoler ses données. Les tests de mouvement simulent le serveur et peuvent être rejoués sans modifier les stocks de recette.

Les tests JUnit reprennent le package Java du composant testé dans
`src/test/java` ou `src/androidTest/java`. Les parcours qui traversent plusieurs
écrans passent par `MainActivity` et restent dans le package de cette activité.

Avec un émulateur démarré, lancer `.\gradlew.bat :app:verifyQaCoverage` pour
exécuter les deux suites, fusionner leurs données JaCoCo et vérifier le seuil de
80 % des lignes du code Java de production. Le rapport se trouve dans
`app/build/reports/jacoco/qaCoverageReport/html/index.html`. La variante QA
utilise une API Dolibarr simulée sur la boucle locale de l’émulateur.
