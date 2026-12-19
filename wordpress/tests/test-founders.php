<?php
namespace MarketSalesStripe { function record_key($uid){return 'stripe_'.$uid;} }
namespace MarketSalesSubscriptions {
    function matches($doc,$marker,$premium,$expiry){return $doc['marker']===$marker && $doc['premium']===$premium && $doc['expiry']===$expiry;}
}
namespace {
// Pure policy tests, no WordPress server, no credentials, no network.
define('ABSPATH',__DIR__.'/');
function add_action(...$a){}
function add_filter(...$a){}
function register_activation_hook(...$a){}
function register_deactivation_hook(...$a){}
function is_email($s){return filter_var($s,FILTER_VALIDATE_EMAIL)!==false;}
function get_option($k,$d=false){return $GLOBALS['opts'][$k]??$d;}
require __DIR__.'/../market-sales-founders/market-sales-founders.php';
use function MarketSalesFounders\expiry_3months;
use function MarketSalesFounders\target;
use function MarketSalesFounders\email_normalize;
use function MarketSalesFounders\reserved_email;
use function MarketSalesFounders\billing_exists;
function assert_same($got,$expected,$label){
    if($got!==$expected){fwrite(STDERR,$label.': '.var_export($got,true).' != '.var_export($expected,true)."\n");exit(1);}
    echo "OK: $label\n";
}
$tz=new DateTimeZone('Europe/Madrid');
$start=(new DateTimeImmutable('2026-12-19 15:00:00',$tz))->getTimestamp();
$end=expiry_3months($start,$tz);
assert_same((new DateTimeImmutable('@'.$end))->setTimezone($tz)->format('Y-m-d H:i:s'),'2027-03-19 15:00:00','Tres meses calendario');
$jan=(new DateTimeImmutable('2027-01-31 16:00:00',$tz))->getTimestamp();
assert_same((new DateTimeImmutable('@'.expiry_3months($jan,$tz)))->setTimezone($tz)->format('Y-m-d H:i:s'),'2027-04-30 16:00:00','Fin de mes y cambio horario');
$nov=(new DateTimeImmutable('2027-11-30 08:00:00',$tz))->getTimestamp();
assert_same((new DateTimeImmutable('@'.expiry_3months($nov,$tz)))->setTimezone($tz)->format('Y-m-d H:i:s'),'2028-02-29 08:00:00','Febrero bisiesto');
$none=['stage'=>'none','expires'=>0];
$testing=['phase'=>'testing','start'=>0,'end'=>0];
$prod=['phase'=>'production','start'=>$start,'end'=>$end];
assert_same(target(['phase'=>'idle'],'approved',$start),$none,'Sin fase no hay derecho');
assert_same(target($testing,'requested',$start),$none,'Solicitud no concede Premium');
assert_same(target($testing,'approved',$start),['stage'=>'testing','expires'=>$start+604800],'Prueba aprobada');
assert_same(target($testing,'validated',$start+1000),['stage'=>'testing','expires'=>$start+1000+604800],'Prueba renovable');
assert_same(target($testing,'withdrawn',$start),$none,'Retirada');
assert_same(target($prod,'approved',$start),$none,'No validado no recibe campaña final');
assert_same(target($prod,'validated',$start-1),$none,'No anticipar lanzamiento');
assert_same(target($prod,'validated',$start),['stage'=>'production','expires'=>$end],'Lanzamiento');
assert_same(target($prod,'validated',$start+86400),['stage'=>'production','expires'=>$end],'Misma caducidad en registro tardío');
assert_same(target($prod,'validated',$end),$none,'Caducidad exacta');
assert_same(target($prod,'withdrawn',$start),$none,'Retirada tras lanzamiento');
assert_same(email_normalize('  Prueba+Uno@GMAIL.COM '),'prueba+uno@gmail.com','Correo normalizado sin suprimir alias');
assert_same(email_normalize('no-es-correo'),'','Correo inválido');
assert_same(reserved_email('test@example.com'),true,'Excluir ejemplo');
assert_same((bool)reserved_email('test@artesanos.es'),false,'Dominio real permitido');
assert_same(billing_exists('uid1',['fields'=>[]]),false,'Sin datos de facturación');
$GLOBALS['opts']['stripe_uid1']=['state'=>'creating'];
assert_same(billing_exists('uid1',['fields'=>[]]),true,'Protege checkout pendiente');
unset($GLOBALS['opts']['stripe_uid1']);
assert_same(billing_exists('uid1',['fields'=>['mscSubscriptionStatus'=>['stringValue'=>'active']]]),true,'Protege suscripción existente');
$row=(object)['grant_marker'=>'own','grant_expiry'=>$end];
assert_same(\MarketSalesFounders\owns($row,['marker'=>'own','premium'=>true,'expiry'=>$end]),true,'Reconoce derecho propio');
assert_same(\MarketSalesFounders\owns($row,['marker'=>'other','premium'=>true,'expiry'=>$end]),false,'No revoca otro origen');
assert_same(\MarketSalesFounders\owns($row,['marker'=>'own','premium'=>true,'expiry'=>$end+1]),false,'No revoca vigencia ajena');
echo "Pruebas de política completadas. No se conectó a Firebase.\n";
}
