// app/src/main/java/es/nuskysoftware/marketsales/ui/viewmodel/ArticuloViewModel.kt
package es.nuskysoftware.marketsales.ui.viewmodel

// Responsabilidad: Mantiene el estado de artículos y las acciones de catálogo de la interfaz.

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.nuskysoftware.marketsales.data.local.entity.ArticuloEntity
import es.nuskysoftware.marketsales.data.repository.ArticuloRepository
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.StringResourceManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * ArticuloViewModel V11 - Market Sales
 *
 * ARQUITECTURA REACTIVA:
 * - StateFlow para estados reactivos
 * - Observa cambios en tiempo real
 * - Compatible con sistema híbrido "Reloj Suizo"
 * - Estados de UI para loading, errores, etc.
 * - Validaciones Premium para campos de coste y stock
 */
class ArticuloViewModel(
    private val repository: ArticuloRepository
) : ViewModel() {

    companion object {
        private const val TAG = "ArticuloViewModel"
    }

    // ========== ESTADOS REACTIVOS ==========

    private val _uiState = MutableStateFlow(ArticuloUiState())
    val uiState: StateFlow<ArticuloUiState> = _uiState.asStateFlow()

    // Artículos del usuario actual en tiempo real
    val articulos = repository.getArticulosUsuarioActual()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        Log.d(TAG, "✅ ArticuloViewModel inicializado")
    }

    // ========== OPERACIONES CRUD ==========

    /**
     * Crea un nuevo artículo
     */
    fun crearArticulo(
        nombre: String,
        idCategoria: String,
        precioVenta: Double,
        precioCoste: Double? = null,
        stock: Int? = null,
        controlarStock: Boolean = false,
        controlarCoste: Boolean = false,
        favorito: Boolean = false,
        fotoUri: String? = null
    ) {
        viewModelScope.launch {
            val lang = ConfigurationManager.idioma.value
            _uiState.value = _uiState.value.copy(loading = true, error = null)

            try {
                // Validar datos básicos
                val validacionNombre = validarNombreArticulo(nombre)
                if (validacionNombre != null) {
                    _uiState.value = _uiState.value.copy(loading = false, error = validacionNombre)
                    return@launch
                }

                val validacionPrecio = validarPrecioVenta(precioVenta)
                if (validacionPrecio != null) {
                    _uiState.value = _uiState.value.copy(loading = false, error = validacionPrecio)
                    return@launch
                }

                // Validar nombre duplicado
                if (repository.existeArticuloConNombre(nombre)) {
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        error = StringResourceManager.getString("articulo_nombre_duplicado", lang)
                    )
                    return@launch
                }

                // Validar campos Premium si están activos
                if (controlarCoste && precioCoste != null) {
                    val validacionCoste = validarPrecioCoste(precioCoste)
                    if (validacionCoste != null) {
                        _uiState.value = _uiState.value.copy(loading = false, error = validacionCoste)
                        return@launch
                    }
                }

                if (controlarStock && stock != null) {
                    val validacionStock = validarStock(stock)
                    if (validacionStock != null) {
                        _uiState.value = _uiState.value.copy(loading = false, error = validacionStock)
                        return@launch
                    }
                }

                val articuloId = repository.crearArticulo(
                    nombre = nombre,
                    idCategoria = idCategoria,
                    precioVenta = precioVenta,
                    precioCoste = precioCoste,
                    stock = stock,
                    controlarStock = controlarStock,
                    controlarCoste = controlarCoste,
                    favorito = favorito,
                    fotoUri = fotoUri
                )

                _uiState.value = _uiState.value.copy(
                    loading = false,
                    message = StringResourceManager.getString("articulo_creado_ok", lang),
                    error = null
                )

                Log.d(TAG, "✅ Artículo creado: $nombre (ID: $articuloId)")

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = StringResourceManager
                        .getString("error_creando_articulo", lang)
                        .replace("{0}", e.message ?: "")
                )
                Log.e(TAG, "❌ Error creando artículo", e)
            }
        }
    }

    /**
     * Actualiza un artículo existente
     */
    fun actualizarArticulo(articulo: ArticuloEntity) {
        viewModelScope.launch {
            val lang = ConfigurationManager.idioma.value
            _uiState.value = _uiState.value.copy(loading = true, error = null)

            try {
                // Validar datos básicos
                val validacionNombre = validarNombreArticulo(articulo.nombre)
                if (validacionNombre != null) {
                    _uiState.value = _uiState.value.copy(loading = false, error = validacionNombre)
                    return@launch
                }

                val validacionPrecio = validarPrecioVenta(articulo.precioVenta)
                if (validacionPrecio != null) {
                    _uiState.value = _uiState.value.copy(loading = false, error = validacionPrecio)
                    return@launch
                }

                // Validar nombre duplicado (excluyendo el artículo actual)
                if (repository.existeArticuloConNombre(articulo.nombre, articulo.idArticulo)) {
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        error = StringResourceManager.getString("articulo_nombre_duplicado", lang)
                    )
                    return@launch
                }

                // Validar campos Premium si están activos
                if (articulo.controlarCoste && articulo.precioCoste != null) {
                    val validacionCoste = validarPrecioCoste(articulo.precioCoste)
                    if (validacionCoste != null) {
                        _uiState.value = _uiState.value.copy(loading = false, error = validacionCoste)
                        return@launch
                    }
                }

                if (articulo.controlarStock && articulo.stock != null) {
                    val validacionStock = validarStock(articulo.stock)
                    if (validacionStock != null) {
                        _uiState.value = _uiState.value.copy(loading = false, error = validacionStock)
                        return@launch
                    }
                }

                val exito = repository.actualizarArticulo(articulo)

                if (exito) {
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        message = StringResourceManager.getString("articulo_actualizado_ok", lang),
                        error = null
                    )
                    Log.d(TAG, "✅ Artículo actualizado: ${articulo.nombre}")
                } else {
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        error = StringResourceManager.getString("error_actualizando_articulo", lang)
                    )
                }

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = StringResourceManager
                        .getString("error_actualizando_articulo_detalle", lang)
                        .replace("{0}", e.message ?: "")
                )
                Log.e(TAG, "❌ Error actualizando artículo", e)
            }
        }
    }

    /** Suma unidades al stock actual mediante la transacción específica de inventario. */
    fun registrarEntradaStock(idArticulo: String, unidades: Int) {
        cambiarStockInventario(idArticulo, unidades, esEntrada = true)
    }

    /** Sustituye el stock por el recuento físico y liquida antes las ventas locales pendientes. */
    fun ajustarStockARecuento(idArticulo: String, cantidadContada: Int) {
        cambiarStockInventario(idArticulo, cantidadContada, esEntrada = false)
    }

    /** Ejecuta una modificación de stock y publica el resultado como estado para la pantalla. */
    private fun cambiarStockInventario(idArticulo: String, unidades: Int, esEntrada: Boolean) {
        viewModelScope.launch {
            val lang = ConfigurationManager.idioma.value
            val owner = ConfigurationManager.getCurrentUserId()
            _uiState.value = _uiState.value.copy(loading = true, error = null, message = null)
            try {
                check(!owner.isNullOrBlank()) { "No active account" }
                repository.actualizarStockInventario(idArticulo, owner, unidades, esEntrada)
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    message = StringResourceManager.getString("articulo_actualizado_ok", lang),
                    error = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = StringResourceManager
                        .getString("error_actualizando_articulo_detalle", lang)
                        .replace("{0}", e.message ?: "")
                )
                Log.e(TAG, "No se pudo actualizar el stock desde Inventario", e)
            }
        }
    }

    /**
     * Elimina un artículo
     */
    fun eliminarArticulo(articulo: ArticuloEntity) {
        viewModelScope.launch {
            val lang = ConfigurationManager.idioma.value
            _uiState.value = _uiState.value.copy(loading = true, error = null)

            try {
                val exito = repository.eliminarArticulo(articulo)

                if (exito) {
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        message = StringResourceManager.getString("articulo_eliminado_ok", lang),
                        error = null
                    )
                    Log.d(TAG, "✅ Artículo eliminado: ${articulo.nombre}")
                } else {
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        error = StringResourceManager.getString("error_eliminando_articulo", lang)
                    )
                }

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = StringResourceManager
                        .getString("error_eliminando_articulo_detalle", lang)
                        .replace("{0}", e.message ?: "")
                )
                Log.e(TAG, "❌ Error eliminando artículo", e)
            }
        }
    }

    /**
     * Obtiene un artículo por ID
     */
    suspend fun getArticuloById(id: String): ArticuloEntity? {
        return try {
            repository.getArticuloById(id)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error obteniendo artículo por ID: $id", e)
            null
        }
    }

    /**
     * Obtiene artículos filtrados por categoría
     */
    fun getArticulosByCategoria(categoriaId: String): Flow<List<ArticuloEntity>> {
        return repository.getArticulosByCategoria(categoriaId)
    }

    /**
     * Busca artículos por nombre
     */
    fun searchArticulos(query: String): Flow<List<ArticuloEntity>> {
        return repository.searchArticulos(query)
    }

    // ========== SINCRONIZACIÓN ==========

    /**
     * Fuerza sincronización manual
     */
    fun forzarSincronizacion() {
        viewModelScope.launch {
            val lang = ConfigurationManager.idioma.value
            _uiState.value = _uiState.value.copy(loading = true, error = null)

            try {
                val exito = repository.forzarSincronizacion()

                _uiState.value = _uiState.value.copy(
                    loading = false,
                    message = if (exito)
                        StringResourceManager.getString("sync_completada", lang)
                    else
                        StringResourceManager.getString("sync_error", lang),
                    error = if (!exito)
                        StringResourceManager.getString("sync_no_se_pudo_completar", lang)
                    else null
                )

                Log.d(TAG, if (exito) "✅ Sincronización forzada exitosa" else "⚠️ Error en sincronización forzada")

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = StringResourceManager
                        .getString("sync_error_detalle", lang)
                        .replace("{0}", e.message ?: "")
                )
                Log.e(TAG, "❌ Error en sincronización forzada", e)
            }
        }
    }

    // ========== GESTIÓN DE UI ==========

    fun limpiarMensajes() {
        _uiState.value = _uiState.value.copy(error = null, message = null)
    }

    fun limpiarError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun limpiarMensaje() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    // ========== VALIDACIONES ==========

    fun validarNombreArticulo(nombre: String): String? {
        val lang = ConfigurationManager.idioma.value
        return when {
            nombre.isBlank() -> StringResourceManager.getString("nombre_vacio", lang) // (ya existente)
            nombre.length < 2 -> StringResourceManager.getString("nombre_min_caracteres", lang)
            nombre.length > 100 -> StringResourceManager.getString("nombre_max_caracteres", lang)
            else -> null
        }
    }

    fun validarPrecioVenta(precio: Double): String? {
        val lang = ConfigurationManager.idioma.value
        return when {
            precio < 0 -> StringResourceManager.getString("precio_negativo", lang)
            precio > 999999.99 -> StringResourceManager.getString("precio_demasiado_alto", lang)
            else -> null
        }
    }

    fun validarPrecioCoste(precio: Double): String? {
        val lang = ConfigurationManager.idioma.value
        return when {
            precio < 0 -> StringResourceManager.getString("precio_coste_negativo", lang)
            precio > 999999.99 -> StringResourceManager.getString("precio_coste_demasiado_alto", lang)
            else -> null
        }
    }

    fun validarStock(stock: Int): String? {
        val lang = ConfigurationManager.idioma.value
        return when {
            stock < 0 -> StringResourceManager.getString("stock_negativo", lang)
            stock > 999999 -> StringResourceManager.getString("stock_demasiado_alto", lang)
            else -> null
        }
    }

    // ========== UTILIDADES ==========

    val totalArticulos: StateFlow<Int> = articulos
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val tieneArticulos: StateFlow<Boolean> = articulos
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val articulosFavoritos: StateFlow<List<ArticuloEntity>> = articulos
        .map { lista -> lista.filter { it.favorito } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val articulosStockBajo: StateFlow<List<ArticuloEntity>> = articulos
        .map { lista ->
            lista.filter { articulo ->
                articulo.controlarStock && articulo.stock != null && articulo.stock < 5
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/**
 * Estado de la UI del ArticuloViewModel
 */
data class ArticuloUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null
)
