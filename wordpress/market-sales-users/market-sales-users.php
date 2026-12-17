<?php
/**
 * Plugin Name: Market Sales — Gestión de usuarios
 * Description: Consulta de cuentas y tramitación administrativa controlada de solicitudes de eliminación.
 * Version: 1.1.1
 * Requires PHP: 7.4
 * Author: Nusky Software
 */
namespace MarketSalesUsers;
if (!defined('ABSPATH')) exit;
const VERSION = '1.1.1';
const JOB = 'msc_users_delete_step_v1';
const VALIDATION_PROJECT = 'market-sales-release';
const VALIDATION_EMAIL = 'correo@pruebas.com';
const VALIDATION_UID = 'm9qPjhMgiDXZwP3Gjtv5JZ7ApDk2';
const VALIDATION_CASE = '434f44c4-5fa5-496f-9b21-a9bda7d06750';
const PREFIX = 'msc_user_case_v1_';
const OWNED = ['categorias'=>'userId','articulos'=>'userId','mercadillos'=>'userId','empresa'=>'userId','recibos'=>'idUsuario','lineas_venta'=>'idUsuario','LineasGastos'=>'idUsuario','saldosGuardados'=>'idUsuario','stock_movements'=>'idUsuario'];
const DIRECT = ['usuarios','account_data_state','healthchecks','msc_trial_claims'];
function guard(){if(!current_user_can('manage_options')||!is_ssl())wp_die('Acceso administrativo HTTPS obligatorio.','',['response'=>403]);}
function fail($s){throw new \RuntimeException($s);}
function val($key){$v=wp_unslash($_POST[$key]??'');return is_string($v)?trim($v):'';}
function uid_ok($v){return is_string($v)&&preg_match('/\A[A-Za-z0-9_-]{1,128}\z/D',$v);}
function email_ok($v){return is_string($v)&&strlen($v)<=254&&is_email($v);}
function case_key($p,$u){return PREFIX.hash_hmac('sha256',$p.'/'.$u,wp_salt('auth'));}
function save($key,$c){$c['updated']=time();if(get_current_user_id())$c['actor']=get_current_user_id();if(!update_option($key,$c,false)&&get_option($key)!==$c)fail('No se pudo guardar el expediente. Detén el proceso.');return $c;}
function http($method,$url,$token,$body=null,$missing=false){
 $args=['method'=>$method,'timeout'=>12,'redirection'=>0,'sslverify'=>true,'headers'=>['Authorization'=>'Bearer '.$token,'Content-Type'=>'application/json']];
 if($body!==null)$args['body']=wp_json_encode($body);
 $r=wp_remote_request($url,$args);
 if(is_wp_error($r))fail('Error de conexión. Resultado no confirmado; revisa antes de repetir.');
 $code=wp_remote_retrieve_response_code($r);
 if($missing&&$code===404)return null;
 if($code!==200)fail('Google rechazó la operación (HTTP '.(int)$code.'). No se confirma el resultado.');
 $v=json_decode(wp_remote_retrieve_body($r),true);
 if(!is_array($v))fail('Respuesta de Google no válida.');
 return $v;
}
function token($project){
 $c=\MarketSalesSubscriptions\credentials();
 if(is_wp_error($c)||!is_array($c)||($c['project_id']??'')!==$project)fail('Credenciales no disponibles para este proyecto.');
 $b64=function($s){return rtrim(strtr(base64_encode($s),'+/','-_'),'=');};
 $url='https://oauth2.googleapis.com/token';$now=time();
 $jwt=$b64(wp_json_encode(['alg'=>'RS256','typ'=>'JWT'])).'.'.$b64(wp_json_encode(['iss'=>$c['client_email'],'scope'=>'https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/identitytoolkit','aud'=>$url,'iat'=>$now,'exp'=>$now+300]));
 if(!openssl_sign($jwt,$sig,$c['private_key'],OPENSSL_ALGO_SHA256))fail('No se pudo firmar la conexión.');
 $r=wp_remote_post($url,['timeout'=>12,'redirection'=>0,'sslverify'=>true,'body'=>['grant_type'=>'urn:ietf:params:oauth:grant-type:jwt-bearer','assertion'=>$jwt.'.'.$b64($sig)]]);
 if(is_wp_error($r)||wp_remote_retrieve_response_code($r)!==200)fail('No se pudo obtener autorización de Google.');
 $d=json_decode(wp_remote_retrieve_body($r),true);if(!is_string($d['access_token']??null)||$d['access_token']==='')fail('Autorización no válida.');
 return $d['access_token'];
}
function auth_api($t,$p,$op,$body){return http('POST','https://identitytoolkit.googleapis.com/v1/accounts:'.$op,$t,array_merge($body,['targetProjectId'=>$p]));}
function lookup($t,$p,$field,$value){
 $r=auth_api($t,$p,'lookup',[$field=>[$value]]);
 $users=$r['users']??[];if(!is_array($users)||count($users)>1)fail('Identidad ambigua. No continuar.');
 if(!$users)return null;
 $u=$users[0];if(!uid_ok($u['localId']??null)||!email_ok($u['email']??null))fail('La cuenta no tiene identidad verificable por correo.');
 if($field==='localId'&&$u['localId']!==$value)fail('El UID no coincide.');
 if($field==='email'&&strcasecmp($u['email'],$value)!==0)fail('El correo no coincide.');
 return ['uid'=>$u['localId'],'email'=>$u['email'],'disabled'=>!empty($u['disabled']),'since'=>(int)($u['validSince']??0)];
}
function root($p){return 'projects/'.$p.'/databases/(default)/documents';}
function fs($p){return 'https://firestore.googleapis.com/v1/'.root($p);}
function direct_doc($t,$p,$col,$uid){return http('GET',fs($p).'/'.$col.'/'.rawurlencode($uid),$t,null,true);}
// Legacy shared preferences (not an owned collection). Never delete or overwrite them.
// The historical Android code stored the sole document as configuracion_global.
function check_global_config($t,$p){
 $r=http('GET',fs($p).'/configuraciones?pageSize=2&showMissing=true',$t);
 if(!empty($r['nextPageToken'])||count($r['documents']??[])!==1)fail('Configuraciones no contiene exactamente el documento global esperado. Revisar sin borrar.');
 $d=$r['documents'][0];$name=root($p).'/configuraciones/configuracion_global';
 if(($d['name']??'')!==$name||empty($d['updateTime'])||!is_array($d['fields']??null))fail('Configuraciones contiene un documento distinto del global histórico. Revisar sin borrar.');
 $allowed=['dispositivo','fechaUltimaSync','fuente','idioma','lastModified','moneda','numeroVersion','temaOscuro','ultimoDispositivo','version'];
 $extra=array_diff(array_keys($d['fields']),$allowed);
 if($extra)fail('Configuración global con campos adicionales: '.implode(', ',$extra).'. Revisar sin borrar.');
 // Do not assume a shared preference is safe if it contains the deletion target's identity.
 $serialized=wp_json_encode($d['fields']);
 if(stripos($serialized,VALIDATION_UID)!==false||stripos($serialized,VALIDATION_EMAIL)!==false)fail('La configuración global contiene una referencia a la cuenta. Revisar sin borrar el documento compartido.');
 flat($t,$name);
}
function roots($t,$p){
 $r=http('POST',fs($p).':listCollectionIds',$t,['pageSize'=>100]);
 if(!empty($r['nextPageToken']))fail('Inventario de colecciones incompleto. Revisar paginación antes de borrar.');
 $ids=$r['collectionIds']??[];
 $unknown=array_diff($ids,array_merge(array_keys(OWNED),DIRECT,['configuraciones']));
 if($unknown)fail('Colecciones no inventariadas: '.implode(', ',$unknown).'. Revisar esquema antes de borrar.');
 if(in_array('configuraciones',$ids,true))check_global_config($t,$p);
}
function flat($t,$name){
 $url='https://firestore.googleapis.com/v1/'.$name.':listCollectionIds';
 $r=http('POST',$url,$t,['pageSize'=>1]);if(!empty($r['collectionIds'])||!empty($r['nextPageToken']))fail('Subcolección inesperada. Detener y revisar.');
}
function owned($t,$p,$col,$uid,$limit=5){
 $field=OWNED[$col];$r=http('POST',fs($p).':runQuery',$t,['structuredQuery'=>['from'=>[['collectionId'=>$col]],'where'=>['fieldFilter'=>['field'=>['fieldPath'=>$field],'op'=>'EQUAL','value'=>['stringValue'=>$uid]]],'limit'=>$limit]]);
 $out=[];foreach($r as $row){if(!is_array($row))fail('Consulta inválida.');if(!empty($row['document']))$out[]=$row['document'];}
 return $out;
}
function checked_name($d,$p,$col,$uid,$direct=false){
 $name=$d['name']??'';$prefix=root($p).'/'.$col.'/';
 if(!is_string($name)||strpos($name,$prefix)!==0||!preg_match('/\A[A-Za-z0-9_.-]+\z/D',substr($name,strlen($prefix)))||empty($d['updateTime']))fail('Documento inesperado.');
 if($direct?$name!==$prefix.$uid:($d['fields'][OWNED[$col]]['stringValue']??null)!==$uid)fail('Propietario no coincidente.');
 return $name;
}
function erase_docs($t,$p,$col,$uid,$docs,$direct=false){
 $writes=[];foreach($docs as $d){$name=checked_name($d,$p,$col,$uid,$direct);flat($t,$name);$writes[]=['delete'=>$name,'currentDocument'=>['updateTime'=>$d['updateTime']]];}
 if($writes)http('POST',str_replace('/documents','/documents:commit',fs($p)),$t,['writes'=>$writes]);
}

function write_enabled($mode,$p,$u,$c){
 // One previously registered fictitious Release account only, selected by exact case ID + address + project.
 return $mode==='live'&&$p===VALIDATION_PROJECT&&$u===VALIDATION_UID&&is_array($c)&&
  ($c['id']??'')===VALIDATION_CASE&&($c['uid']??'')===$u&&
  strcasecmp($c['email']??'',VALIDATION_EMAIL)===0&&
  \MarketSalesSubscriptions\production_project_matches();
}
function external_confirm(){if(val('identity')!=='yes'||val('billing')!=='yes'||val('external')!=='yes')fail('Confirma identidad, facturación y revisión de sistemas externos.');}
function state_label($v){
 $labels=['pending'=>'Pendiente de tramitar','freezing'=>'Bloqueando cuenta','frozen'=>'Bloqueada — esperando seguridad','purging'=>'Eliminando datos','verifying'=>'Verificando eliminación','auth_deleting'=>'Eliminando identidad','deleted'=>'Eliminada y verificada','review'=>'Detenida — requiere revisión'];
 return $labels[$v]??'Estado desconocido';
}
function schedule_step($key,$at,$replace=false){
 $next=wp_next_scheduled(JOB,[$key]);
 if($next!==false){if(!$replace)return;wp_clear_scheduled_hook(JOB,[$key]);}
 $r=wp_schedule_single_event(max(time()+5,(int)$at),JOB,[$key],true);
 if(is_wp_error($r)||$r!==true)fail('No se pudo programar la tarea automática de WordPress.');
}
function append_event($c,$action){
 $c['events'][]=['at'=>time(),'by'=>get_current_user_id()?:($c['actor']??0),'action'=>$action];return $c;
}
function finish_case($key,$c){
 $c['state']='deleted';$c['cursor']=count(array_merge(array_keys(OWNED),DIRECT));$c['completed']=time();$c['last_error']='';
 $c=append_event($c,'Firebase eliminado y verificado');unset($c['uid'],$c['email']);save($key,$c);
 wp_clear_scheduled_hook(JOB,[$key]);
}
function step($key,$c,$t){
 $p=$c['project'];$u=$c['uid'];$state=$c['state'];
 if(!write_enabled($c['mode'],$p,$u,$c)||empty($c['authorized_at']))fail('El expediente no está autorizado para este borrado.');
 if($key!==case_key($p,$u))fail('Identificador de expediente inválido.');
 $a=lookup($t,$p,'localId',$u);
 // Auth deletion may have succeeded despite a lost response: reconcile only after verification phase.
 if($state==='auth_deleting'&&$a===null){finish_case($key,$c);return;}
 if(!$a||strcasecmp($a['email'],$c['email'])!==0)fail('La identidad ya no coincide; revisar manualmente.');
 if($state==='freezing'){
  roots($t,$p);
  $stamp=(int)($c['freeze_requested']??0);if(!$stamp)fail('No existe una orden de bloqueo válida.');
  if(!$a['disabled']||$a['since']<$stamp){
   // Use a fresh timestamp for a new revocation. Keep it durably recorded before writing.
   $stamp=time();$c['freeze_requested']=$stamp;save($key,$c);
   auth_api($t,$p,'update',['localId'=>$u,'disableUser'=>true,'validSince'=>(string)$stamp]);
   $a=lookup($t,$p,'localId',$u);
  }
  if(!$a||!$a['disabled']||$a['since']<$stamp)fail('Bloqueo no confirmado.');
  $c['state']='frozen';$c['frozen_at']=max(time(),$a['since']);$c['due']=$c['frozen_at']+3900;
  $c=append_event($c,'Bloqueo y revocación confirmados');save($key,$c);
  schedule_step($key,$c['due'],true);return;
 }
 if(!in_array($state,['frozen','purging','verifying','auth_deleting'],true)||empty($c['frozen_at'])||!$a['disabled'])fail('Estado de bloqueo no válido.');
 $due=max((int)$c['frozen_at'],(int)$a['since'])+3900;
 if(time()<$due){$c['due']=$due;save($key,$c);schedule_step($key,$due,true);return;}
 roots($t,$p);
 $cols=array_merge(array_keys(OWNED),DIRECT);$n=count($cols);
 if($state==='frozen'||$state==='purging'){
  $c['state']='purging';$i=(int)$c['cursor'];
  if($i<$n){
   $col=$cols[$i];$direct=in_array($col,DIRECT,true);
   $docs=$direct?array_values(array_filter([direct_doc($t,$p,$col,$u)])):owned($t,$p,$col,$u);
   erase_docs($t,$p,$col,$u,$docs,$direct);
   if(!$docs||$direct)$c['cursor']=$i+1;
   save($key,$c);schedule_step($key,time()+30,true);return;
  }
  $c['state']='verifying';$c['verify_cursor']=0;save($key,$c);schedule_step($key,time()+30,true);return;
 }
 if($state==='verifying'){
  $i=(int)($c['verify_cursor']??0);
  if($i<$n){
   $col=$cols[$i];
   $left=in_array($col,DIRECT,true)?direct_doc($t,$p,$col,$u):owned($t,$p,$col,$u,1);
   if($left)fail('Han reaparecido datos en '.$col.'. Revisar procesos de sincronización antes de continuar.');
   $c['verify_cursor']=$i+1;save($key,$c);schedule_step($key,time()+30,true);return;
  }
  $c['state']='auth_deleting';save($key,$c);
 }
 auth_api($t,$p,'delete',['localId'=>$u]);
 if(lookup($t,$p,'localId',$u)!==null)fail('Authentication todavía contiene la cuenta.');
 finish_case($key,$c);
}
function lock_case($key){
 global $wpdb;$name='msc_users_'.substr(hash('sha256',$key),0,40);
 return (string)$wpdb->get_var($wpdb->prepare('SELECT GET_LOCK(%s,0)',$name))==='1';
}
function unlock_case($key){
 global $wpdb;$name='msc_users_'.substr(hash('sha256',$key),0,40);
 $wpdb->get_var($wpdb->prepare('SELECT RELEASE_LOCK(%s)',$name));
}
function job($key){
 if(!is_string($key)||!preg_match('/\A'.PREFIX.'[a-f0-9]{64}\z/D',$key))return;
 $c=get_option($key,false);
 if(!is_array($c)||!in_array($c['state']??'',['freezing','frozen','purging','verifying','auth_deleting'],true))return;
 if(!lock_case($key)){schedule_step($key,time()+120);return;}
 try{
  // Re-read after acquiring the lock; a watchdog survives worker timeout.
  $c=get_option($key,false);if(!is_array($c)||!in_array($c['state']??'',['freezing','frozen','purging','verifying','auth_deleting'],true))return;
  schedule_step($key,time()+120);
  // Lock also against subscription operations in the current environment.
  $result=\MarketSalesSubscriptions\with_environment($c['mode'],function()use($key,$c){
   if(\MarketSalesSubscriptions\project_id()!==$c['project'])fail('El proyecto configurado cambió.');
   return \MarketSalesSubscriptions\locked($c['uid'],function()use($key,$c){
    $t=token($c['project']);step($key,$c,$t);return true;
   });
  });
  if(is_wp_error($result)){schedule_step($key,time()+120,true);}
 }catch(\Throwable $e){
  $now=get_option($key,$c);
  if(is_array($now)&&($now['state']??'')!=='deleted'){
   $now['resume_state']=$now['state'];$now['state']='review';
   // Generic exception messages only; do not persist response bodies or credentials.
   $now['last_error']=$e instanceof \RuntimeException?$e->getMessage():'Error interno. Requiere revisión.';
   save($key,$now);wp_clear_scheduled_hook(JOB,[$key]);
  }
 }finally{unlock_case($key);}
}
add_action(JOB,__NAMESPACE__.'\\job',10,1);
function execute($op,$mode,$p,$t,$u,$email){
 $key=case_key($p,$u);
 if(!lock_case($key))fail('Expediente bloqueado por otra operación. Revisar antes de repetir.');
 try{
  $c=get_option($key,false);$a=lookup($t,$p,'localId',$u);
  if(!$a||strcasecmp($a['email'],$email)!==0)fail('No coincide la cuenta.');
  if($op==='register'){
   if($c)fail('Ya existe un expediente para ese UID.');
   $c=['id'=>wp_generate_uuid4(),'mode'=>$mode,'project'=>$p,'uid'=>$u,'email'=>$a['email'],'received'=>time(),'state'=>'pending','cursor'=>0,'events'=>[]];
   save($key,append_event($c,'registrada'));return 'Solicitud registrada.';
  }
  if(!is_array($c)||($c['project']??'')!==$p||($c['mode']??'')!==$mode||($c['uid']??'')!==$u||strcasecmp($c['email']??'',$email)!==0)fail('Expediente no coincidente.');
  if(!write_enabled($mode,$p,$u,$c))fail('Solo se autoriza el expediente de validación indicado. No se elimina ninguna otra cuenta.');
  if(val('confirm')!==$p.'/'.$u)fail('La confirmación proyecto/UID no coincide.');
  external_confirm();
  if($op==='start'){
   if($c['state']!=='pending')fail('La solicitud no está pendiente.');
   roots($t,$p);
   $c['state']='freezing';$c['authorized_at']=time();$c['freeze_requested']=time();
   save($key,append_event($c,'Eliminación autorizada por administrador'));
  }elseif($op==='retry'){
   if($c['state']!=='review'||!in_array($c['resume_state']??'',['freezing','frozen','purging','verifying','auth_deleting'],true))fail('No hay fase pendiente de reanudar.');
   $c['state']=$c['resume_state'];$c['last_error']='';save($key,append_event($c,'Reanudación autorizada'));
  }else fail('Operación no válida.');
  try{schedule_step($key,time()+120);}catch(\Throwable $e){$c=get_option($key,$c);$c['resume_state']=$c['state'];$c['state']='review';$c['last_error']='No se pudo programar la tarea automática.';save($key,$c);throw $e;}
 }finally{unlock_case($key);}
 // Attempt the first phase immediately after releasing the administrative lock.
 job($key);
 $r=get_option($key,[]);return state_label($r['state']??'').' '.($r['last_error']??'');
}
function field($name,$value){echo '<input type="hidden" name="'.esc_attr($name).'" value="'.esc_attr($value).'">';}
function page(){
 guard();
 // Rescue a missed scheduled task when the administrator visits this specific page.
 // Only the already-authorized validation case can run; never start a pending request.
 $validation_key=case_key(VALIDATION_PROJECT,VALIDATION_UID);$validation=get_option($validation_key,false);
 if(($_SERVER['REQUEST_METHOD']??'')==='GET'&&function_exists('MarketSalesSubscriptions\\with_environment')&&is_array($validation)&&in_array($validation['state']??'',['freezing','frozen','purging','verifying','auth_deleting'],true)&&!empty($validation['authorized_at'])){
  $next=wp_next_scheduled(JOB,[$validation_key]);
  if(($next===false||$next<=time())&&(($validation['state']??'')!=='frozen'||time()>=(int)($validation['due']??PHP_INT_MAX)))job($validation_key);
 }
echo '<div class="wrap"><h1>Gestión de usuarios <small>'.esc_html(VERSION).'</small></h1><p>Busca una cuenta exacta en Firebase y registra su solicitud. El borrado autorizado se ejecuta automáticamente mediante tareas de WordPress. De momento solo se permite la cuenta ficticia de validación.</p>';
 if(!function_exists('MarketSalesSubscriptions\\with_environment')){echo '<div class="notice notice-error"><p>Activa Market Sales — Suscripciones.</p></div></div>';return;}
 $mode=val('env')==='test'?'test':'live';$email=val('email');$op=val('operation');$notice='';$error=false;$profile=null;$premium='No disponible';$project='';
 if(($_SERVER['REQUEST_METHOD']??'')==='POST'){
  check_admin_referer('msc_users_v1');
  try{
   if(!in_array(val('env'),['test','live'],true)||!email_ok($email))fail('Selecciona el entorno y un correo válido.');
   \MarketSalesSubscriptions\with_environment($mode,function()use($mode,$email,$op,&$profile,&$premium,&$project,&$notice){
    $project=\MarketSalesSubscriptions\project_id();
    if(!preg_match('/\A[a-z][a-z0-9-]{4,62}\z/D',$project)||($mode==='live'&&!\MarketSalesSubscriptions\production_project_matches()))fail('Proyecto no configurado o no coincidente.');
    $t=token($project);$profile=lookup($t,$project,'email',$email);
    if(!$profile){$notice='No existe una cuenta con ese correo en el entorno seleccionado.';return;}
    if($op!=='search'){
     if(!in_array($op,['register','start','retry'],true)||val('uid')!==$profile['uid']||val('project')!==$project)fail('La cuenta o el proyecto cambió.');
     $notice=execute($op,$mode,$project,$t,$profile['uid'],$email);
     $profile=lookup($t,$project,'email',$email);if(!$profile)return;
    }
    $d=direct_doc($t,$project,'usuarios',$profile['uid']);$f=$d['fields']['esPremium']['booleanValue']??null;$premium=$f===true?'Premium':($f===false?'Free':'Sin perfil o estado desconocido');
   });
  }catch(\Throwable $e){$notice=$e instanceof \RuntimeException?$e->getMessage():'Error interno. No se confirma la operación.';$error=true;}
 }
 if($notice!=='')echo '<div class="notice notice-'.($error?'error':'info').'"><p>'.esc_html($notice).'</p></div>';
 echo '<form method="post">';wp_nonce_field('msc_users_v1');field('operation','search');
 echo '<label for="msc-env">Entorno</label> <select id="msc-env" name="env"><option value="live" '.selected($mode,'live',false).'>Real / Release</option><option value="test" '.selected($mode,'test',false).'>Pruebas / Debug</option></select> <label for="msc-email">Correo</label> <input id="msc-email" name="email" type="email" maxlength="254" required value="'.esc_attr($email).'"> ';submit_button('Buscar usuario','primary','submit',false);echo '</form>';
 if($profile){
  $uid=$profile['uid'];$c=get_option(case_key($project,$uid),false);
  echo '<h2>Cuenta encontrada</h2><table class="widefat striped" style="max-width:850px"><tbody>';
  foreach(['Entorno'=>$mode,'Proyecto'=>$project,'Correo'=>$profile['email'],'UID'=>$uid,'Plan'=>$premium,'Acceso'=>$profile['disabled']?'Bloqueado':'Habilitado','Solicitud'=>$c?state_label($c['state']):'Sin expediente','Progreso'=>$c?(string)($c['cursor']??0).'/'.count(array_merge(array_keys(OWNED),DIRECT)):'—'] as $k=>$v)echo '<tr><th>'.esc_html($k).'</th><td>'.esc_html($v).'</td></tr>';
  echo '</tbody></table><h2>Tramitación</h2><form method="post">';wp_nonce_field('msc_users_v1');field('env',$mode);field('email',$profile['email']);field('uid',$uid);field('project',$project);
  if(!$c){echo '<button class="button button-primary" name="operation" value="register">Registrar solicitud</button>';}
  elseif(!write_enabled($mode,$project,$uid,$c))echo '<p>La eliminación automática está habilitada exclusivamente para el expediente ficticio de validación. Las demás cuentas quedan protegidas.</p>';
  elseif(in_array($c['state'],['pending','review'],true)){
   if($c['state']==='review')echo '<div class="notice notice-error"><p>'.esc_html($c['last_error']??'').'</p></div>';
   echo '<p><label><input name="identity" type="checkbox" value="yes" required> Confirmo la identidad y que esta cuenta es la cuenta ficticia de validación.</label></p><p><label><input name="billing" type="checkbox" value="yes" required> No quedan suscripciones o cobros pendientes.</label></p><p><label><input name="external" type="checkbox" value="yes" required> Revisados WordPress, Stripe, Play, trabajos pendientes y conservación de datos; autorizo el borrado irreversible en Firebase.</label></p><p><label>Escribe exactamente <code>'.esc_html($project.'/'.$uid).'</code><br><input type="text" name="confirm" class="large-text" required autocomplete="off"></label></p>';
   if($c['state']==='pending')echo '<button class="button button-primary" name="operation" value="start">Eliminar cuenta y todos sus datos de Firebase</button>';
   else echo '<button class="button" name="operation" value="retry">Reanudar eliminación tras revisión</button>';
  }else{
   echo '<p><strong>'.esc_html(state_label($c['state'])).'</strong>. El proceso continúa automáticamente; no es necesario volver a pulsar ningún botón.</p>';
   if(!empty($c['due'])&&$c['state']==='frozen')echo '<p>El borrado comenzará a partir del '.esc_html(wp_date('d/m/Y H:i',(int)$c['due'])).'.</p>';
   $next=wp_next_scheduled(JOB,[case_key($project,$uid)]);
   if($next)echo '<p>Próxima tarea: '.esc_html(wp_date('d/m/Y H:i:s',$next)).'.</p>';
  }
  echo '</form>';
 }
 global $wpdb;$names=$wpdb->get_col($wpdb->prepare("SELECT option_name FROM {$wpdb->options} WHERE option_name LIKE %s LIMIT 200",$wpdb->esc_like(PREFIX).'%'));
 $cases=[];foreach($names?:[] as $name){if(!preg_match('/\A'.PREFIX.'[a-f0-9]{64}\z/D',$name))continue;$c=get_option($name);if(is_array($c))$cases[]=$c;}
 usort($cases,function($a,$b){return ($b['updated']??0)<=>($a['updated']??0);});
 echo '<h2>Registro de solicitudes</h2><p>Hasta 200 expedientes. Los identificadores y correos se retiran del expediente al finalizar Firebase; conserva solo el registro mínimo y revisa sus plazos.</p><table class="widefat striped"><thead><tr><th>Referencia</th><th>Entorno</th><th>Cuenta</th><th>Recepción</th><th>Estado</th><th>Actualización</th></tr></thead><tbody>';
 foreach($cases as $c){echo '<tr>';foreach([$c['id']??'',$c['mode']??'',$c['email']??'Identidad retirada',wp_date('d/m/Y H:i',(int)($c['received']??0)),state_label($c['state']??''),wp_date('d/m/Y H:i',(int)($c['updated']??0))] as $v)echo '<td>'.esc_html($v).'</td>';echo '</tr>';}
 echo '</tbody></table><p><a href="'.esc_url(admin_url('admin.php?page=msc-subscriptions-live')).'">Suscripciones reales</a> · <a href="'.esc_url(home_url('/eliminar-cuenta-market-sales/')).'">Página pública de eliminación</a></p></div>';
}
add_action('admin_menu',function(){add_submenu_page('market-sales-connect','Gestión de usuarios','Gestión de usuarios','manage_options','msc-users',__NAMESPACE__.'\\page');},110);
