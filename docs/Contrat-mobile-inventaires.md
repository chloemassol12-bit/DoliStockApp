# Envoi des inventaires mobiles

Sur SAEGD2, saisir l’URL complète `http://doli-info.iut-rodez.fr/dolibarr2026-SAEGD2/htdocs/api/index.php`. Saisir le nom d’utilisateur et le mot de passe Dolibarr. L’application appelle `POST /login` et conserve la clé reçue pour les appels suivants. La route de connexion doit être activée sur l’instance.

L’envoi utilise l’API native de Dolibarr. Chaque ligne produit un mouvement via `POST /stockmovements` pour l’identifiant du produit et celui du dépôt de la liste. Le compte doit pouvoir consulter les stocks et créer des mouvements.

- **Ajout** — La quantité saisie augmente le stock du dépôt.
- **Remplacement** — L’application lit le stock physique du produit dans ce dépôt au moment de l’envoi avec `GET /products/{id}/stock?selected_warehouse_id={depot}`. Elle transmet la différence entre le comptage et ce stock. Un écart nul valide la ligne sans créer de mouvement. Une opération concurrente entre lecture et écriture peut modifier le résultat final.
- **Reprise** — Chaque ligne conserve son UUID comme `movementcode`. Avant une écriture, le mobile recherche ce code parmi les mouvements. Une réponse perdue peut ainsi être rapprochée d’un mouvement déjà enregistré. Cette vérification côté client ne constitue pas un verrou entre deux envois simultanés.
- **Résultat** — Les lignes confirmées quittent la file. Un envoi non confirmé reste en attente. Un rejet de saisie demande une correction.

Le futur module créé avec Module Builder sera consacré à l’historisation des listes. La mise à jour des entrepôts fonctionne indépendamment de ce module.
