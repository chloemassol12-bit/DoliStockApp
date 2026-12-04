# Backend DoliStock

Le module cible Dolibarr 22.0.5 sur MySQL ou MariaDB avec InnoDB. Les sources du module sont dans `dolistock/`.

## Installation de recette

Depuis la racine du dépôt, exécuter `git archive --format=zip --prefix=dolistock/ --output=module_dolistock-1.0.0.zip HEAD:backend/dolistock`. Installer cette archive dans la rubrique de déploiement des modules externes. Activer Produits, Stocks, API REST et DoliStock. Vérifier la disponibilité des identifiants de module et de droits 509620 à 509622 sur l’instance cible.

Accorder au compte mobile les droits de lecture des produits et des stocks, de création de mouvements et de transmission DoliStock. Accorder la consultation DoliStock aux utilisateurs de l’historique. Celui-ci est accessible sur `custom/dolistock/history.php`. La désactivation conserve la table d’audit.

## Envoyer un inventaire

Envoyer un POST HTTPS à `/api/index.php/dolistock/inventaires` avec un corps JSON et la clé utilisateur dans l’en-tête `DOLAPIKEY`.

```json
{
  "uuid": "ec37ac28-417b-4ca6-9751-9c0092b816dc",
  "libelle": "Inventaire Rodez",
  "entrepotId": 2,
  "mode": "REMPLACEMENT",
  "lignes": [
    {"uuid": "9983305f-984a-4620-813f-6da8794503aa", "code": "ART001", "qte": 9}
  ]
}
```

Utiliser le même UUID de liste pour les lots successifs, jusqu’à 100 lignes par appel. Chaque ligne possède son propre UUID. En cas de coupure, renvoyer le même contenu avec les mêmes identifiants. Le serveur conserve la date du premier traitement de chaque ligne. Une correction après un rejet définitif nécessite un nouvel UUID de ligne. Seules les lignes dont le résultat est confirmé peuvent quitter la file mobile.

## Recette sur une instance isolée

1. Préparer un produit de test à 12 unités et vérifier que le remplacement par 9 génère un mouvement de −3. Rejouer le même JSON et vérifier que le mouvement et la date restent identiques.
2. Envoyer un ajout de 2 avec de nouveaux UUID et vérifier le stock de 11. Tester un remplacement par 11, puis par zéro.
3. Envoyer un lot mêlant un code inconnu et un code valide. Vérifier les deux résultats et filtrer l’historique par erreur.
4. Envoyer simultanément deux lots avec la même ligne. Vérifier l’unicité du mouvement. Réutiliser ensuite l’UUID avec une autre quantité et vérifier le conflit HTTP 409.
5. Contrôler le refus avec un compte sans droits et l’isolation entre entités. Installer l’archive sur une seconde instance et vérifier la désactivation puis la réactivation.
