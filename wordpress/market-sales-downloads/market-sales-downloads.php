<?php
/**
 * Plugin Name: Market Sales Downloads
 * Description: Descargas oficiales y estadísticas de transferencias para Market Sales Connect.
 * Version: 1.0.0
 * Requires at least: 6.4
 * Requires PHP: 7.4
 * Author: Nusky Software
 */
namespace MarketSalesDownloads;
defined('ABSPATH') || exit;
const VERSION = '1.0.0';

function table() { global $wpdb; return $wpdb->prefix . 'ms_download_daily'; }
function activate() {
    global $wpdb;
    require_once ABSPATH . 'wp-admin/includes/upgrade.php';
    $t = table(); $charset = $wpdb->get_charset_collate();
    // Una fila agregada por día, versión y origen; sin IP, usuario, cookies ni datos de ventas.
    dbDelta("CREATE TABLE $t (
        day date NOT NULL,
        version_code bigint unsigned NOT NULL,
        version_name varchar(64) NOT NULL,
        source varchar(12) NOT NULL,
        downloads bigint unsigned NOT NULL DEFAULT 0,
        PRIMARY KEY  (day,version_code,source)
    ) $charset;");
}
register_activation_hook(__FILE__, __NAMESPACE__ . '\\activate');

function current_release() {
    if (!function_exists('MarketSalesConnect\\state')) return null;
    $s = \MarketSalesConnect\state();
    return empty($s['paused']) ? \MarketSalesConnect\latest($s) : null;
}
function url($source, $code) {
    return add_query_arg(array('action'=>'ms_apk_download', 'source'=>$source, 'version'=>(int)$code), home_url('/wp-admin/admin-post.php', 'https'));
}
// Sustituye el shortcode que ya usa la portada, el QR y /descargar/ sin tocar el tema.
function shortcode() {
    $r = current_release();
    if (!$r) return '<span class="msc-download-unavailable">Descarga no disponible por el momento.</span>';
    $m = $r['metadata'];
    return '<a class="msc-download-link" href="' . esc_url(url('web', $m['version_code'])) . '">Descargar Market Sales ' .
        esc_html($m['version_name']) . ' para Android</a> <small>(' . esc_html(size_format($m['size_bytes'])) . ')</small>';
}
add_action('init', function() { add_shortcode('market_sales_download', __NAMESPACE__ . '\\shortcode'); }, 20);

// La firma original y los metadatos quedan intactos; solo cambia el transporte de la APK.
function update_response($response, $server, $request) {
    if ($request->get_route() !== '/market-sales/v1/update' || !($response instanceof \WP_REST_Response) || $response->get_status() !== 200) return $response;
    $data = $response->get_data();
    if (!empty($data['release']) && $data['status'] === 'available') {
        $code = (int)$request->get_param('version_code');
        $data['release']['download_url'] = url($code > 0 ? 'update' : 'web', $data['release']['version_code']);
        $response->set_data($data);
    }
    return $response;
}
add_filter('rest_post_dispatch', __NAMESPACE__ . '\\update_response', 20, 3);

function record($m, $source) {
    global $wpdb;
    // Incremento atómico: no se pierden descargas simultáneas.
    $t = table();
    $wpdb->query($wpdb->prepare("INSERT INTO $t (day,version_code,version_name,source,downloads)
        VALUES (%s,%d,%s,%s,1) ON DUPLICATE KEY UPDATE downloads=downloads+1",
        wp_date('Y-m-d'), $m['version_code'], $m['version_name'], $source));
}

function serve() {
    if (!is_ssl()) wp_die('Se requiere HTTPS.', '', array('response'=>403));
    $method = $_SERVER['REQUEST_METHOD'] ?? '';
    if (!in_array($method, array('GET','HEAD'), true)) { status_header(405); header('Allow: GET, HEAD'); exit; }
    $r = current_release();
    $code = $_GET['version'] ?? '';
    $source = $_GET['source'] ?? '';
    if (!$r || !is_string($code) || !ctype_digit($code) || (int)$code !== (int)$r['metadata']['version_code'] ||
        !is_string($source) || !in_array($source, array('web','update'), true)) wp_die('Versión no disponible. Vuelve a la página oficial.', '', array('response'=>404));
    $m = $r['metadata'];
    // Resolver exclusivamente el archivo publicado, nunca una ruta proporcionada por el visitante.
    $name = $r['filename'] ?? '';
    $uploads = wp_upload_dir(null, false);
    $root = realpath($uploads['basedir'] . '/market-sales-releases');
    if (!is_string($name) || !preg_match('/\Amarket-sales-[0-9]+-[a-f0-9]{32}\.apk\z/D', $name) || !$root) wp_die('Archivo no disponible.', '', array('response'=>503));
    $path = realpath($root . '/' . $name);
    if (!$path || dirname($path) !== $root || !is_readable($path) || filesize($path) !== (int)$m['size_bytes']) wp_die('Archivo no disponible.', '', array('response'=>503));
    $fh = fopen($path, 'rb');
    if (!$fh) wp_die('Archivo no disponible.', '', array('response'=>503));
    // No contar HEAD, clics, redirecciones ni fragmentos. Las peticiones Range reciben el archivo completo.
    do_action('litespeed_control_set_nocache', 'Market Sales APK');
    if (!defined('DONOTCACHEPAGE')) define('DONOTCACHEPAGE', true);
    nocache_headers();
    while (ob_get_level() > 0) { if (!@ob_end_clean()) { fclose($fh); exit; } }
    @ini_set('zlib.output_compression', '0');
    @set_time_limit(300);
    ignore_user_abort(true);
    status_header(200);
    header('Content-Type: application/vnd.android.package-archive');
    header('Content-Disposition: attachment; filename="Market-Sales-' . preg_replace('/[^A-Za-z0-9._+-]/','-', $m['version_name']) . '.apk"');
    header('Content-Length: ' . (int)$m['size_bytes']);
    header('Accept-Ranges: none');
    header('X-Content-Type-Options: nosniff');
    $sent = 0;
    if ($method === 'GET') {
        while (!feof($fh) && !connection_aborted()) {
            $chunk = fread($fh, 65536);
            if ($chunk === false || $chunk === '') break;
            echo $chunk; $sent += strlen($chunk); flush();
        }
    }
    fclose($fh);
    // Mide bytes entregados por PHP, no garantiza recepción final ni instalación en Android.
    if ($method === 'GET' && $sent === (int)$m['size_bytes'] && !connection_aborted()) record($m, $source);
    exit;
}
add_action('admin_post_ms_apk_download', __NAMESPACE__ . '\\serve');
add_action('admin_post_nopriv_ms_apk_download', __NAMESPACE__ . '\\serve');

function admin_menu() {
    add_submenu_page('market-sales-connect', 'Descargas de Market Sales', 'Descargas', 'manage_options', 'market-sales-downloads', __NAMESPACE__ . '\\admin_page');
}
add_action('admin_menu', __NAMESPACE__ . '\\admin_menu', 30);
function admin_page() {
    if (!current_user_can('manage_options')) return;
    global $wpdb;
    $t = table();
    $today = new \DateTimeImmutable('today', wp_timezone());
    $dates = array($today->format('Y-m-d'), $today->modify('-6 days')->format('Y-m-d'), $today->modify('-29 days')->format('Y-m-d'));
    $totals = $wpdb->get_row($wpdb->prepare("SELECT COALESCE(SUM(downloads),0) total,
        COALESCE(SUM(CASE WHEN day=%s THEN downloads ELSE 0 END),0) today,
        COALESCE(SUM(CASE WHEN day >= %s THEN downloads ELSE 0 END),0) week,
        COALESCE(SUM(CASE WHEN day >= %s THEN downloads ELSE 0 END),0) month FROM $t", ...$dates), ARRAY_A);
    $rows = $wpdb->get_results("SELECT version_code, MAX(version_name) version_name, source, SUM(downloads) total FROM $t GROUP BY version_code,source ORDER BY version_code DESC", ARRAY_A);
    echo '<div class="wrap"><h1>Descargas de Market Sales</h1><p>Transferencias completas contabilizadas por el servidor desde la activación del contador. No representan instalaciones ni usuarios únicos. Los enlaces APK antiguos directos no se cuentan. Web incluye primeras descargas y descargas manuales repetidas.</p>';
    if (!is_array($totals) || !is_array($rows) || $wpdb->last_error) { echo '<div class="notice notice-error"><p>Estadísticas no disponibles; comprueba la instalación del plugin.</p></div></div>'; return; }
    echo '<table class="widefat striped"><thead><tr><th>Total</th><th>Hoy</th><th>7 días</th><th>30 días</th></tr></thead><tbody><tr>';
    foreach (array('total','today','week','month') as $k) echo '<td>' . esc_html(number_format_i18n((int)$totals[$k])) . '</td>';
    echo '</tr></tbody></table><h2>Por versión y origen</h2><table class="widefat striped"><thead><tr><th>Versión</th><th>Origen</th><th>Descargas</th></tr></thead><tbody>';
    foreach ($rows as $row) echo '<tr><td>' . esc_html($row['version_name'] . ' (' . $row['version_code'] . ')') . '</td><td>' . esc_html($row['source']==='update' ? 'Actualizador de app' : 'Web / manual') . '</td><td>' . esc_html(number_format_i18n((int)$row['total'])) . '</td></tr>';
    if (!$rows) echo '<tr><td colspan="3">Todavía no hay transferencias contabilizadas.</td></tr>';
    echo '</tbody></table></div>';
}
