<?php
require_once __DIR__.'/../../main.inc.php';

if (!isModEnabled('dolistock') || $user->socid || !$user->hasRight('dolistock', 'read')) accessforbidden();
$status = GETPOST('status', 'alpha');
$label = GETPOST('label', 'alphanohtml');
$page = max(0, GETPOSTINT('page'));
$limit = 50;
$sql = 'SELECT sent_at,label,warehouse_id,article_code,quantity,status,reason,fk_user FROM '
    .MAIN_DB_PREFIX.'dolistock_line WHERE entity='.(int) $conf->entity;
if (in_array($status, array('ok', 'error'), true)) $sql .= " AND status='".$db->escape($status)."'";
if ($label !== '') $sql .= " AND label LIKE '%".$db->escape($label)."%'";
$sql .= ' ORDER BY sent_at DESC,rowid DESC'.$db->plimit($limit + 1, $page * $limit);
$result = $db->query($sql);
llxHeader('', 'Historique DoliStock');
print load_fiche_titre('Historique des remontées DoliStock');
print '<form method="get"><label>Libellé <input name="label" value="'.dol_escape_htmltag($label).'"></label> ';
print '<label>Résultat <select name="status">';
foreach (array('' => 'Tous', 'ok' => 'Traité', 'error' => 'En erreur') as $value => $title) {
    print '<option value="'.$value.'"'.($status === $value ? ' selected' : '').'>'.$title.'</option>';
}
print '</select></label> <button type="submit">Filtrer</button></form>';
if (!$result) {
    dol_print_error($db);
} else {
    print '<table class="liste centpercent"><tr class="liste_titre">';
    foreach (array('Date d’envoi', 'Libellé', 'Dépôt (ID)', 'Article', 'Quantité', 'Résultat', 'Motif', 'Utilisateur (ID)') as $title) {
        print '<th>'.$title.'</th>';
    }
    print '</tr>';
    for ($i = 0; $i < $limit && ($row = $db->fetch_object($result)); $i++) {
        print '<tr class="oddeven">';
        foreach ((array) $row as $value) print '<td>'.dol_escape_htmltag((string) $value).'</td>';
        print '</tr>';
    }
    print '</table>';
    foreach (array($page - 1 => 'Précédent', $page + 1 => 'Suivant') as $next => $title) {
        if ($next < 0 || ($next > $page && $db->num_rows($result) <= $limit)) continue;
        $query = http_build_query(array('label' => $label, 'status' => $status, 'page' => $next));
        print '<a href="?'.dol_escape_htmltag($query).'">'.$title.'</a> ';
    }
}
llxFooter();
$db->close();
