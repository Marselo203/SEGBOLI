# Reportes Seguridad (Android)

Aplicación Android (minSdk 26) para gestionar checklists de seguridad diaria en oficinas e instalaciones.
Construida con **Kotlin** y **Jetpack Compose**.

## Características (Minimum Viable Product)
*   **Formulario Dinámico:** Renderiza 48 áreas basadas en un checklist oficial, con 4 tareas de validación por área (Equipos, Garrafas, Luces Ambiente, Luces Apagadas).
*   **Conexión Directa:** Usa JDBC nativo para conectarse directo a PostgreSQL sin necesidad de API intermedia (diseñado para uso interno/LAN).
*   **Offline First / Auto-Sync:** Valida la IP del dispositivo. Si estás en la red de la empresa (`192.168.233.0/24`), hace el `INSERT` directo. Si no, guarda un JSON en caché local (SharedPreferences).
*   **Validación Diaria:** Restringe el llenado a un (1) solo reporte por día por dispositivo.

## Requisitos de la Base de Datos
Requiere una tabla simple con un campo `JSONB` en PostgreSQL:

```sql
CREATE TABLE reporte_diario (
    id SERIAL PRIMARY KEY,
    fecha DATE NOT NULL UNIQUE,
    dispositivo VARCHAR(50) DEFAULT 'Samsung Galaxy A5',
    verificador VARCHAR(100) NOT NULL,
    checklist JSONB NOT NULL,
    observaciones TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);
```

## Configuración
1. Abrir en Android Studio.
2. En `MainActivity.kt`, línea ~129, actualiza las credenciales de JDBC (IP, Base de Datos, Usuario y Contraseña).
3. Compilar e instalar.
