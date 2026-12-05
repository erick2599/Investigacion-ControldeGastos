package com.example.controldegastos.data

import android.net.Uri
import android.util.Log
import com.example.controldegastos.domain.Fechas
import com.example.controldegastos.domain.Recurrencia
import com.example.controldegastos.model.Gasto
import com.example.controldegastos.model.Ingreso
import com.example.controldegastos.model.PresupuestoConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Implementación de Firestore + Storage.
 *
 * Reglas de diseño:
 * - Los documentos viven bajo `usuarios/{uid}` (no bajo el email).
 * - Los listeners se cancelan con `awaitClose`, evitando fugas.
 * - Los recibos se suben a Storage y se guarda la URL de descarga.
 */
class FirebaseGastosRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) : GastosRepository {

    override fun observarGastos(): Flow<List<Gasto>> =
        observarColeccion(
            nombre = "gastos",
            convertir = { doc ->
                doc.toObject(Gasto::class.java)?.copy(id = doc.id)
            }
        ).map { gastos ->
            gastos.sortedByDescending { Fechas.fechaOrdenable(it.fechaMillis, it.fecha) }
        }

    override fun observarIngresos(): Flow<List<Ingreso>> =
        observarColeccion(
            nombre = "ingresos",
            convertir = { doc ->
                doc.toObject(Ingreso::class.java)?.copy(id = doc.id)
            }
        ).map { ingresos ->
            ingresos.sortedByDescending { Fechas.fechaOrdenable(it.fechaMillis, it.fecha) }
        }

    override fun observarPresupuesto(): Flow<PresupuestoConfig> = callbackFlow {
        val usuario = usuarioRef()
        if (usuario == null) {
            trySend(PresupuestoConfig())
            awaitClose { }
            return@callbackFlow
        }

        val registro = usuario.collection("configuracion")
            .document("presupuesto")
            .addSnapshotListener { documento, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val config = documento
                    ?.takeIf { it.exists() }
                    ?.toObject(PresupuestoConfig::class.java)
                    ?: PresupuestoConfig()
                trySend(config)
            }
        awaitClose { registro.remove() }
    }

    override suspend fun obtenerNombreUsuario(): String? = resultado {
        val referencia = usuarioRef() ?: return@resultado auth.currentUser?.displayName
        val documento = referencia.get().await()
        if (documento.exists()) {
            documento.getString("nombre")?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName
        } else {
            auth.currentUser?.displayName
        }
    }.getOrNull()

    override suspend fun agregarGasto(gasto: Gasto, reciboUri: Uri?): Result<Gasto> =
        resultado { guardarGasto(gasto, reciboUri) }

    override suspend fun actualizarGasto(gasto: Gasto, reciboUri: Uri?): Result<Gasto> =
        resultado { guardarGasto(gasto, reciboUri) }

    override suspend fun agregarIngreso(ingreso: Ingreso): Result<Unit> =
        resultado { guardarIngreso(ingreso) }

    override suspend fun actualizarIngreso(ingreso: Ingreso): Result<Unit> =
        resultado { guardarIngreso(ingreso) }

    override suspend fun eliminarGasto(gasto: Gasto): Result<Unit> = resultado {
        val usuario = usuarioRef() ?: error("No hay una sesión activa")
        usuario.collection("gastos")
            .document(gasto.id)
            .delete()
            .await()

        gasto.rutaReciboStorage?.takeIf { it.isNotBlank() }?.let { ruta ->
            runCatching { storage.reference.child(ruta).delete().await() }
        }
    }

    override suspend fun eliminarIngreso(ingreso: Ingreso): Result<Unit> = resultado {
        val usuario = usuarioRef() ?: error("No hay una sesión activa")
        usuario.collection("ingresos")
            .document(ingreso.id)
            .delete()
            .await()
    }

    override suspend fun guardarPresupuesto(config: PresupuestoConfig): Result<Unit> = resultado {
        val usuario = usuarioRef() ?: error("No hay una sesión activa")
        usuario.collection("configuracion")
            .document("presupuesto")
            .set(config)
            .await()
    }

    /**
     * Genera una copia de cada ingreso fijo recurrente para los meses que falten
     * desde su creación hasta el mes actual. El cursor `ultimoMesGenerado` evita
     * duplicados y que reaparezca un mes que el usuario borró a propósito.
     */
    override suspend fun sincronizarIngresosFijos(): Result<Unit> = resultado {
        val usuario = usuarioRef() ?: return@resultado
        val coleccion = usuario.collection("ingresos")
        val documentos = coleccion.get().await().documents
        val ingresos = documentos.mapNotNull { documento ->
            documento.toObject(Ingreso::class.java)?.copy(id = documento.id)
        }
        val idsExistentes = ingresos.map { it.id }.toSet()
        val mesActual = Recurrencia.mesDe(System.currentTimeMillis())
        val lote = db.batch()
        var hayCambios = false

        ingresos.filter { it.esPlantillaRecurrente }.forEach { plantilla ->
            val fechaPlantilla = Fechas.fechaOrdenable(plantilla.fechaMillis, plantilla.fecha)
            if (fechaPlantilla <= 0L) return@forEach

            val mesInicio = Recurrencia.mesDe(fechaPlantilla)
            val desde = Recurrencia.parsearClave(plantilla.ultimoMesGenerado)
                ?.takeIf { it >= mesInicio }
                ?: mesInicio
            if (desde >= mesActual) return@forEach

            Recurrencia.mesesDespuesDe(desde, mesActual).forEach { mes ->
                val id = "fijo-${plantilla.id}-${mes.clave}"
                if (id !in idsExistentes) {
                    val millis = Recurrencia.fechaEnMes(mes, fechaPlantilla)
                    val copia = plantilla.copy(
                        id = id,
                        fecha = Fechas.formatear(millis),
                        fechaMillis = millis,
                        recurrente = false,
                        origenFijoId = plantilla.id,
                        ultimoMesGenerado = null
                    )
                    lote.set(coleccion.document(id), copia)
                    hayCambios = true
                }
            }

            lote.set(
                coleccion.document(plantilla.id),
                mapOf("ultimoMesGenerado" to mesActual.clave),
                SetOptions.merge()
            )
            hayCambios = true
        }

        if (hayCambios) lote.commit().await()
    }

    /**
     * Genera una copia de cada gasto fijo recurrente para los meses que falten
     * desde su creación hasta el mes actual. El cursor `ultimoMesGenerado`
     * evita duplicados y que reaparezca un mes que el usuario borró a
     * propósito. Las copias no heredan el recibo: cada mes puede tener el suyo.
     */
    override suspend fun sincronizarGastosFijos(): Result<Unit> = resultado {
        val usuario = usuarioRef() ?: return@resultado
        val coleccion = usuario.collection("gastos")
        val documentos = coleccion.get().await().documents
        val gastos = documentos.mapNotNull { documento ->
            documento.toObject(Gasto::class.java)?.copy(id = documento.id)
        }
        val idsExistentes = gastos.map { it.id }.toSet()
        val mesActual = Recurrencia.mesDe(System.currentTimeMillis())
        val lote = db.batch()
        var hayCambios = false

        gastos.filter { it.esPlantillaRecurrente }.forEach { plantilla ->
            val fechaPlantilla = Fechas.fechaOrdenable(plantilla.fechaMillis, plantilla.fecha)
            if (fechaPlantilla <= 0L) return@forEach

            val mesInicio = Recurrencia.mesDe(fechaPlantilla)
            val desde = Recurrencia.parsearClave(plantilla.ultimoMesGenerado)
                ?.takeIf { it >= mesInicio }
                ?: mesInicio
            if (desde >= mesActual) return@forEach

            Recurrencia.mesesDespuesDe(desde, mesActual).forEach { mes ->
                val id = "gasto-fijo-${plantilla.id}-${mes.clave}"
                if (id !in idsExistentes) {
                    val millis = Recurrencia.fechaEnMes(mes, fechaPlantilla)
                    val copia = plantilla.copy(
                        id = id,
                        fecha = Fechas.formatear(millis),
                        fechaMillis = millis,
                        recurrente = false,
                        origenFijoId = plantilla.id,
                        ultimoMesGenerado = null,
                        rutaFotoRecibo = null,
                        rutaReciboStorage = null
                    )
                    lote.set(coleccion.document(id), copia)
                    hayCambios = true
                }
            }

            lote.set(
                coleccion.document(plantilla.id),
                mapOf("ultimoMesGenerado" to mesActual.clave),
                SetOptions.merge()
            )
            hayCambios = true
        }

        if (hayCambios) lote.commit().await()
    }

    /**
     * Crea o actualiza un gasto. Si se adjunta un recibo nuevo se sube con un
     * nombre único; si la escritura falla se borra el archivo recién subido y el
     * gasto anterior queda intacto. Al reemplazar un recibo se elimina el viejo
     * solo después de guardar el documento.
     */
    private suspend fun guardarGasto(gasto: Gasto, reciboUri: Uri?): Gasto {
        val usuario = usuarioRef() ?: error("No hay una sesión activa")
        val uid = auth.currentUser?.uid ?: error("No hay una sesión activa")

        var reciboSubido: String? = null
        var gastoFinal = gasto

        try {
            if (reciboUri != null) {
                val reciboRef = storage.reference.child(
                    "usuarios/$uid/recibos/${gasto.id}-${System.currentTimeMillis()}.jpg"
                )
                reciboRef.putFile(reciboUri).await()
                val url = reciboRef.downloadUrl.await().toString()
                reciboSubido = reciboRef.path
                gastoFinal = gasto.copy(
                    rutaFotoRecibo = url,
                    rutaReciboStorage = reciboRef.path
                )
            }

            // Al crear una plantilla fija, el mes de inicio es su primer registro.
            // El cursor evita que la sincronización genere una copia duplicada.
            val normalizado = if (
                gastoFinal.esPlantillaRecurrente && gastoFinal.ultimoMesGenerado == null
            ) {
                val fecha = Fechas.fechaOrdenable(gastoFinal.fechaMillis, gastoFinal.fecha)
                    .takeIf { it > 0L } ?: System.currentTimeMillis()
                gastoFinal.copy(ultimoMesGenerado = Recurrencia.claveMes(fecha))
            } else {
                gastoFinal
            }

            val coleccion = usuario.collection("gastos")
            coleccion.document(normalizado.id).set(normalizado).await()

            // Si se edita la plantilla, el mes en curso refleja los nuevos datos
            // sin tocar los meses ya cerrados ni reutilizar el recibo de otro mes.
            if (normalizado.esPlantillaRecurrente) {
                val idCopia = "gasto-fijo-${normalizado.id}-" +
                    Recurrencia.claveMes(System.currentTimeMillis())
                val copia = coleccion.document(idCopia)
                if (copia.get().await().exists()) {
                    copia.set(
                        mapOf(
                            "titulo" to normalizado.titulo,
                            "monto" to normalizado.monto,
                            "categoriaLaboral" to normalizado.categoriaLaboral
                        ),
                        SetOptions.merge()
                    ).await()
                }
            }

            val rutaAnterior = gasto.rutaReciboStorage
            if (rutaAnterior != null && rutaAnterior != normalizado.rutaReciboStorage) {
                runCatching { storage.reference.child(rutaAnterior).delete().await() }
            }
            return normalizado
        } catch (e: Exception) {
            // Si la escritura falla después de subir la foto, no dejamos huérfanos.
            reciboSubido?.let { ruta ->
                runCatching { storage.reference.child(ruta).delete().await() }
            }
            throw e
        }
    }

    private suspend fun guardarIngreso(ingreso: Ingreso) {
        val usuario = usuarioRef() ?: error("No hay una sesión activa")
        val ahora = System.currentTimeMillis()

        // Al crear una plantilla fija, el mes de inicio es su primer registro.
        // El cursor evita que la sincronización genere una copia duplicada.
        val normalizado = if (ingreso.esPlantillaRecurrente && ingreso.ultimoMesGenerado == null) {
            val fecha = Fechas.fechaOrdenable(ingreso.fechaMillis, ingreso.fecha)
                .takeIf { it > 0L } ?: ahora
            ingreso.copy(ultimoMesGenerado = Recurrencia.claveMes(fecha))
        } else {
            ingreso
        }

        val coleccion = usuario.collection("ingresos")
        coleccion.document(normalizado.id).set(normalizado).await()

        // Si se edita la plantilla, el mes en curso debe reflejar el nuevo monto
        // sin tocar los meses ya cerrados.
        if (normalizado.esPlantillaRecurrente) {
            val idCopia = "fijo-${normalizado.id}-${Recurrencia.claveMes(ahora)}"
            val copia = coleccion.document(idCopia)
            if (copia.get().await().exists()) {
                copia.set(
                    mapOf(
                        "concepto" to normalizado.concepto,
                        "monto" to normalizado.monto,
                        "categoria" to normalizado.categoria
                    ),
                    SetOptions.merge()
                ).await()
            }
        }
    }

    /**
     * Migración única desde `usuarios/{email}` a `usuarios/{uid}`.
     *
     * Se copian primero todas las subcolecciones, después el perfil y solo al
     * final se borra la ruta antigua. Si algo falla, el proceso es idempotente
     * y se puede reintentar en el siguiente inicio de sesión.
     */
    override suspend fun migrarDatosLegacy(): Result<Unit> = resultado {
        val usuario = auth.currentUser ?: return@resultado
        val uid = usuario.uid
        val email = usuario.email?.trim() ?: return@resultado
        if (uid == email) return@resultado

        val referenciaNueva = db.collection("usuarios").document(uid)
        val legacy = buscarPerfilLegacy(email) ?: return@resultado
        val referenciaLegacy = legacy.first
        val perfilLegacy = legacy.second

        copiarColeccion(
            origen = referenciaLegacy.collection("gastos"),
            destino = referenciaNueva.collection("gastos")
        )
        copiarColeccion(
            origen = referenciaLegacy.collection("ingresos"),
            destino = referenciaNueva.collection("ingresos")
        )

        // Se combina con lo que ya exista en la ruta nueva. El perfil se escribe
        // al final para que un fallo no marque la migración como completada
        // antes de copiar los movimientos.
        referenciaNueva.set(perfilLegacy.data.orEmpty(), SetOptions.merge()).await()

        eliminarColeccion(referenciaLegacy.collection("gastos"))
        eliminarColeccion(referenciaLegacy.collection("ingresos"))
        referenciaLegacy.delete().await()
    }

    /**
     * Borra primero los recibos y los documentos del usuario y solo al final la
     * cuenta de Authentication. Así, si algo falla, el usuario puede volver a
     * iniciar sesión y reintentar la eliminación sin quedarse sin acceso.
     */
    override suspend fun eliminarCuenta(): Result<Unit> = resultado {
        val usuario = auth.currentUser ?: error("No hay una sesión activa")
        val uid = usuario.uid
        val referencia = db.collection("usuarios").document(uid)

        eliminarDatosDeUsuario(referencia)

        // La ruta antigua por email puede quedar si la migración no llegó a
        // correr. Se intenta borrar también, sin bloquear la eliminación.
        val email = usuario.email?.trim()
        if (!email.isNullOrBlank() && email != uid) {
            listOf(email, email.lowercase()).distinct().forEach { candidato ->
                if (candidato == uid) return@forEach
                val legacy = db.collection("usuarios").document(candidato)
                try {
                    if (legacy.get().await().exists()) {
                        eliminarDatosDeUsuario(legacy)
                        legacy.delete().await()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudieron eliminar los datos antiguos", e)
                }
            }
        }

        referencia.delete().await()
        usuario.delete().await()
    }

    private suspend fun eliminarDatosDeUsuario(referencia: DocumentReference) {
        val gastos = referencia.collection("gastos").get().await().documents
            .mapNotNull { documento ->
                documento.toObject(Gasto::class.java)?.copy(id = documento.id)
            }

        // Sin los documentos no sabríamos qué archivos borrar de Storage.
        gastos.forEach { gasto ->
            gasto.rutaReciboStorage?.takeIf { it.isNotBlank() }?.let { ruta ->
                eliminarRecibo(ruta)
            }
        }

        eliminarColeccion(referencia.collection("gastos"))
        eliminarColeccion(referencia.collection("ingresos"))
        eliminarColeccion(referencia.collection("configuracion"))
    }

    private suspend fun eliminarRecibo(ruta: String) {
        try {
            storage.reference.child(ruta).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Un archivo ya desaparecido no debe impedir borrar la cuenta.
            Log.w(TAG, "No se pudo eliminar el recibo $ruta", e)
        }
    }

    /**
     * La versión antigua usaba el email tal como se escribió, sin normalizar.
     * Se prueban las dos variantes para no perder datos si había mayúsculas.
     */
    private suspend fun buscarPerfilLegacy(
        email: String
    ): Pair<DocumentReference, DocumentSnapshot>? {
        for (candidato in listOf(email, email.lowercase()).distinct()) {
            val referencia = db.collection("usuarios").document(candidato)
            val documento = referencia.get().await()
            if (documento.exists()) return referencia to documento
        }
        return null
    }

    private fun <T> observarColeccion(
        nombre: String,
        convertir: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = callbackFlow {
        val usuario = usuarioRef()
        if (usuario == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registro = usuario.collection(nombre)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val lista = snapshot?.documents?.mapNotNull(convertir).orEmpty()
                trySend(lista)
            }
        awaitClose { registro.remove() }
    }

    private suspend fun copiarColeccion(
        origen: CollectionReference,
        destino: CollectionReference,
        tamanoLote: Long = 400
    ) {
        var ultimo: DocumentSnapshot? = null
        while (true) {
            var consulta = origen.orderBy(FieldPath.documentId()).limit(tamanoLote)
            if (ultimo != null) consulta = consulta.startAfter(ultimo)

            val documentos = consulta.get().await().documents
            if (documentos.isEmpty()) break

            val lote = db.batch()
            documentos.forEach { documento ->
                lote.set(destino.document(documento.id), documento.data.orEmpty())
            }
            lote.commit().await()

            ultimo = documentos.last()
            if (documentos.size < tamanoLote) break
        }
    }

    private suspend fun eliminarColeccion(
        coleccion: CollectionReference,
        tamanoLote: Long = 400
    ) {
        while (true) {
            val documentos = coleccion
                .orderBy(FieldPath.documentId())
                .limit(tamanoLote)
                .get()
                .await()
                .documents
            if (documentos.isEmpty()) break

            val lote = db.batch()
            documentos.forEach { lote.delete(it.reference) }
            lote.commit().await()
            if (documentos.size < tamanoLote) break
        }
    }

    private fun usuarioRef(): DocumentReference? {
        val uid = auth.currentUser?.uid ?: return null
        return db.collection("usuarios").document(uid)
    }

    private suspend fun <T> resultado(bloque: suspend () -> T): Result<T> =
        try {
            Result.success(bloque())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Error de Firebase", e)
            Result.failure(e)
        }

    private companion object {
        const val TAG = "GastosRepository"
    }
}
