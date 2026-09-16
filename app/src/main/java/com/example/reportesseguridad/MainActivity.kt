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
import java.net.Inet4Address
import java.net.NetworkInterface
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(15, java.util.concurrent.TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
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
    var equiposApagados by mutableStateOf(false)
    var garrafasGas by mutableStateOf(false)
    var lucesAmbiente by mutableStateOf(false)
    var lucesApagadas by mutableStateOf(false)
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

    if (yaLlenado) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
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
        return
    }

    Scaffold(
        topBar = {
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
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OutlinedTextField(
                    value = verificador,
                    onValueChange = { verificador = it },
                    label = { Text("Nombre del Verificador") },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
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
                            Checkbox(checked = estado.equiposApagados, onCheckedChange = { estado.equiposApagados = it })
                            Text("Equipos apagados")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = estado.garrafasGas, onCheckedChange = { estado.garrafasGas = it })
                            Text("Garrafas de gas")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = estado.lucesAmbiente, onCheckedChange = { estado.lucesAmbiente = it })
                            Text("Luces ambiente")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = estado.lucesApagadas, onCheckedChange = { estado.lucesApagadas = it })
                            Text("Luces apagadas")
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
                        val areasJson = JSONObject()
                        estados.forEach { (nombre, estado) ->
                            val obj = JSONObject().apply {
                                put("equipos_apagados", estado.equiposApagados)
                                put("garrafas_gas", estado.garrafasGas)
                                put("luces_ambiente", estado.lucesAmbiente)
                                put("luces_apagadas", estado.lucesApagadas)
                            }
                            areasJson.put(nombre.lowercase().replace(" ", "_"), obj)
                        }
                        put("areas", areasJson)
                    }
                    
                    coroutineScope.launch {
                        val guardado = attemptSave(context, json.toString()) {}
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
                            
                            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                            val syncReq = OneTimeWorkRequestBuilder<SyncWorker>()
                                .setConstraints(constraints)
                                .build()
                            WorkManager.getInstance(context).enqueueUniqueWork("OfflineSync", ExistingWorkPolicy.REPLACE, syncReq)
                            
                            Toast.makeText(context, "Guardado Localmente", Toast.LENGTH_LONG).show()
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

// Background Worker para sincronización constante
class SyncWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("ReportesPrefs", Context.MODE_PRIVATE)
        val pendiente = prefs.getString("pendiente", null) ?: return Result.success()
        
        if (isNetworkAvailable(applicationContext)) {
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
    if (!isNetworkAvailable(context)) {
        onLog("Fuera de la red de la oficina. Guardado en dispositivo.")
        return@withContext false
    }
    
    try {
        Class.forName("org.postgresql.Driver")
        val url = "jdbc:postgresql://192.168.1.4:5432/Bolinet"
        val props = java.util.Properties()
        props.setProperty("user", "postgres")
        props.setProperty("password", "qwerty123")
        props.setProperty("loginTimeout", "3") 
        props.setProperty("socketTimeout", "3")
        
        val conn = DriverManager.getConnection(url, props)
        val stmt = conn.prepareStatement("INSERT INTO reporte_diario (fecha, verificador, checklist, observaciones) VALUES (CURRENT_DATE, ?, ?::jsonb, ?)")
        
        val json = JSONObject(jsonPayload)
        stmt.setString(1, json.getString("verificador"))
        stmt.setString(2, json.getJSONObject("areas").toString())
        stmt.setString(3, json.optString("observaciones", ""))
        
        val rows = stmt.executeUpdate()
        stmt.close()
        conn.close()
        return@withContext rows > 0
    } catch (e: Exception) {
        e.printStackTrace()
        onLog("Error DB: ${e.message}")
        return@withContext false
    }
}

fun isNetworkAvailable(context: Context): Boolean {
    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
    val activeNetworkInfo = connectivityManager.activeNetworkInfo
    return activeNetworkInfo != null && activeNetworkInfo.isConnected
}
