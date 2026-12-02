package com.pgmusic.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF09090D)
private val Panel = Color(0xFF171720)
private val Purple = Color(0xFFAA72FF)
private val Muted = Color(0xFFAAA5B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PgMusicApp() }
    }
}

@Composable
fun PgMusicApp() {
    var tab by remember { mutableStateOf("Início") }
    var playing by remember { mutableStateOf(false) }
    var selectedSong by remember { mutableStateOf("Nenhuma música selecionada") }
    val songs = listOf("Sua primeira música aparecerá aqui", "Adicione arquivos de áudio", "Biblioteca PG MUSIC")
    MaterialTheme(colorScheme = darkColorScheme(primary = Purple, background = Bg, surface = Panel)) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel, contentColor = Muted) {
                listOf("Início", "Músicas", "Pastas", "Playlists", "Ajustes").forEach { name ->
                    val icon = when(name) {
                        "Início" -> Icons.Default.Home
                        "Músicas" -> Icons.Default.LibraryMusic
                        "Pastas" -> Icons.Default.Folder
                        "Playlists" -> Icons.Default.QueueMusic
                        else -> Icons.Default.Settings
                    }
                    NavigationBarItem(selected = tab == name, onClick = { tab = name },
                        icon = { Icon(icon, contentDescription = name) }, label = { Text(name, fontSize = 10.sp) })
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Purple, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.GraphicEq, null, tint = Bg, modifier = Modifier.size(28.dp)) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("PG MUSIC", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text("Seu som. Do seu jeito.", color = Muted, fontSize = 12.sp)
                    }
                }
                when(tab) {
                    "Início" -> HomeScreen(selectedSong, playing, onPlay = { playing = !playing }, onLibrary = { tab = "Músicas" })
                    "Músicas" -> LibraryScreen(songs) { selectedSong = it; playing = true }
                    "Pastas" -> SimpleScreen("Pastas do dispositivo", "A leitura das pastas será ativada na próxima etapa.", Icons.Default.FolderOpen)
                    "Playlists" -> SimpleScreen("Suas playlists", "Aqui você poderá criar e organizar suas listas.", Icons.Default.QueueMusic)
                    else -> SimpleScreen("Configurações", "Busca automática • Escolher pastas • Equalizador", Icons.Default.Tune)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(song: String, playing: Boolean, onPlay: () -> Unit, onLibrary: () -> Unit) {
    Text("BEM-VINDO", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
    Text("Sua música,
sem limites.", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
    Spacer(Modifier.height(22.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("TOCANDO AGORA", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color(0xFF34214F), shape = RoundedCornerShape(16.dp), modifier = Modifier.size(64.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null, tint = Purple, modifier = Modifier.size(34.dp)) }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(song, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("PG MUSIC", color = Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {}) { Icon(Icons.Default.SkipPrevious, null, tint = Color.White) }
                FilledIconButton(onClick = onPlay, modifier = Modifier.size(54.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Purple)) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Bg, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = {}) { Icon(Icons.Default.SkipNext, null, tint = Color.White) }
            }
        }
    }
    Spacer(Modifier.height(22.dp))
    Text("SUA BIBLIOTECA", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(10.dp))
    Card(onClick = onLibrary, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.LibraryMusic, null, tint = Purple)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text("Todas as músicas", color = Color.White, fontWeight = FontWeight.SemiBold); Text("Acesse sua coleção", color = Muted, fontSize = 12.sp) }
            Icon(Icons.Default.ChevronRight, null, tint = Muted)
        }
    }
}

@Composable
private fun LibraryScreen(songs: List<String>, onSelect: (String) -> Unit) {
    Text("Biblioteca", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    Text("Suas músicas em um só lugar", color = Muted)
    Spacer(Modifier.height(18.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Icon(Icons.Default.LibraryMusic, null, tint = Purple, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(8.dp))
            Text("Sua biblioteca está vazia", color = Color.White, fontWeight = FontWeight.Bold)
            Text("Na próxima etapa vamos conectar o PG MUSIC às músicas do celular.", color = Muted, fontSize = 13.sp)
        }
    }
    Spacer(Modifier.height(16.dp))
    Button(onClick = { onSelect("Prévia do PG MUSIC") }, colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
        Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Testar controles")
    }
}

@Composable
private fun SimpleScreen(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Text(title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text(description, color = Muted, fontSize = 14.sp)
    Spacer(Modifier.height(24.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Purple, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(14.dp))
            Text("Em desenvolvimento", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}
