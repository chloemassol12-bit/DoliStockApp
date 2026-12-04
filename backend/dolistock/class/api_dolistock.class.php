<?php
use Luracast\Restler\RestException;

require_once DOL_DOCUMENT_ROOT.'/product/stock/class/mouvementstock.class.php';

class DoliStock extends DolibarrApi
{
    /** @var DoliDB */
    private $database;

    public function __construct()
    {
        global $db;
        $this->database = $db;
    }

    /**
     * Transmettre un lot de lignes d'une même liste.
     * @param array $request_data Corps JSON
     * @return array Résultats définitifs par UUID
     * @url POST /inventaires
     */
    public function submit($request_data = null)
    {
        $user = DolibarrApiAccess::$user;
        if (!isModEnabled('dolistock') || $user->socid || !$user->hasRight('dolistock', 'submit')
            || !$user->hasRight('stock', 'creer') || !$user->hasRight('stock', 'lire')
            || !$user->hasRight('produit', 'lire')) {
            throw new RestException(403);
        }
        $list = $request_data;
        if (!$this->uuid($list['uuid'] ?? null) || !$this->validText($list['libelle'] ?? null, 255)
            || !is_int($list['entrepotId'] ?? null) || $list['entrepotId'] <= 0
            || !in_array($list['mode'] ?? null, array('AJOUT', 'REMPLACEMENT'), true)
            || !is_array($list['lignes'] ?? null) || count($list['lignes']) < 1 || count($list['lignes']) > 100) {
            throw new RestException(422, 'En-tête invalide ou lot hors limites (1 à 100 lignes)');
        }
        foreach ($list['lignes'] as $line) {
            if (!$this->uuid($line['uuid'] ?? null) || !$this->validText($line['code'] ?? null, 128)
                || !is_int($line['qte'] ?? null) || $line['qte'] < 0 || $line['qte'] > 2147483647) {
                throw new RestException(422, 'Ligne invalide');
            }
        }
        $results = array();
        foreach ($list['lignes'] as $line) {
            $results[] = $this->processLine($list, $line, $user);
        }
        return $results;
    }

    private function uuid($value)
    {
        return is_string($value) && preg_match('/^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/iD', $value);
    }

    private function validText($value, $limit)
    {
        return is_string($value) && trim($value) !== '' && dol_strlen($value) <= $limit;
    }

    private function quote($value)
    {
        return "'".$this->database->escape($value)."'";
    }

    private function query($sql)
    {
        $result = $this->database->query($sql);
        if (!$result) throw new RestException(503, 'Base indisponible, reprendre avec les mêmes UUID');
        return $result;
    }

    private function processLine($list, $line, $user)
    {
        global $conf;
        $db = $this->database;
        $entity = (int) $conf->entity;
        $warehouse = (int) $list['entrepotId'];
        $quantity = (int) $line['qte'];
        $code = $this->quote($line['code']);
        $table = MAIN_DB_PREFIX.'dolistock_line';
        $uuid = $this->quote(strtolower($line['uuid']));
        $hash = hash('sha256', json_encode(array($user->id, $list['uuid'], $list['libelle'], $warehouse,
            $list['mode'], $line['code'], $quantity)));
        $where = "entity=$entity AND line_uuid=$uuid";
        $db->begin();
        try {
            // Le verrou unique sérialise aussi deux requêtes simultanées portant le même UUID.
            $this->query("INSERT INTO $table (entity,list_uuid,line_uuid,payload_hash,fk_user,sent_at,label,
                warehouse_id,mode,article_code,quantity,status) VALUES ($entity,".$this->quote($list['uuid']).",
                $uuid,".$this->quote($hash).",".(int) $user->id.",".$this->quote($db->idate(dol_now())).","
                .$this->quote($list['libelle']).",$warehouse,".$this->quote($list['mode']).",$code,$quantity,'pending')
                ON DUPLICATE KEY UPDATE line_uuid=VALUES(line_uuid)");
            $row = $db->fetch_object($this->query("SELECT * FROM $table WHERE $where FOR UPDATE"));
            if ($row->payload_hash !== $hash) throw new RestException(409, 'UUID déjà associé à une autre saisie');
            if ($row->status === 'pending') {
                $depot = $db->fetch_object($this->query("SELECT rowid FROM ".MAIN_DB_PREFIX."entrepot
                    WHERE entity=$entity AND rowid=$warehouse AND statut=1 FOR UPDATE"));
                $products = $this->query("SELECT rowid,tobatch FROM ".MAIN_DB_PREFIX."product
                    WHERE entity=$entity AND fk_product_type=0 AND (ref=$code OR barcode=$code) FOR UPDATE");
                $product = $db->fetch_object($products);
                $reason = '';
                if (!$depot) $reason = 'Entrepôt absent ou fermé';
                elseif (!$product) $reason = 'Article introuvable';
                elseif ($db->num_rows($products) > 1) $reason = 'Code ambigu';
                elseif ($product->tobatch) $reason = 'Lot ou numéro de série requis';
                $movementId = 0;
                if ($reason === '') {
                    $productId = (int) $product->rowid;
                    $stock = $db->fetch_object($this->query("SELECT reel FROM ".MAIN_DB_PREFIX."product_stock
                        WHERE fk_product=$productId AND fk_entrepot=$warehouse FOR UPDATE"));
                    $delta = $list['mode'] === 'AJOUT' ? $quantity : $quantity - (float) ($stock->reel ?? 0);
                    if ($delta != 0) {
                        $movement = new MouvementStock($db);
                        if ($movement->_create($user, $productId, $warehouse, $delta, $delta > 0 ? 3 : 2,
                            0, $list['libelle'], $list['uuid']) <= 0) {
                            throw new RestException(503, 'Mouvement non confirmé');
                        }
                        $movementId = (int) $movement->id;
                    }
                }
                $row->status = $reason === '' ? 'ok' : 'error';
                $row->reason = $reason;
                $row->movement_id = $movementId;
                $this->query("UPDATE $table SET status=".$this->quote($row->status).",reason=".$this->quote($reason)
                    .",movement_id=$movementId WHERE $where");
            }
            if (!$db->commit()) throw new RestException(503, 'Validation non confirmée');
            return array('uuid' => $line['uuid'], 'status' => $row->status, 'reason' => $row->reason,
                'movementId' => (int) $row->movement_id, 'sentAt' => $row->sent_at);
        } catch (Throwable $failure) {
            $db->rollback();
            throw $failure;
        }
    }
}
