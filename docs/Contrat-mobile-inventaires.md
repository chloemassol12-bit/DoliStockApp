# Intégration de l’application avec Module Builder

Sur SAEGD2, saisir l’URL complète `http://doli-info.iut-rodez.fr/dolibarr2026-SAEGD2/htdocs/api/index.php`. Pour utiliser une clé existante, laisser le nom d’utilisateur vide et saisir la clé dans le champ secret. Avec un identifiant et un mot de passe, la route de connexion Dolibarr doit être activée. Le mode de démonstration reste accessible avec un formulaire vide.

## Contrat proposé pour la remontée

Le client appelle `POST /dolistock/inventaires` relativement à cette URL avec l’en-tête `DOLAPIKEY`. Ce contrat doit être confirmé lors de la création du module dans Module Builder.

```json
{
  "uuid": "8ae6ce8e-cbe5-4e31-b6f7-14fb978b9a91",
  "libelle": "Comptage vendredi",
  "entrepotId": 2,
  "mode": "REMPLACEMENT",
  "lignes": [
    {"uuid": "d5957b24-23de-498f-bfb4-828c93d9aa81", "code": "ART001", "qte": 4}
  ]
}
```

Le mode vaut `AJOUT` ou `REMPLACEMENT`. Un appel contient au plus 100 lignes. Le serveur doit enregistrer atomiquement le résultat et le mouvement associé et rendre le même résultat lorsqu’une ligne est rejouée avec le même UUID.

Une réponse HTTP 2xx contient exactement un résultat par ligne. `ok` signifie que le traitement est confirmé. `error` est un rejet définitif historisé côté ERP et accompagné d’un champ `reason`.

```json
[{"uuid":"d5957b24-23de-498f-bfb4-828c93d9aa81","status":"ok"}]
```

Une réponse incomplète, une coupure ou une erreur HTTP laisse le lot en attente. Le client reprend à la demande de l’utilisateur. Seules les lignes `ok` quittent la file locale. Une ligne rejetée reste visible avec son motif et doit être corrigée avant un nouvel envoi. Une correction reçoit un nouvel UUID. La quantité affichée pendant la saisie provient de la dernière synchronisation. Pour le camion, le comptage en mode Remplacement est la quantité cible, zéro compris. Le serveur calcule l’écart au moment de l’envoi sans demander de confirmation liée aux réceptions. En mode Ajout, la quantité minimale reste un.

## Vérification sur tablette

1. Se connecter avec le compte de recette, synchroniser puis comparer les références et les dépôts avec Dolibarr.
2. En mode hors ligne, enregistrer deux listes. Fermer puis rouvrir l’application, retrouver les listes et corriger une quantité.
3. Une fois la route disponible, envoyer une liste sur un dépôt de test. Comparer les résultats affichés au journal ERP et au stock du produit.
4. Interrompre la réponse après traitement serveur et rejouer le lot pour vérifier l’unicité du mouvement.
