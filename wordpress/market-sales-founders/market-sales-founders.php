<?php
/**
 * Plugin Name: Market Sales — Artesanos Fundadores
 * Description: Gestión de probadores y Premium de cortesía en dos fases, con verificación Firebase y auditoría.
 * Version: 1.0.0
 * Requires PHP: 7.4
 * Author: Nusky Software
 */
namespace MarketSalesFounders;
if (!defined('ABSPATH')) exit;
const VERSION = '1.0.0';
const JOB = 'msc_founders_tick_v1';
const MANUAL = 'msc_founders_manual_tick_v1';
const FORM_ID = 3;
const LEASE = 604800; // prueba: 7 días renovables mientras siga abierta
const RENEW = 172800;
const DAY = 86400;
const SCHEMA = 'msc_founders_schema_v1';
const CURSOR = 'msc_founders_fluent_cursor_v1';

function table() { global $wpdb; return $wpdb->prefix.'msc_founders_v1'; }
function valid_env($env) { return in_array($env, ['test','live'], true); }
function config_key($env) { return 'msc_founders_config_v1_'.$env; }
function config($env) {
    $v = get_option(config_key($env), []);
    return array_merge(['phase'=>'idle','paused'=>true,'start'=>0,'end'=>0], is_array($v)?$v:[]);
}
function save_config($env,$v) {
    if (!update_option(config_key($env),$v,false) && get_option(config_key($env))!==$v)
        throw new \RuntimeException('No se pudo guardar la fase.');
}
function cron_interval($s) { $s['msc_founders_5min']=['interval'=>300,'display'=>'Market Sales Fundadores: 5 minutos']; return $s; }
add_filter('cron_schedules', __NAMESPACE__.'\\cron_interval');
function install() {
    global $wpdb;
    require_once ABSPATH.'wp-admin/includes/upgrade.php';
    $t=table(); $charset=$wpdb->get_charset_collate();
    dbDelta("CREATE TABLE $t (
      id bigint unsigned NOT NULL AUTO_INCREMENT,
      environment varchar(8) NOT NULL,
      email varchar(254) NOT NULL,
      email_hash char(64) NOT NULL,
      uid varchar(128) DEFAULT NULL,
      source_id bigint unsigned NOT NULL DEFAULT 0,
      status varchar(16) NOT NULL DEFAULT 'requested',
      created_at bigint unsigned NOT NULL DEFAULT 0,
      approved_at bigint unsigned NOT NULL DEFAULT 0,
      validated_at bigint unsigned NOT NULL DEFAULT 0,
      actor bigint unsigned NOT NULL DEFAULT 0,
      grant_marker varchar(64) NOT NULL DEFAULT '',
      grant_expiry bigint unsigned NOT NULL DEFAULT 0,
      grant_stage varchar(16) NOT NULL DEFAULT '',
      attempt_marker varchar(64) NOT NULL DEFAULT '',
      attempt_expiry bigint unsigned NOT NULL DEFAULT 0,
      attempt_stage varchar(16) NOT NULL DEFAULT '',
      attempt_event bigint unsigned NOT NULL DEFAULT 0,
      result varchar(32) NOT NULL DEFAULT '',
      detail varchar(240) NOT NULL DEFAULT '',
      next_check bigint unsigned NOT NULL DEFAULT 0,
      updated_at bigint unsigned NOT NULL DEFAULT 0,
      PRIMARY KEY  (id),
      UNIQUE KEY environment_email (environment,email_hash),
      UNIQUE KEY environment_uid (environment,uid),
      KEY due (environment,status,next_check)
    ) $charset;");
    if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s',$wpdb->esc_like($t)))!==$t) return;
    update_option(SCHEMA,VERSION,false);
    if (!wp_next_scheduled(JOB)) wp_schedule_event(time()+60,'msc_founders_5min',JOB);
}
register_activation_hook(__FILE__, __NAMESPACE__.'\\install');
register_deactivation_hook(__FILE__, function(){ wp_clear_scheduled_hook(JOB); wp_clear_scheduled_hook(MANUAL); });
add_action('admin_init',function(){ if(current_user_can('manage_options')&&get_option(SCHEMA)!==VERSION) install(); });

function email_normalize($email) {
    if (!is_string($email)) return '';
    $email=strtolower(trim($email));
    if (strlen($email)>254 || !is_email($email)) return '';
    return $email;
}
function reserved_email($email) {
    $domain=substr(strrchr($email,'@')?:'',1);
    return in_array($domain,['example.com','example.net','example.org','localhost'],true)
        || preg_match('/\.(invalid|test|localhost)$/D',$domain);
}
function expiry_3months($start,\DateTimeZone $tz) {
    $d=(new \DateTimeImmutable('@'.$start))->setTimezone($tz);
    $first=$d->modify('first day of this month')->modify('+3 months');
    return $first->setDate((int)$first->format('Y'),(int)$first->format('m'),min((int)$d->format('d'),(int)$first->format('t')))->getTimestamp();
}
function target($cfg,$status,$now) {
    if ($status==='withdrawn') return ['stage'=>'none','expires'=>0];
    if (!in_array($status,['approved','validated'],true)) return ['stage'=>'none','expires'=>0];
    if ($cfg['phase']==='testing') return ['stage'=>'testing','expires'=>$now+LEASE];
    if ($cfg['phase']==='production' && $status==='validated' && $cfg['start']<=$now && $cfg['end']>$now)
        return ['stage'=>'production','expires'=>(int)$cfg['end']];
    return ['stage'=>'none','expires'=>0];
}
function camp_lock($env,$fn) {
    global $wpdb;
    $name='msc_fnd_'.substr(hash('sha256',$wpdb->prefix.$env),0,40);
    if ((string)$wpdb->get_var($wpdb->prepare('SELECT GET_LOCK(%s,0)',$name))!=='1') throw new \RuntimeException('Otra operación en curso; vuelve a intentarlo.');
    try { return $fn(); } finally { $wpdb->get_var($wpdb->prepare('SELECT RELEASE_LOCK(%s)',$name)); }
}
function row_get($env,$id) {
    global $wpdb; return $wpdb->get_row($wpdb->prepare('SELECT * FROM '.table().' WHERE environment=%s AND id=%d',$env,$id));
}
function row_set($row,$values) {
    global $wpdb; $values['updated_at']=time();
    if ($wpdb->update(table(),$values,['id'=>(int)$row->id,'environment'=>$row->environment])===false)
        throw new \RuntimeException('No se pudo guardar el registro; revisar antes de repetir.');
    foreach($values as $k=>$v) $row->$k=$v;
}
function add_request($env,$email,$source=0) {
    global $wpdb;
    $email=email_normalize($email);
    if(!$email || ($env==='live' && reserved_email($email))) return false;
    $t=table();$now=time();
    $ok=$wpdb->query($wpdb->prepare("INSERT INTO $t (environment,email,email_hash,source_id,status,created_at,updated_at)
      VALUES (%s,%s,%s,%d,'requested',%d,%d) ON DUPLICATE KEY UPDATE id=id",
      $env,$email,hash('sha256',$email),$source,$now,$now));
    if($ok===false) throw new \RuntimeException('No se pudo guardar la solicitud.');
    return $ok===1;
}
function import_form() {
    global $wpdb;
    // Solo lectura de Fluent Forms. La recepción no concede derechos.
    $source=$wpdb->prefix.'fluentform_submissions';
    if($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s',$wpdb->esc_like($source)))!==$source)
        throw new \RuntimeException('Formulario no disponible.');
    $cursor=(int)get_option(CURSOR,0);
    $rows=$wpdb->get_results($wpdb->prepare("SELECT id,response,status FROM $source WHERE form_id=%d AND id>%d ORDER BY id ASC LIMIT 100",FORM_ID,$cursor));
    if($wpdb->last_error) throw new \RuntimeException('No se pudo consultar Fluent Forms.');
    $count=0;
    foreach($rows?:[] as $r) {
        if(!in_array(strtolower((string)$r->status),['spam','trash','trashed','deleted'],true)) {
            $data=json_decode($r->response,true);
            if(is_array($data)&&add_request('live',$data['email']??'',(int)$r->id)) $count++;
        }
        $cursor=(int)$r->id;
    }
    if(!update_option(CURSOR,$cursor,false) && (int)get_option(CURSOR,0)!==$cursor)
        throw new \RuntimeException('No se pudo guardar el avance de importación.');
    return $count;
}
function dependencies() {
    foreach(['with_environment','project_id','credentials','live_enabled','production_project_matches','allowed','locked','get_doc','fields','matches','pending','reconcile','add_event','apply_event','request','base'] as $f)
        if(!function_exists('MarketSalesSubscriptions\\'.$f)) return false;
    foreach(['token','auth_api','case_key'] as $f) if(!function_exists('MarketSalesUsers\\'.$f)) return false;
    if(!function_exists('MarketSalesStripe\\record_key')) return false;
    return defined('MarketSalesSubscriptions\\VERSION') && version_compare(constant('MarketSalesSubscriptions\\VERSION'),'0.2.5','>=');
}
function ready($env) {
    if(!dependencies()) return false;
    return \MarketSalesSubscriptions\with_environment($env,function()use($env){
        $p=\MarketSalesSubscriptions\project_id();
        if($env==='live') return $p==='market-sales-release' && \MarketSalesSubscriptions\live_enabled() && \MarketSalesSubscriptions\production_project_matches();
        return defined('MarketSalesSubscriptions\\PROJECT') && $p===constant('MarketSalesSubscriptions\\PROJECT') && $p!=='market-sales-release';
    });
}
function note($row,$result,$detail,$delay=3600) {
    row_set($row,['result'=>$result,'detail'=>$detail,'next_check'=>time()+$delay]);
}
function auth_lookup($token,$project,$row) {
    $response=\MarketSalesUsers\auth_api($token,$project,'lookup',['email'=>[$row->email]]);
    $users=$response['users']??[];
    if(!is_array($users)||count($users)>1) throw new \RuntimeException('Identidad ambigua.');
    if(!$users) return null;
    $u=$users[0];$uid=$u['localId']??'';
    if(!is_string($uid)||!preg_match('/\A[A-Za-z0-9_-]{1,128}\z/D',$uid)||email_normalize($u['email']??'')!==$row->email)
        throw new \RuntimeException('Identidad no coincidente.');
    return $u;
}
function remote_profile($uid,$token) {
    $mask=['esPremium','mscPremiumExpiresAt','mscPremiumOperation','mscSubscriptionStatus','mscSubscriptionCurrentPeriodEnd','mscSubscriptionCancelAtPeriodEnd'];
    $q=implode('&',array_map(function($f){return 'mask.fieldPaths='.rawurlencode($f);},$mask));
    return \MarketSalesSubscriptions\request('GET',\MarketSalesSubscriptions\base().'/'.rawurlencode($uid).'?'.$q,$token);
}
function billing_exists($uid,$doc) {
    // Conservador: cualquier expediente de Stripe (incluidos pendientes/anteriores)
    // queda fuera de esta automatización. No inicia ni cancela suscripciones.
    if(get_option(\MarketSalesStripe\record_key($uid),false)!==false) return true;
    $f=$doc['fields']??[];
    $s=$f['mscSubscriptionStatus']['stringValue']??'';
    return $s!=='' || !empty($f['mscSubscriptionCurrentPeriodEnd']) || !empty($f['mscSubscriptionCancelAtPeriodEnd']['booleanValue']);
}
function deletion_exists($project,$uid) {
    $c=get_option(\MarketSalesUsers\case_key($project,$uid),false);
    return is_array($c) && ($c['state']??'')!=='deleted';
}
function owns($row,$doc) {
    return $row->grant_marker!=='' && \MarketSalesSubscriptions\matches($doc,$row->grant_marker,true,(int)$row->grant_expiry);
}
function clear_owned($row) {
    row_set($row,['grant_marker'=>'','grant_expiry'=>0,'grant_stage'=>'']);
}
function finalize_attempt($row,$doc) {
    $premium=$row->attempt_stage!=='none';
    $expiry=$premium?(int)$row->attempt_expiry:0;
    if(!\MarketSalesSubscriptions\matches($doc,$row->attempt_marker,$premium,$expiry)) return false;
    $p=\MarketSalesSubscriptions\pending($row->uid);
    if($p) {
        if($p->marker!==$row->attempt_marker || (int)$p->id!==(int)$row->attempt_event) return false;
        $ok=\MarketSalesSubscriptions\reconcile($row->uid);
        if(is_wp_error($ok)||$ok!==true) return false;
    }
    row_set($row,[
        'grant_marker'=>$premium?$row->attempt_marker:'',
        'grant_expiry'=>$expiry, 'grant_stage'=>$premium?$row->attempt_stage:'',
        'attempt_marker'=>'','attempt_expiry'=>0,'attempt_stage'=>'','attempt_event'=>0,
        'result'=>$premium?'active':'ended','detail'=>$premium?'Premium confirmado en Firebase.':'Fin de derechos de esta campaña confirmado.',
        'next_check'=>time()+($premium?3600:DAY)
    ]);
    return true;
}
function apply($row,$doc,$token,$desired) {
    $premium=$desired['stage']!=='none';
    if($premium && $desired['expires']<=time()){note($row,'waiting','Vigencia ya finalizada; se revisará el estado.',60);return;}
    $e=\MarketSalesSubscriptions\add_event($row->uid,$premium?'grant':'revoke',$premium?$desired['expires']:0,
        $premium?'Artesanos Fundadores / '.$desired['stage']:'Artesanos Fundadores / fin de promoción',get_current_user_id());
    if(is_wp_error($e)) { note($row,'review','No se pudo crear la auditoría de suscripciones.',DAY);return; }
    // Guardar marcador antes de la escritura remota. Una caída no autoriza reenvíos ciegos.
    row_set($row,['attempt_marker'=>$e->marker,'attempt_expiry'=>$premium?$desired['expires']:0,
        'attempt_stage'=>$desired['stage'],'attempt_event'=>$e->id,'result'=>'applying','detail'=>'Operación reservada en auditoría.','next_check'=>time()+600]);
    $ok=\MarketSalesSubscriptions\apply_event($e,$token,$doc);
    if(is_wp_error($ok)||$ok!==true){note($row,'review','Escritura sin confirmar: se comprobará por lectura, sin repetirla.',3600);return;}
    $after=remote_profile($row->uid,$token);
    if(is_wp_error($after)||!finalize_attempt($row,$after)) note($row,'review','Auditoría pendiente de verificación por lectura.',3600);
}
function process($env,$id) {
    return camp_lock($env,function()use($env,$id){
        $cfg=config($env);$row=row_get($env,$id);
        if(!$row||$cfg['paused']||!in_array($row->status,['approved','validated','withdrawn'],true)) return;
        $desired=target($cfg,$row->status,time());
        if($row->uid===null && $desired['stage']==='none' && $row->attempt_marker==='') {note($row,'ended','Sin derechos pendientes.',DAY);return;}
        if(!ready($env)){note($row,'waiting','Dependencias o entorno no habilitados.',3600);return;}
        return \MarketSalesSubscriptions\with_environment($env,function()use($env,$cfg,$row,$desired){
            $project=\MarketSalesSubscriptions\project_id();
            $token=\MarketSalesUsers\token($project);
            if($row->uid!==null){
                $case=get_option(\MarketSalesUsers\case_key($project,$row->uid),false);
                if(is_array($case)&&($case['state']??'')==='deleted'){
                    row_set($row,['status'=>'withdrawn','grant_marker'=>'','grant_expiry'=>0,'grant_stage'=>'',
                        'attempt_marker'=>'','attempt_expiry'=>0,'attempt_stage'=>'','attempt_event'=>0]);
                    note($row,'ended','Eliminación de cuenta confirmada; retira este registro y las solicitudes del formulario.',DAY);return;
                }
            }
            $u=auth_lookup($token,$project,$row);
            if($u===null){
                // Nunca reasignar una concesión anterior a una cuenta nueva con igual correo.
                note($row,$row->uid===null?'waiting':'review',$row->uid===null?'Esperando registro de la cuenta.':'Cuenta no localizada; requiere revisión.',3600);return;
            }
            $uid=$u['localId'];
            if($row->uid!==null && $row->uid!==$uid){note($row,'review','UID cambiado: no se reasigna la promoción.',DAY);return;}
            if(($u['emailVerified']??false)!==true || !empty($u['disabled'])) {note($row,'waiting','Cuenta sin correo verificado o bloqueada.',3600);return;}
            if(!\MarketSalesSubscriptions\allowed($uid)){note($row,'waiting','Cuenta o entorno sin autorización de escritura.',3600);return;}
            $result=\MarketSalesSubscriptions\locked($uid,function()use($row,$uid,$project,$token,$desired){
                // Revalidar identidad bajo el mismo bloqueo usado por facturación y borrado.
                $u=auth_lookup($token,$project,$row);
                if(!$u||$u['localId']!==$uid||($u['emailVerified']??false)!==true||!empty($u['disabled'])||deletion_exists($project,$uid)){
                    note($row,'waiting','Identidad no verificada, bloqueada o en proceso de eliminación.',3600);return;
                }
                $doc=remote_profile($uid,$token);
                if(is_wp_error($doc)){note($row,'waiting','Esperando perfil de aplicación o conexión a Firebase.',3600);return;}
                $f=\MarketSalesSubscriptions\fields($doc);
                if(!is_bool($f['premium'])||empty($doc['updateTime'])){note($row,'review','Perfil no válido para una operación segura.',DAY);return;}
                if($row->uid===null) row_set($row,['uid'=>$uid]);
                if($row->attempt_marker!==''){
                    if(!finalize_attempt($row,$doc)) note($row,'review','Operación anterior no coincide: no se reenvía ni se sobrescribe.',DAY);
                    return;
                }
                if(\MarketSalesSubscriptions\pending($uid)){note($row,'review','Existe operación pendiente en Suscripciones.',DAY);return;}
                $owned=owns($row,$doc);
                if($row->grant_marker!==''&&!$owned) {
                    // Existe un derecho diferente o ya venció. Nunca revocarlo.
                    clear_owned($row);
                }
                if($desired['stage']==='none' && !$owned) {note($row,'ended','Sin derechos de esta promoción pendientes.',DAY);return;}
                if(billing_exists($uid,$doc)){note($row,'external','Facturación detectada: no se modifica.',DAY);return;}
                if($f['premium']===true&&!$owned){note($row,'external','Premium de otro origen: no se modifica.',3600);return;}
                if($desired['stage']==='none'){
                    if($owned) apply($row,$doc,$token,$desired);
                    return;
                }
                if($owned && $row->grant_stage===$desired['stage']){
                    if($desired['stage']==='production' && (int)$row->grant_expiry===$desired['expires']){
                        note($row,'active','Promoción de lanzamiento ya confirmada.',DAY);return;
                    }
                    if($desired['stage']==='testing' && (int)$row->grant_expiry>time()+RENEW){
                        note($row,'active','Premium de pruebas vigente.',3600);return;
                    }
                }
                // Para una concesión existente no acortar un derecho, salvo la transición
                // explícita al cierre de pruebas (solo revocación del marcador propio).
                if($owned && (int)$row->grant_expiry>$desired['expires']){note($row,'review','La nueva vigencia acortaría un derecho existente.',DAY);return;}
                apply($row,$doc,$token,$desired);
            });
            if(is_wp_error($result)) note($row,'waiting','Otro proceso de suscripciones está en curso.',600);
        });
    });
}
function due_ids($env) {
    global $wpdb;
    return $wpdb->get_col($wpdb->prepare("SELECT id FROM ".table()." WHERE environment=%s
      AND status IN ('approved','validated','withdrawn') AND next_check<=%d
      ORDER BY next_check,id LIMIT 4",$env,time()));
}
function tick() {
    if(get_option(SCHEMA)!==VERSION) return;
    // Importar aunque esté pausada la campaña. Nada de Firebase al estar pausada.
    try { camp_lock('live',function(){import_form();}); } catch(\Throwable $e) { /* El botón de importación muestra el error. */ }
    $start=microtime(true);
    $envs=((int)floor(time()/300)%2===0)?['test','live']:['live','test'];
    foreach($envs as $env){
        if(config($env)['paused']) continue;
        foreach(due_ids($env) as $id){
            if(microtime(true)-$start>35) return;
            try { process($env,(int)$id); }
            catch(\Throwable $e){
                // Relectura y reprogramación bajo bloqueo, sin escribir en Firebase.
                try {camp_lock($env,function()use($env,$id){$row=row_get($env,(int)$id);if($row)note($row,'review','Error de conexión o almacenamiento; revisar y volver a comprobar.',1800);});}catch(\Throwable $ignore){}
            }
        }
    }
}
add_action(JOB,__NAMESPACE__.'\\tick');
add_action(MANUAL,__NAMESPACE__.'\\tick');
function kick() {
    if(!wp_next_scheduled(MANUAL)) wp_schedule_single_event(time()+5,MANUAL);
}
function wake_all($env) {
    global $wpdb;
    // Solo agenda verificaciones; no toca derechos.
    if($wpdb->query($wpdb->prepare("UPDATE ".table()." SET next_check=0 WHERE environment=%s AND status IN ('approved','validated','withdrawn')",$env))===false)
        throw new \RuntimeException('No se pudieron programar las verificaciones.');
}
function menu() {
    add_submenu_page('market-sales-connect','Artesanos Fundadores','Probadores y promociones','manage_options','msc-founders',__NAMESPACE__.'\\page');
}
add_action('admin_menu',__NAMESPACE__.'\\menu');
function pstr($key) { $v=wp_unslash($_POST[$key]??'');return is_string($v)?trim($v):''; }
function confirm() { if(pstr('confirm')!=='yes') throw new \RuntimeException('Marca la confirmación de la operación.'); }
function admin_action($env) {
    global $wpdb;
    check_admin_referer('msc_founders_'.$env);
    return camp_lock($env,function()use($env,$wpdb){
        $op=pstr('op');$cfg=config($env);$id=(int)pstr('id');$row=$id>0?row_get($env,$id):null;
        if($op==='import'){if($env!=='live')throw new \RuntimeException('Importación solo en Release.');return 'Nuevas solicitudes: '.import_form();}
        if($op==='add'){
            confirm();if(!add_request($env,pstr('email')))throw new \RuntimeException('Correo no válido, reservado o duplicado.');
            return 'Solicitud guardada. No se ha concedido Premium.';
        }
        if($op==='testing'){
            confirm();if($cfg['phase']!=='idle')throw new \RuntimeException('La fase ya se inició.');
            if(!ready($env))throw new \RuntimeException('El entorno no está preparado.');
            $cfg['phase']='testing';$cfg['paused']=false;save_config($env,$cfg);wake_all($env);kick();return 'Fase de pruebas habilitada.';
        }
        if($op==='launch'){
            confirm();if($cfg['phase']!=='testing')throw new \RuntimeException('Solo se puede lanzar desde pruebas.');
            if(!ready($env))throw new \RuntimeException('El entorno no está preparado.');
            $cfg['phase']='production';$cfg['paused']=false;$cfg['start']=time();$cfg['end']=expiry_3months($cfg['start'],wp_timezone());
            save_config($env,$cfg);wake_all($env);kick();return 'Lanzamiento registrado, vencimiento común calculado.';
        }
        if($op==='pause'){
            confirm();$cfg['paused']=true;save_config($env,$cfg);return 'Campaña pausada. Los derechos previamente concedidos conservan su vencimiento.';
        }
        if($op==='resume'){
            confirm();if($cfg['phase']==='idle'||!ready($env))throw new \RuntimeException('No se puede reanudar.');
            $cfg['paused']=false;save_config($env,$cfg);wake_all($env);kick();return 'Campaña reanudada.';
        }
        if($op==='queue'){wake_all($env);kick();return 'Comprobaciones programadas; no se garantiza la ejecución inmediata de WP-Cron.';}
        if(!$row) throw new \RuntimeException('Solicitud no encontrada.');
        if($op==='approve'){
            confirm();if($row->status!=='requested'||$cfg['phase']==='production')throw new \RuntimeException('Solicitud no elegible para iniciar las pruebas.');
            row_set($row,['status'=>'approved','approved_at'=>time(),'actor'=>get_current_user_id(),'next_check'=>0]);kick();return 'Probador autorizado para la fase de pruebas.';
        }
        if($op==='validate'){
            confirm();if($row->status!=='approved')throw new \RuntimeException('Primero autoriza al probador.');
            if($cfg['phase']==='idle')throw new \RuntimeException('La campaña aún no ha comenzado.');
            if($cfg['phase']==='production'&&(int)$row->approved_at>=(int)$cfg['start'])throw new \RuntimeException('No participó antes del lanzamiento.');
            row_set($row,['status'=>'validated','validated_at'=>time(),'actor'=>get_current_user_id(),'next_check'=>0]);kick();return 'Participación validada; la fase de lanzamiento tendrá su vencimiento común.';
        }
        if($op==='withdraw'){
            confirm();if(!in_array($row->status,['requested','approved','validated'],true))throw new \RuntimeException('Estado no válido.');
            row_set($row,['status'=>'withdrawn','actor'=>get_current_user_id(),'next_check'=>0]);kick();return 'Retirado. Si la campaña está activa, se retirará únicamente su derecho propio.';
        }
        if($op==='remove'){
            confirm();if(!in_array($row->status,['requested','withdrawn'],true)||$row->grant_marker!==''||$row->attempt_marker!=='')throw new \RuntimeException('Retira la participación y verifica antes que no quedan derechos pendientes.');
            if($wpdb->delete(table(),['id'=>(int)$row->id,'environment'=>$env])!==1)throw new \RuntimeException('No se pudo eliminar el registro.');
            return 'Registro de campaña eliminado. Revisa las solicitudes originales en Fluent Forms y el expediente de eliminación de cuenta.';
        }
        if($op==='retry'){row_set($row,['next_check'=>0]);kick();return 'Recomprobación programada; no se repiten operaciones inciertas.';}
        throw new \RuntimeException('Operación no válida.');
    });
}
function fmt($v){return $v?wp_date('d/m/Y H:i',(int)$v):'—';}
function phase_label($v){return ['idle'=>'Sin iniciar','testing'=>'Pruebas','production'=>'Lanzamiento'][$v]??'Desconocida';}
function row_label($v){return ['requested'=>'Solicitada','approved'=>'Autorizada','validated'=>'Participación validada','withdrawn'=>'Retirada'][$v]??$v;}
function result_label($v){return [''=>'Pendiente','waiting'=>'Esperando','review'=>'Requiere revisión','active'=>'Premium confirmado','ended'=>'Sin derechos pendientes','external'=>'Derecho externo protegido','applying'=>'Verificando operación'][$v]??$v;}
function form_open($env,$op,$id=0){
    echo '<form method="post" style="margin:.3em 0;display:block">';
    wp_nonce_field('msc_founders_'.$env);
    echo '<input type="hidden" name="op" value="'.esc_attr($op).'"><input type="hidden" name="id" value="'.esc_attr($id).'">';
}
function action_form($env,$op,$label,$id=0,$check=''){
    form_open($env,$op,$id);
    if($check!=='')echo '<label><input type="checkbox" name="confirm" value="yes" required> '.esc_html($check).'</label> ';
    echo '<button class="button" type="submit">'.esc_html($label).'</button></form>';
}
function page(){
    if(!current_user_can('manage_options')||!is_ssl())wp_die('Acceso administrativo HTTPS obligatorio.','',['response'=>403]);
    global $wpdb;
    $env=sanitize_key(wp_unslash($_GET['env']??'live'));if(!valid_env($env))$env='live';
    if(get_option(SCHEMA)!==VERSION){echo '<div class="wrap"><h1>Artesanos Fundadores</h1><p>No se pudo instalar la tabla. No se ejecutan operaciones.</p></div>';return;}
    $notice='';$error='';
    if(($_SERVER['REQUEST_METHOD']??'')==='POST'){try{$notice=admin_action($env);}catch(\Throwable $e){$error=$e->getMessage();}}
    $cfg=config($env);$t=table();
    echo '<div class="wrap"><h1>Probadores y promociones '.esc_html(VERSION).'</h1>';
    echo '<p><a class="button" href="'.esc_url(add_query_arg(['page'=>'msc-founders','env'=>'live'],admin_url('admin.php'))).'">Real / Release</a> <a class="button" href="'.esc_url(add_query_arg(['page'=>'msc-founders','env'=>'test'],admin_url('admin.php'))).'">Pruebas / Debug</a></p>';
    if($notice)echo '<div class="notice notice-success"><p>'.esc_html($notice).'</p></div>';
    if($error)echo '<div class="notice notice-error"><p>'.esc_html($error).'</p></div>';
    echo '<p><strong>Entorno: '.esc_html($env==='live'?'Release':'Debug').'</strong> · '.esc_html(ready($env)?'Conexión configurada':'Entorno no habilitado o dependencias no disponibles').'</p>';
    echo '<h2>Fase de la campaña</h2><p>'.esc_html(phase_label($cfg['phase'])).' · '.esc_html($cfg['paused']?'Pausada':'Automatización habilitada').'</p>';
    echo '<p>Lanzamiento: '.esc_html(fmt($cfg['start'])).' · Vencimiento común: '.esc_html(fmt($cfg['end'])).'</p>';
    echo '<p>La fase de pruebas proporciona siete días renovables de Premium mientras siga activa. En el lanzamiento solo continúan los probadores validados durante tres meses desde la fecha registrada. No se crean suscripciones, ni pagos, ni renovaciones de pago.</p>';
    if($cfg['phase']==='idle')action_form($env,'testing','Iniciar pruebas',0,'Confirmo el entorno y autorizo Premium temporal a probadores aprobados.');
    if($cfg['phase']==='testing')action_form($env,'launch','Registrar lanzamiento oficial',0,'Confirmo que la aplicación ha entrado en producción (o simulo el lanzamiento en Debug). La fecha es irreversible.');
    if(!$cfg['paused'])action_form($env,'pause','Pausar automatización',0,'Conservar vigencias ya concedidas hasta que caduquen.');
    elseif($cfg['phase']!=='idle')action_form($env,'resume','Reanudar automatización',0,'Confirmo reanudar la campaña.');
    action_form($env,'queue','Programar comprobaciones ahora');
    if($env==='live')action_form($env,'import','Importar solicitudes de la web');
    echo '<h2>Registrar solicitud recibida directamente</h2>';form_open($env,'add');
    echo '<input type="email" name="email" required maxlength="254" placeholder="correo de la cuenta Google"> <label><input type="checkbox" name="confirm" value="yes" required> Ha solicitado participar voluntariamente.</label> <button class="button">Registrar</button></form>';
    $page=max(1,(int)($_GET['paged']??1));$offset=($page-1)*50;
    $n=(int)$wpdb->get_var($wpdb->prepare("SELECT COUNT(*) FROM $t WHERE environment=%s",$env));
    $rows=$wpdb->get_results($wpdb->prepare("SELECT * FROM $t WHERE environment=%s ORDER BY id DESC LIMIT 50 OFFSET %d",$env,$offset));
    echo '<h2>Solicitudes ('.esc_html($n).')</h2><p>El correo debe coincidir con una cuenta verificada. La validación exige participación real, no valoraciones o reseñas. No se debe registrar aquí a contactos comerciales sin solicitud.</p>';
    echo '<table class="widefat striped"><thead><tr><th>Correo</th><th>Solicitud</th><th>Derechos</th><th>Operaciones</th></tr></thead><tbody>';
    foreach($rows?:[] as $r){
        echo '<tr><td>'.esc_html($r->email).'<br><small>'.esc_html(fmt($r->created_at)).'</small></td><td>'.esc_html(row_label($r->status)).'</td>';
        echo '<td>'.esc_html(result_label($r->result)).'<br>'.esc_html($r->detail).'<br><small>Fase: '.esc_html($r->grant_stage?:'—').' · hasta '.esc_html(fmt($r->grant_expiry)).'</small></td><td>';
        if($r->status==='requested'&&$cfg['phase']!=='production')action_form($env,'approve','Autorizar probador',$r->id,'Confirmo solicitud e invitación a las pruebas.');
        if($r->status==='approved')action_form($env,'validate','Validar participación',$r->id,'He comprobado que participó activamente antes del lanzamiento.');
        if(in_array($r->status,['requested','approved','validated'],true))action_form($env,'withdraw','Retirar',$r->id,'Confirmo retirar la participación.');
        if(in_array($r->status,['approved','validated','withdrawn'],true))action_form($env,'retry','Volver a comprobar',$r->id);
        if(in_array($r->status,['requested','withdrawn'],true)&&$r->grant_marker===''&&$r->attempt_marker==='')action_form($env,'remove','Eliminar registro',$r->id,'Confirmo eliminar este registro de campaña.');
        echo '</td></tr>';
    }
    echo '</tbody></table>';
    if($page>1)echo '<p><a href="'.esc_url(add_query_arg(['page'=>'msc-founders','env'=>$env,'paged'=>$page-1],admin_url('admin.php'))).'">Anterior</a></p>';
    if($n>$page*50)echo '<p><a href="'.esc_url(add_query_arg(['page'=>'msc-founders','env'=>$env,'paged'=>$page+1],admin_url('admin.php'))).'">Siguiente</a></p>';
    echo '<p><strong>Importante:</strong> WP-Cron debe ejecutarse regularmente para renovar o vencer derechos. Las cuentas con derechos ajenos, facturación o una eliminación en curso quedan protegidas. Si un usuario solicita el borrado, retirar y depurar su registro de campaña y sus solicitudes en Fluent Forms antes de cerrar su expediente, según la política de conservación.</p></div>';
}
