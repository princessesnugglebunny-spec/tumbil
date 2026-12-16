package com.tumbil.app.ui.screens

import com.tumbil.app.ui.theme.tumbilColors

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.PhotoAsset
import com.tumbil.core.model.PhotoSlot
import java.io.File

/** Photo QA tab: five required slots, camera or gallery, quality and optimisation. */
@Composable
fun JobPhotosTab(
    job: com.tumbil.core.model.Job,
    container: AppContainer,
) {
    val context = LocalContext.current
    val data by container.repositories.data.collectAsState()
    val photos = data.photos.filter { it.jobId == job.id }
    val qa = container.photos.qa(job.id)
    var pendingSlot by remember { mutableStateOf<PhotoSlot?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val slot = pendingSlot
        if (uri != null && slot != null) {
            val stored = container.photoStore.import(job.id, slot, uri, context.contentResolver)
            if (stored != null) {
                existingFile(photos, slot)?.let { container.photoStore.delete(it) }
                container.photos.attach(
                    job.id,
                    slot,
                    stored.file.name,
                    stored.file.absolutePath,
                    stored.quality,
                    stored.width,
                    stored.height,
                )
            }
        }
        pendingSlot = null
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val slot = pendingSlot
        val file = pendingFile
        if (success && slot != null && file != null) {
            val stored = container.photoStore.importCapture(job.id, slot, file)
            if (stored != null) {
                existingFile(photos, slot)?.let { container.photoStore.delete(it) }
                container.photos.attach(
                    job.id,
                    slot,
                    stored.file.name,
                    stored.file.absolutePath,
                    stored.quality,
                    stored.width,
                    stored.height,
                )
            }
        }
        pendingSlot = null
        pendingFile = null
    }

    fun launchCamera(slot: PhotoSlot) {
        val file = container.photoStore.newCaptureFile(job.id, slot)
        pendingFile = file
        pendingSlot = slot
        cameraLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", file))
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        TumbilCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Photo QA", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill(
                    if (qa.passed) "Ready to list" else "${qa.missing.size} missing",
                    if (qa.passed) MaterialTheme.tumbilColors().success else MaterialTheme.tumbilColors().warning,
                )
            }
            if (!qa.passed) {
                Text(
                    "Required: ${qa.missing.joinToString(", ") { it.label }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        PhotoSlot.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { slot ->
                    val photo = photos.firstOrNull { it.slot == slot }
                    TumbilCard(Modifier.weight(1f)) {
                        Text(slot.label.uppercase(), style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(Space.xs))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (photo != null) {
                                val bitmap = remember(photo.path) { container.photoStore.load(photo.path) }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = slot.label,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                            } else {
                                Text("No photo", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            when {
                                photo == null -> "Required"
                                photo.validated -> "Ready"
                                else -> "Retake \u2014 blurry"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                photo == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                photo.validated -> MaterialTheme.tumbilColors().success
                                else -> MaterialTheme.tumbilColors().warning
                            },
                        )
                        Row {
                            TextButton(onClick = {
                                pendingSlot = slot
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            }) { Text("Pick") }
                            TextButton(onClick = { launchCamera(slot) }) { Text("Camera") }
                        }
                        if (photo != null) {
                            Row {
                                TextButton(onClick = {
                                    val stored = container.photoStore.optimise(photo.path)
                                    if (stored != null) {
                                        container.photoStore.delete(photo.path)
                                        container.photos.attach(
                                            job.id,
                                            slot,
                                            stored.file.name,
                                            stored.file.absolutePath,
                                            stored.quality,
                                            stored.width,
                                            stored.height,
                                        )
                                    }
                                }) { Text("Optimise") }
                                TextButton(onClick = {
                                    container.photoStore.delete(photo.path)
                                    container.photos.delete(photo.id)
                                }) { Text("Delete") }
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        Text(
            "Photos are scaled to 1600 px and checked for focus and light on the device. Nothing is uploaded.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Returns the stored path for an existing slot photo. */
private fun existingFile(photos: List<PhotoAsset>, slot: PhotoSlot): String? =
    photos.firstOrNull { it.slot == slot }?.path
