package com.example.reportesseguridad

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(15, java.util.concurrent.TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("SyncReportes", ExistingPeriodicWorkPolicy.KEEP, syncRequest)

        setContent {
            // Paleta basada en el logo REBO (Amarillo fuerte / Dorado)
            val customYellowScheme = lightColorScheme(
                primary = Color(0xFFFFC107), // Amber 500
                onPrimary = Color.Black,
                primaryContainer = Color(0xFFFFD54F),
                onPrimaryContainer = Color.Black,
                secondary = Color(0xFFFFA000),
                onSecondary = Color.Black,
                background = Color(0xFFFAFAFA),
                surface = Color(0xFFFFFFFF),
            )
            MaterialTheme(colorScheme = customYellowScheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReportApp()
                }
            }
        }
    }
}

class TareasArea {
    var equipos by mutableStateOf(true)
    var garrafas by mutableStateOf(true)
    var lucesAmbiente by mutableStateOf(true)
}

val listaAreas = listOf(
    "Gerencia General", "Gerencia Administrativa", "Centro De Inteligencia", "Secretaria Gerencia", 
    "Pasillo Gerencias", "Contabilidad", "Recursos Humanos", "Jefatura Comercial", "Departamento Comercial", 
    "Sala De Reuniones Gerencia", "Recepción", "Pasillo De Acceso Al Estudio", "Estudio 1", "Estudio 2", 
    "Cabina De Sonido", "Control Central", "Control De Emisión", "Sala De Racks", "Sala De Prensa", 
    "Producción Adtd", "Producción Ad", "Producción Deportes", "Sala De Reuniones Prensa", "Gerencia De Prensa", 
    "Área Común", "Almacen Escenografía", "Oficina Aev", "Maquillaje", "Jefatura Digital", "Digital", 
    "Depósito Erds", "Producción Erds", "Oficina Erds", "Técnica", "Sala De Cámaras", "Gerencia Tecnica", 
    "Laboratorio Tecnica", "Jefatura Operaciones", "Sistemas", "Data Center", "Jefatura Sistemas", 
    "Cocina", "Comedor", "Pasillo Piso 5", "Cabina Rqp", "Estudio Rqp", "Almacen Adtd", "Almacen Técnica", 
    "Vestuario", "Almacen Administración", "Producción", "Programación", "Promoción"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportApp() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = context.getSharedPreferences("ReportesPrefs", Context.MODE_PRIVATE)
    
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    
    var verificador by remember { mutableStateOf("") }
    var observaciones by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    
    val estados = remember { 
        val map = mutableMapOf<String, TareasArea>()
        listaAreas.forEach { map[it] = TareasArea() }
        map 
    }

    var yaLlenado by remember { mutableStateOf(prefs.getBoolean("llenado_$today", false)) }
    var hayPendiente by remember { mutableStateOf(prefs.getString("pendiente", null) != null) }

    DisposableEffect(Unit) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
            if (key == "pendiente") {
                hayPendiente = sharedPreferences.getString("pendiente", null) != null
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    var tabIndex by remember { mutableStateOf(0) }
    val tabs = listOf("Reporte", "Info")

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_rebo),
                                contentDescription = "Logo REBO",
                                modifier = Modifier.height(36.dp).padding(end = 8.dp)
                            )
                            Text("REBO Seguridad") 
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    actions = {
                        if (tabIndex == 0 && !yaLlenado) {
                            TextButton(onClick = { 
                                if (verificador.isBlank()) {
                                    Toast.makeText(context, "Falta el nombre", Toast.LENGTH_SHORT).show()
                                } else {
                                    showConfirmDialog = true
                                }
                            }) {
                                Text("ENVIAR", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                )
                TabRow(
                    selectedTabIndex = tabIndex,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = tabIndex == index,
                            onClick = { tabIndex = index },
                            text = { Text(title) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (tabIndex == 0) {
            if (yaLlenado) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(innerPadding).padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_rebo),
                        contentDescription = "Logo REBO",
                        modifier = Modifier.size(150.dp).padding(bottom = 24.dp)
                    )
                    if (hayPendiente) {
                        Text(
                            "✅ Se completó localmente.\n\nEl reporte se enviará en segundo plano cuando el dispositivo se conecte a la red.", 
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    } else {
                        Text(
                            "✅ El reporte de hoy ($today) ya fue completado y enviado.", 
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Text(
                                text = "💡 Todo está marcado como correcto por defecto. Solo desmarca las casillas donde haya alguna observación o problema.",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = verificador,
                            onValueChange = { verificador = it },
                            label = { Text("Nombre del Verificador") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    items(listaAreas, key = { it }) { area ->
                        val estado = estados[area]!!
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(area, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
                                
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = estado.equipos, onCheckedChange = { estado.equipos = it })
                                    Text("Equipos")
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = estado.lucesAmbiente, onCheckedChange = { estado.lucesAmbiente = it })
                                    Text("Luces de ambiente")
                                }
                                if (area == "Estudio 1" || area == "Estudio 2" || area == "Cocina" || area == "Depósito Erds") {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = estado.garrafas, onCheckedChange = { estado.garrafas = it })
                                        Text("Garrafas")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = observaciones,
                            onValueChange = { observaciones = it },
                            label = { Text("Observaciones Generales") },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                        )
                        
                        if (isLoading) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.padding(16.dp))
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                Text("Instrucciones de Uso", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(16.dp))
                
                Text("✅ Todo OK por defecto", style = MaterialTheme.typography.titleMedium)
                Text("Todas las casillas (Equipos, Luces, Garrafas) inician marcadas, asumiendo que todo está en orden.", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
                
                Text("❌ Solo desmarca si hay problemas", style = MaterialTheme.typography.titleMedium)
                Text("Si encuentras luces encendidas que no deberían, o equipos encendidos/fuera de lugar, desmarca la casilla en el área correspondiente.", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
                
                Text("🔥 Garrafas", style = MaterialTheme.typography.titleMedium)
                Text("El parámetro de Garrafas solo se evalúa en: Estudio 1, Estudio 2, Cocina y Depósito Erds.", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
                
                Text("💾 Envío de Reporte", style = MaterialTheme.typography.titleMedium)
                Text("Una vez completado, ingresa tu nombre y envía. Si no tienes conexión a internet, el reporte se guardará en el dispositivo y se enviará automáticamente en cuanto haya conexión.", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    
    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Confirmar Envío") },
            text = { Text("¿Deseas guardar el reporte de seguridad? Solo se puede un reporte por día.") },
            confirmButton = {
                Button(onClick = {
                    showConfirmDialog = false
                    isLoading = true
                    
                    val json = JSONObject().apply {
                        put("verificador", verificador)
                        put("observaciones", observaciones)
                        put("dispositivo", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                        val areasJson = JSONObject()
                        estados.forEach { (nombre, estado) ->
                            val obj = JSONObject().apply {
                                put("equipos", estado.equipos)
                                put("luces_ambiente", estado.lucesAmbiente)
                                if (nombre == "Estudio 1" || nombre == "Estudio 2" || nombre == "Cocina" || nombre == "Depósito Erds") {
                                    put("garrafas", estado.garrafas)
                                }
                            }
                            areasJson.put(nombre.lowercase().replace(" ", "_"), obj)
                        }
                        put("areas", areasJson)
                    }
                    
                    coroutineScope.launch {
                        var errorMsg = ""
                        val guardado = attemptSave(context, json.toString()) { err ->
                            errorMsg = err
                        }
                        isLoading = false
                        if (guardado) {
                            prefs.edit().putBoolean("llenado_$today", true).apply()
                            yaLlenado = true
                            hayPendiente = false
                            Toast.makeText(context, "Reporte enviado a DB", Toast.LENGTH_LONG).show()
                        } else {
                            // Offline
                            prefs.edit().putString("pendiente", json.toString()).apply()
                            prefs.edit().putBoolean("llenado_$today", true).apply()
                            yaLlenado = true
                            hayPendiente = true
                            
                            val constraints = Constraints.Builder()
                                .setRequiredNetworkType(NetworkType.CONNECTED)
                                .build()
                            val syncReq = OneTimeWorkRequestBuilder<SyncWorker>()
                                .setConstraints(constraints)
                                .build()
                            WorkManager.getInstance(context).enqueueUniqueWork("OfflineSync", ExistingWorkPolicy.REPLACE, syncReq)
                            
                            launch(Dispatchers.Main) {
                                // Muestra un Toast dependiendo de si el error fue por falta de red o un fallo en la DB.
                                val msg = if (errorMsg.contains("Fuera de la red")) {
                                    "Guardado Localmente (Sin Red)"
                                } else if (errorMsg.isNotBlank()) {
                                    "Fallo DB: $errorMsg (Guardado Localmente)"
                                } else {
                                    "Guardado Localmente"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }) {
                    Text("Sí, Enviar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

class SyncWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("ReportesPrefs", Context.MODE_PRIVATE)
        val pendiente = prefs.getString("pendiente", null) ?: return Result.success()
        
        if (isInOfficeNetwork(applicationContext)) {
            val exito = attemptSave(applicationContext, pendiente) {}
            if (exito) {
                prefs.edit().remove("pendiente").apply()
                return Result.success()
            }
        }
        return Result.retry()
    }
}

suspend fun attemptSave(context: Context, jsonPayload: String, onLog: (String) -> Unit): Boolean = withContext(Dispatchers.IO) {
    if (!isInOfficeNetwork(context)) {
        onLog("Fuera de la red de la oficina. Guardado en dispositivo.")
        return@withContext false
    }

    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
        var wifiNetwork: android.net.Network? = null
        for (network in connectivityManager.allNetworks) {
            val capabilities = connectivityManager.getNetworkCapabilities(network)
            if (capabilities != null && capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) {
                wifiNetwork = network
                break
            }
        }
        connectivityManager.bindProcessToNetwork(wifiNetwork)
    }

    try {
        Class.forName("org.postgresql.Driver")
        val url = "jdbc:postgresql://192.168.233.165:5432/Bolinet"
        val props = java.util.Properties()
        props.setProperty("user", "postgres")
        props.setProperty("password", "qwerty123")
        props.setProperty("loginTimeout", "3") 
        props.setProperty("socketTimeout", "3")
        
        val conn = DriverManager.getConnection(url, props)
        val stmt = conn.prepareStatement("INSERT INTO reporte_diario (fecha, verificador, checklist, observaciones, dispositivo) VALUES (CURRENT_DATE, ?, ?::jsonb, ?, ?)")
        
        val json = JSONObject(jsonPayload)
        stmt.setString(1, json.getString("verificador"))
        stmt.setString(2, json.getJSONObject("areas").toString())
        stmt.setString(3, json.optString("observaciones", ""))
        stmt.setString(4, json.optString("dispositivo", android.os.Build.MODEL))
        
        val rows = stmt.executeUpdate()
        stmt.close()
        conn.close()
        return@withContext rows > 0
    } catch (e: Exception) {
        e.printStackTrace()
        onLog("Error DB: ${e.message}")
        return@withContext false
    } finally {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            connectivityManager.bindProcessToNetwork(null)
        }
    }
}

fun isInOfficeNetwork(context: Context): Boolean {
    try {
        val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
        while (interfaces.hasMoreElements()) {
            val networkInterface = interfaces.nextElement()
            val addresses = networkInterface.inetAddresses
            while (addresses.hasMoreElements()) {
                val address = addresses.nextElement()
                if (!address.isLoopbackAddress && address is java.net.Inet4Address) {
                    val ip = address.hostAddress
                    // Permitir el rango de la oficina o el del emulador (10.0.2.x) para seguir probando
                    if (ip != null && (ip.startsWith("192.168.233.") || ip.startsWith("10.0.2."))) {
                        return true
                    }
                }
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return false
}
