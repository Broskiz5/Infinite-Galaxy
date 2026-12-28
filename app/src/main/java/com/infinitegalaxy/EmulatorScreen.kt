package com.infinitegalaxy

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val EmulatorBackground = Color(0xFF080812)
private val EmulatorSurface = Color(0xFF171426)
private val EmulatorPurple = Color(0xFF9B75FF)

@Composable
fun EmulatorScreen(
    uri: String,
    gameName: String,
    onExit: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    var loading by remember(uri) { mutableStateOf(true) }
    var status by remember(uri) { mutableStateOf("Preparando el motor Nintendo DS...") }
    var error by remember(uri) { mutableStateOf<String?>(null) }
    var topBitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var bottomBitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }

    DisposableEffect(uri) {
        val active = AtomicBoolean(true)
        val coreStarted = AtomicBoolean(false)
        val executor = Executors.newSingleThreadExecutor()
        val mainHandler = Handler(Looper.getMainLooper())

        fun publishStatus(message: String) {
            mainHandler.post {
                if (active.get()) status = message
            }
        }

        fun publishError(message: String) {
            mainHandler.post {
                if (active.get()) {
                    error = message
                    loading = false
                }
            }
        }

        executor.execute {
            try {
                publishStatus("Copiando el juego al almacenamiento privado...")

                val sourceUri = Uri.parse(uri)
                val directory = File(context.filesDir, "roms")

                if (!directory.exists() && !directory.mkdirs()) {
                    throw IllegalStateException("No se pudo crear la carpeta de juegos.")
                }

                val safeName = gameName
                    .substringAfterLast('/')
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")

                if (!safeName.lowercase().endsWith(".nds")) {
                    throw IllegalArgumentException("El archivo seleccionado no es .nds.")
                }

                val romFile = File(directory, safeName)
                val sramFile = File(directory, "$safeName.sav")

                val input = context.contentResolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("Android no pudo abrir el archivo.")

                input.use { stream ->
                    romFile.outputStream().use { output ->
                        stream.copyTo(output)
                    }
                }

                if (romFile.length() < 512) {
                    throw IllegalArgumentException("El archivo es demasiado pequeño o está dañado.")
                }

                publishStatus("Inicializando melonDS...")

                if (!NativeBridge.nativeInit(
                        context.assets,
                        context.filesDir.absolutePath
                    )
                ) {
                    throw IllegalStateException("No se pudo inicializar el núcleo nativo.")
                }

                coreStarted.set(true)

                publishStatus("Analizando y cargando el juego...")

                val result = NativeBridge.nativeLoadRom(
                    romFile.absolutePath,
                    sramFile.absolutePath
                )

                if (result != 0) {
                    throw IllegalStateException(
                        "melonDS no pudo cargar el juego. Código: $result"
                    )
                }

                publishStatus("Iniciando emulación...")

                val pixels = IntArray(256 * 192 * 2)

                mainHandler.post {
                    if (active.get()) loading = false
                }

                while (active.get()) {
                    if (!NativeBridge.nativeRunFrame(pixels)) {
                        throw IllegalStateException("El núcleo dejó de producir fotogramas.")
                    }

                    val top = Bitmap.createBitmap(
                        pixels, 0, 256, 256, 192,
                        Bitmap.Config.ARGB_8888
                    )

                    val bottom = Bitmap.createBitmap(
                        pixels, 256 * 192, 256, 256, 192,
                        Bitmap.Config.ARGB_8888
                    )

                    mainHandler.post {
                        if (active.get()) {
                            topBitmap = top
                            bottomBitmap = bottom
                        } else {
                            top.recycle()
                            bottom.recycle()
                        }
                    }

                    Thread.sleep(16)
                }
            } catch (exception: Exception) {
                if (active.get()) {
                    publishError(
                        exception.message ?: "Error desconocido al iniciar el juego."
                    )
                }
            }
        }

        onDispose {
            active.set(false)
            executor.execute {
                if (coreStarted.get()) {
                    NativeBridge.nativeStop()
                    coreStarted.set(false)
                }
            }
            executor.shutdown()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = EmulatorBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onExit) {
                    Text("← Salir")
                }

                Text(
                    text = gameName,
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                    maxLines = 1
                )
            }

            if (error != null) {
                Spacer(Modifier.height(24.dp))
                Text("No se pudo iniciar el juego", color = Color.White)
                Spacer(Modifier.height(12.dp))
                Text(error ?: "", color = Color.LightGray)
                Spacer(Modifier.height(20.dp))
                Button(onClick = onExit) {
                    Text("Volver a la biblioteca")
                }
            } else if (loading || topBitmap == null || bottomBitmap == null) {
                Spacer(Modifier.weight(1f))
                CircularProgressIndicator(color = EmulatorPurple)
                Spacer(Modifier.height(18.dp))
                Text("INFINITE GALAXY", color = EmulatorPurple)
                Spacer(Modifier.height(8.dp))
                Text(status, color = Color.LightGray, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
            } else {
                Text(
                    "PANTALLA SUPERIOR",
                    color = EmulatorPurple,
                    fontSize = 10.sp
                )

                Image(
                    bitmap = topBitmap!!.asImageBitmap(),
                    contentDescription = "Pantalla superior Nintendo DS",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.FillBounds
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    "PANTALLA TÁCTIL",
                    color = EmulatorPurple,
                    fontSize = 10.sp
                )

                var touchSize by remember { mutableStateOf(IntSize.Zero) }

                Image(
                    bitmap = bottomBitmap!!.asImageBitmap(),
                    contentDescription = "Pantalla táctil Nintendo DS",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                        .onSizeChanged { touchSize = it }
                        .pointerInput(uri, touchSize) {
                            detectTapGestures(
                                onPress = { point ->
                                    if (touchSize.width > 0 && touchSize.height > 0) {
                                        val x = (
                                            point.x / touchSize.width * 256
                                        ).toInt().coerceIn(0, 255)

                                        val y = (
                                            point.y / touchSize.height * 192
                                        ).toInt().coerceIn(0, 191)

                                        NativeBridge.nativeTouchScreen(x, y, true)

                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            NativeBridge.nativeTouchScreen(x, y, false)
                                        }
                                    }
                                }
                            )
                        },
                    contentScale = ContentScale.FillBounds
                )

                Spacer(Modifier.height(10.dp))

                ControlsPanel()
            }
        }
    }
}

@Composable
private fun ControlsPanel() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            KeyButton("↑", 6)
            Row {
                KeyButton("←", 5)
                KeyButton("↓", 7)
                KeyButton("→", 4)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                KeyButton("Y", 11)
                KeyButton("X", 10)
            }
            Row {
                KeyButton("B", 1)
                KeyButton("A", 0)
            }
        }
    }

    Spacer(Modifier.height(6.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        KeyButton("L", 9)
        KeyButton("SELECT", 2)
        KeyButton("START", 3)
        KeyButton("R", 8)
    }
}

@Composable
private fun KeyButton(label: String, key: Int) {
    Box(
        modifier = Modifier
            .padding(3.dp)
            .size(if (label.length == 1) 48.dp else 58.dp, 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(EmulatorSurface)
            .pointerInput(key) {
                detectTapGestures(
                    onPress = {
                        NativeBridge.nativeSetKey(key, true)
                        try {
                            tryAwaitRelease()
                        } finally {
                            NativeBridge.nativeSetKey(key, false)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = Color.White,
            fontSize = if (label.length == 1) 17.sp else 10.sp
        )
    }
}
