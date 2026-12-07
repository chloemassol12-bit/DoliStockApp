# Historique des inventaires dans Dolibarr

Le [sujet de la SAÉ](Sujet_SAE_D_DoliStocks2026-2027.pdf) précise les colonnes attendues au § 2.3 (page 4) et les livrables au § 4.2 (page 11). La cible est Dolibarr 22.0.5. Le module doit être créé dans le Générateur de module et application, puis empaqueté pour une installation sur une autre instance de même version.

## Objet proposé dans Module Builder

Créer un objet « Ligne de remontée ». Une ligne représente le résultat d’une tentative de comptage pour un article dans un dépôt. Conserver les valeurs telles qu’elles étaient lors de l’envoi pour que la consultation reste possible après un renommage ou une suppression dans le catalogue.

| Information à afficher | Donnée à conserver |
|---|---|
| Libellé de la liste | Libellé au moment de l’envoi |
| Code article ou code-barres | Valeur saisie, y compris si elle est inconnue |
| Désignation | Désignation connue lors de l’envoi, sinon valeur absente |
| Entrepôt | Dépôt du comptage, avec son identifiant s’il est connu |
| Quantité saisie | Comptage transmis par le mobile |
| Mode | Ajout ou Remplacement |
| Mise à jour effectuée | Résultat du traitement, avec motif en cas de rejet |
| Stock avant et stock après | Quantités du produit dans le dépôt concerné. Une valeur inconnue reste distincte de zéro |
| Date et heure | Date et heure d’envoi, conservées lors des synchronisations ultérieures |
| Utilisateur | Identité Dolibarr authentifiée lors de l’envoi |

Prévoir aussi l’entité Dolibarr, l’UUID de liste, l’UUID de ligne et l’identifiant du mouvement lorsqu’il existe. Rendre unique le couple entité et UUID de ligne pour permettre la reprise de l’historisation après une coupure. Une correction après rejet possède un nouvel UUID.

## Intégration à réaliser

Android applique le comptage avec l’API native de mouvements de stock. Une fois le résultat connu, une opération REST distincte transmet les données historiques. Il faut également transmettre les rejets locaux, qui ne produisent aucun mouvement Dolibarr. Une panne de l’historisation après une écriture confirmée doit laisser une entrée à transmettre dans une file persistante dédiée. Sa reprise doit uniquement enregistrer l’historique.

Pour les mouvements réussis, rapprocher la ligne par identifiant de mouvement. Vérifier la disponibilité des stocks avant et après sur l’instance de recette. Une relecture tardive du stock courant peut inclure des opérations ultérieures. Un délai réseau sans confirmation reste un résultat à rapprocher. Le traitement d’un remplacement déjà au bon niveau doit être convenu avant de figer le sens du champ « Mise à jour effectuée ».

## Recette dans Dolibarr

1. Générer l’objet et la liste depuis Module Builder. Vérifier les droits de consultation et d’alimentation séparément avec un administrateur et un magasinier.
2. Afficher les colonnes du § 2.3 et tester les filtres par libellé, dépôt, utilisateur, période et résultat.
3. Vérifier un ajout réussi, un remplacement réussi et une référence inconnue saisie hors ligne. Contrôler le libellé, le dépôt, les quantités, la date d’envoi et l’utilisateur.
4. Rejouer une transmission d’historique et vérifier qu’elle ne crée ni seconde entrée ni mouvement de stock.
5. Générer le ZIP, puis tester installation et désinstallation sur une seconde instance 22.0.5. Préparer les manuels d’installation, d’utilisation et de création d’un exemple à six champs de types différents, ainsi que l’analyse critique du générateur demandée au § 4.2.

L’archive locale `backend/module_dolistock-1.0.0.zip` contient une API qui crée des mouvements de stock. Sa page d’historique ne sélectionne pas toutes les colonnes exigées. Elle ne constitue pas le paquet de recette de ce module.
