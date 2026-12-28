package com.infinitegalaxy

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val GalaxyBackground = Color(0xFF080812)
private val GalaxySurface = Color(0xFF171426)
private val GalaxyPurple = Color(0xFF9B75FF)
private val GalaxyBlue = Color(0xFF527CFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { InfiniteGalaxyApp() }
    }
}

@Composable
fun InfiniteGalaxyApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("galaxy_library", 0) }
    val games = remember {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("rom_uris", emptySet()) ?: emptySet())
        }
    }
    val favorites = remember {
        mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("favorite_uris", emptySet()) ?: emptySet())
        }
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedGame by remember { mutableStateOf<Pair<String, String>?>(null) }

    val romPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
            if (!name.lowercase().endsWith(".nds")) {
                Toast.makeText(context, "Selecciona un archivo de juego .nds", Toast.LENGTH_LONG).show()
            } else if (uri.toString() !in games) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                    // Some document providers do not offer persistable permissions.
                }
                games.add(uri.toString())
                prefs.edit().putStringSet("rom_uris", games.toSet()).apply()
                Toast.makeText(context, "$name agregado a tu biblioteca", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Ese juego ya está en tu biblioteca", Toast.LENGTH_SHORT).show()
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = GalaxyPurple,
            secondary = GalaxyBlue,
            background = GalaxyBackground,
            surface = GalaxySurface
        )
    ) {
        Scaffold(
            containerColor = GalaxyBackground,
            bottomBar = {
                if (selectedGame == null) {
                    NavigationBar(containerColor = Color(0xFF141120)) {
                        val tabs = listOf("Inicio", "Juegos", "Favoritos", "Ajustes")
                        val icons = listOf("✧", "▣", "★", "⚙")
                        tabs.forEachIndexed { index, label ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = { Text(icons[index], fontSize = 20.sp) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = if (selectedGame == null) {
                    Modifier.fillMaxSize().background(GalaxyBackground)
                        .padding(padding).padding(horizontal = 18.dp, vertical = 16.dp)
                } else {
                    Modifier.fillMaxSize().background(GalaxyBackground)
                }
            ) {
                if (selectedGame != null) {
                    val game = selectedGame!!
                    EmulatorScreen(
                        uri = game.first,
                        gameName = game.second,
                        onExit = { selectedGame = null }
                    )
                } else {
                when (selectedTab) {
                    0 -> HomeScreen(onOpenLibrary = { selectedTab = 1 })
                    1 -> LibraryScreen(
                        games = games,
                        favorites = favorites,
                        onImport = { romPicker.launch(arrayOf("*/*")) },
                        onToggleFavorite = { uri ->
                            if (uri in favorites) favorites.remove(uri) else favorites.add(uri)
                            prefs.edit().putStringSet("favorite_uris", favorites.toSet()).apply()
                        },
                        onTryGame = { rawUri ->
                            val gameUri = Uri.parse(rawUri)
                            selectedGame = rawUri to queryDisplayName(context, gameUri)
                        },
                        onRemove = { uri ->
                            games.remove(uri)
                            favorites.remove(uri)
                            prefs.edit()
                                .putStringSet("rom_uris", games.toSet())
                                .putStringSet("favorite_uris", favorites.toSet())
                                .apply()
                        }
                    )
                    2 -> LibraryScreen(
                        games = games.filter { it in favorites },
                        favorites = favorites,
                        onImport = { romPicker.launch(arrayOf("*/*")) },
                        onToggleFavorite = { uri ->
                            favorites.remove(uri)
                            prefs.edit().putStringSet("favorite_uris", favorites.toSet()).apply()
                        },
                        onTryGame = { rawUri ->
                            val gameUri = Uri.parse(rawUri)
                            selectedGame = rawUri to queryDisplayName(context, gameUri)
                        },
                        onRemove = { uri ->
                            games.remove(uri)
                            favorites.remove(uri)
                            prefs.edit().putStringSet("rom_uris", games.toSet())
                                .putStringSet("favorite_uris", favorites.toSet()).apply()
                        },
                        favoritesOnly = true
                    )
                    else -> SettingsScreen(gameCount = games.size)
                }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onOpenLibrary: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        Text("✧", color = GalaxyPurple, fontSize = 54.sp)
        Text("INFINITE GALAXY", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("EXPLORE · PLAY · CUSTOMIZE", color = GalaxyBlue, fontSize = 11.sp, letterSpacing = 3.sp)
        Spacer(Modifier.height(28.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = GalaxySurface)
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("Tu universo Nintendo DS", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Organiza tus juegos y prepara tu biblioteca para las próximas funciones de emulación.", color = Color.LightGray, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onOpenLibrary, modifier = Modifier.fillMaxWidth()) {
                    Text("Abrir biblioteca")
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        StatusCard("BIBLIOTECA", "Importación de archivos .nds disponible")
        Spacer(Modifier.height(10.dp))
        StatusCard("MOTOR NDS", "En desarrollo · aún no ejecuta juegos")
        Spacer(Modifier.weight(1f))
        Text("INFINITE GALAXY  ·  v0.2.0", color = Color.Gray, fontSize = 11.sp)
    }
}

@Composable
private fun StatusCard(title: String, detail: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF11101D)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = GalaxyPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Color.LightGray, fontSize = 13.sp)
        }
    }
}

@Composable
private fun LibraryScreen(
    games: List<String>,
    favorites: List<String>,
    onImport: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTryGame: (String) -> Unit,
    onRemove: (String) -> Unit,
    favoritesOnly: Boolean = false
) {
    Column(Modifier.fillMaxSize()) {
        Text(if (favoritesOnly) "Favoritos" else "Biblioteca", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Tus archivos de Nintendo DS", color = Color.LightGray, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
            Text("＋  Importar juego .nds")
        }
        Spacer(Modifier.height(12.dp))
        if (games.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = GalaxySurface)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("✧", color = GalaxyPurple, fontSize = 36.sp)
                    Text(if (favoritesOnly) "Todavía no tienes favoritos" else "Tu biblioteca está vacía", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Importa una copia de un juego .nds que tengas legalmente.", color = Color.LightGray, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(games, key = { it }) { rawUri ->
                    val uri = Uri.parse(rawUri)
                    val name = queryDisplayName(LocalContext.current, uri)
                    Card(colors = CardDefaults.cardColors(containerColor = GalaxySurface), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("▣", color = GalaxyBlue, fontSize = 25.sp)
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Nintendo DS · .nds", color = Color.LightGray, fontSize = 11.sp)
                                }
                                TextButton(onClick = { onToggleFavorite(rawUri) }) {
                                    Text(if (rawUri in favorites) "★" else "☆", color = GalaxyPurple, fontSize = 22.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onTryGame(rawUri) }, modifier = Modifier.weight(1f)) { Text("Probar") }
                                TextButton(onClick = { onRemove(rawUri) }) { Text("Quitar") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(gameCount: Int) {
    Column(Modifier.fillMaxSize()) {
        Text("Ajustes", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        StatusCard("VERSIÓN", "Infinite Galaxy 0.2.0")
        Spacer(Modifier.height(10.dp))
        StatusCard("BIBLIOTECA", "$gameCount juego(s) registrado(s) en este dispositivo")
        Spacer(Modifier.height(10.dp))
        StatusCard("COMPATIBILIDAD", "Android 7.0 o superior · objetivo Android 15")
        Spacer(Modifier.height(10.dp))
        StatusCard("EMULACIÓN", "El núcleo Nintendo DS todavía no está integrado")
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Juego Nintendo DS"
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = cursor.getString(index) ?: name
            }
        }
    } catch (_: Exception) {
        // Fall back to the document URI name.
    }
    return name
}
