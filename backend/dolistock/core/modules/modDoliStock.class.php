<?php
require_once DOL_DOCUMENT_ROOT.'/core/modules/DolibarrModules.class.php';

class modDoliStock extends DolibarrModules
{
    public function __construct($db)
    {
        $this->db = $db;
        $this->numero = 509620;
        $this->rights_class = 'dolistock';
        $this->family = 'products';
        $this->name = 'DoliStock';
        $this->description = 'Remontées des inventaires mobiles';
        $this->version = '1.0.0';
        $this->const_name = 'MAIN_MODULE_DOLISTOCK';
        $this->need_dolibarr_version = array(22, 0, 5);
        $this->depends = array('modApi', 'modStock', 'modProduct');
        $this->menu = array(array(
            'fk_menu' => 'fk_mainmenu=products', 'type' => 'left', 'titre' => 'Historique DoliStock',
            'mainmenu' => 'products', 'leftmenu' => 'dolistock', 'url' => '/dolistock/history.php',
            'langs' => '', 'position' => 100, 'enabled' => 'isModEnabled("dolistock")',
            'perms' => '$user->hasRight("dolistock", "read")', 'target' => '', 'user' => 0
        ));
        $this->rights = array(
            array(509621, 'Consulter les remontées', null, 0, 'read'),
            array(509622, 'Transmettre des inventaires', null, 0, 'submit')
        );
    }

    public function init($options = '')
    {
        if ($this->_load_tables('/dolistock/sql/') < 0) return -1;
        return $this->_init(array(), $options);
    }

    public function remove($options = '')
    {
        return $this->_remove(array(), $options);
    }
}
