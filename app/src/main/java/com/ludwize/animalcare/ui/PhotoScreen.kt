package com.ludwize.animalcare.ui

import androidx.compose.runtime.saveable.rememberSaveable
import com.ludwize.animalcare.data.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ludwize.animalcare.data.Store
import java.io.File

/** Full-screen photo with pinch-zoom. For an animal's photo: set as cover / delete. */
@Composable
fun PhotoScreen(path: String) {
    val nav = LocalNav.current
    val db by Store.db.collectAsState()
    val file = File(path)
    val owner = db.animals.firstOrNull { file.name in it.photos }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val tf = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        offset = if (scale == 1f) Offset.Zero else offset + pan
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            file, null,
            Modifier.fillMaxSize().transformable(tf)
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f }) }
                .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
            contentScale = ContentScale.Fit,
        )
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Nazad", "Back", "Atrás", "Indietro", "Retour"), tint = Color.White) }
            Spacer(Modifier.weight(1f))
            if (owner != null) {
                val isCover = owner.photos.firstOrNull() == file.name
                IconButton({ if (!isCover) Store.saveAnimal(owner.copy(photos = listOf(file.name) + (owner.photos - file.name))) }) {
                    Icon(if (isCover) Icons.Filled.Star else Icons.Filled.StarBorder, tr("Naslovna slika", "Cover photo", "Foto principal", "Foto principale", "Photo principale"), tint = Color.White)
                }
                IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Obriši sliku", "Delete photo", "Eliminar foto", "Elimina foto", "Supprimer la photo"), tint = Color.White) }
            }
        }
    }
    if (confirmDelete && owner != null) Confirm(tr("Obrisati sliku?", "Delete photo?", "¿Eliminar la foto?", "Eliminare la foto?", "Supprimer la photo ?"), tr("Slika se briše iz profila ${owner.name}.", "The photo is removed from ${owner.name}'s profile.", "La foto se eliminará del perfil de ${owner.name}.", "La foto verrà rimossa dal profilo di ${owner.name}.", "La photo sera retirée du profil de ${owner.name}."), onConfirm = {
        Store.saveAnimal(owner.copy(photos = owner.photos - file.name))
        file.delete()
        nav.back()
    }, onDismiss = { confirmDelete = false })
}
