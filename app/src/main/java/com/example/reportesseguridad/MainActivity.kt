package com.example.reportesseguridad

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
        setContent {
            MaterialTheme {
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

@Composable
fun ReportApp() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = context.getSharedPreferences("ReportesPrefs", Context.MODE_PRIVATE)
    
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    
    var verificador by remember { mutableStateOf("") }
    var observaciones by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    
    // ponytail: en vez de escribir 48 veces lo mismo, creamos un mapa y lo renderizamos dinámicamente.
    val estados = remember { 
        val map = mutableMapOf<String, TareasArea>()
        listaAreas.forEach { map[it] = TareasArea() }
        map 
    }

    val yaLlenado = prefs.getBoolean("llenado_$today", false)

    if (yaLlenado) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text("✅ El reporte de hoy ($today) ya fue completado.")
        }
        return
    }

    LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Reporte Diario de Seguridad", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = verificador,
                onValueChange = { verificador = it },
                label = { Text("Nombre del Verificador") },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            )
        }

        items(listaAreas) { area ->
            val estado = estados[area]!!
            Card(modifier = Modifier.fillMaxWidth()) {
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

            Button(
                onClick = {
                    if (verificador.isBlank()) {
                        Toast.makeText(context, "Falta el nombre", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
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
                            // Formato snake_case para la DB
                            areasJson.put(nombre.lowercase().replace(" ", "_"), obj)
                        }
                        put("areas", areasJson)
                    }
                    
                    coroutineScope.launch {
                        val guardado = attemptSave(json.toString())
                        isLoading = false
                        if (guardado) {
                            prefs.edit().putBoolean("llenado_$today", true).apply()
                            Toast.makeText(context, "Reporte enviado a DB", Toast.LENGTH_LONG).show()
                        } else {
                            prefs.edit().putString("pendiente", json.toString()).apply()
                            prefs.edit().putBoolean("llenado_$today", true).apply()
                            Toast.makeText(context, "Guardado LOCALMENTE (Offline)", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)
            ) {
                Text(if (isLoading) "Guardando..." else "Enviar Reporte")
            }
        }
    }
}

suspend fun attemptSave(jsonPayload: String): Boolean = withContext(Dispatchers.IO) {
    if (!isOnCorrectNetwork()) return@withContext false
    try {
        Class.forName("org.postgresql.Driver")
        val url = "jdbc:postgresql://192.168.1.4:5432/Bolinet" // CAMBIAR DB
        val props = java.util.Properties()
        props.setProperty("user", "postgres")
        props.setProperty("password", "qwerty123") // CAMBIAR CONTRASEÑA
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
        return@withContext false
    }
}

fun isOnCorrectNetwork(): Boolean {
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        for (intf in interfaces) {
            val addrs = intf.inetAddresses
            for (addr in addrs) {
                if (!addr.isLoopbackAddress && addr is Inet4Address) {
                    val ip = addr.hostAddress
                    if (ip != null && ip.startsWith("192.168.1.")) {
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
