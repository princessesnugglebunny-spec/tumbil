package com.tumbil.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.tumbilColors
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.Job
import com.tumbil.core.model.ListingDraft
import com.tumbil.core.rules.ListingQualityRules
import com.tumbil.core.rules.PhotoQaException
import com.tumbil.core.rules.PhotoQaRules
import kotlinx.coroutines.launch

/** Listing tab: gated draft generation, copy, and a phone preview. */
@Composable
fun JobListingTab(
    job: Job,
    container: AppContainer,
    snackbar: SnackbarHostState,
) {
    val data by container.repositories.data.collectAsState()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val drafts = data.listingDrafts.filter { it.jobId == job.id }.sortedByDescending { it.createdAt }
    val latest = drafts.firstOrNull()
    val photos = data.photos.filter { it.jobId == job.id }
    val qa = PhotoQaRules.evaluate(photos)
    val quality = latest?.let { draft ->
        ListingQualityRules.score(
            photoCount = photos.count { it.validated },
            qaPassed = qa.passed,
            title = draft.title,
            description = draft.description,
            price = draft.price,
            comparableMedian = runCatching {
                container.pricing.suggestFor(job.stockItemId)
            }.getOrNull()?.takeIf { it.sampleSize > 0 }?.suggested,
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Button(
            onClick = {
                try {
                    container.listings.generate(job.id)
                } catch (error: PhotoQaException) {
                    scope.launch {
                        snackbar.showSnackbar(
                            "Add the missing photos first: ${error.missing.joinToString(", ") { it.label }}",
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Generate listing from job") }

        if (latest == null) {
            EmptyState(
                title = "No listing yet",
                body = "Tumbil builds the title and description from the checklist, parts and labour once the five photo slots are ready.",
            )
        } else {
            val score = quality
            if (score != null) {
                TumbilCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Listing quality", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        StatusPill(
                            "${score.score}",
                            when {
                                score.ready -> MaterialTheme.tumbilColors().success
                                score.score >= 60 -> MaterialTheme.tumbilColors().warning
                                else -> MaterialTheme.tumbilColors().danger
                            },
                        )
                    }
                    LinearProgressIndicator(
                        progress = { score.score / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    score.issues.forEach {
                        Text(
                            "\u2013 $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (score.ready) {
                        Text(
                            "Ready to publish",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.tumbilColors().success,
                        )
                    }
                }
            }
            TumbilCard {
                Text("Marketplace copy", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Space.sm))
                Text(latest.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Space.xs))
                Text(
                    latest.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString("${latest.title}\n\n${latest.description}"))
                            container.listings.markExported(latest.id)
                            scope.launch { snackbar.showSnackbar("Copied to clipboard") }
                        },
                    ) { Text("Copy") }
                    OutlinedButton(onClick = { container.listings.markExported(latest.id) }) {
                        Text(if (latest.exported) "Exported" else "Mark exported")
                    }
                }
            }

            Text("Preview", style = MaterialTheme.typography.titleMedium)
            FacebookPreview(latest)
        }
    }
}

/** Phone-frame preview of how the listing will read on Marketplace. */
@Composable
private fun FacebookPreview(draft: ListingDraft) {
    Surface(
        modifier = Modifier.width(300.dp),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(6.dp, MaterialTheme.colorScheme.onSurface),
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Marketplace", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text("\u22ef", style = MaterialTheme.typography.titleLarge)
            }
            Surface(
                modifier = Modifier.fillMaxWidth().height(150.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
            ) {
                Column(
                    modifier = Modifier.padding(Space.md),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Photo", style = MaterialTheme.typography.labelSmall)
                }
            }
            Text(draft.title, style = MaterialTheme.typography.titleMedium, maxLines = 3)
            MoneyText(draft.price ?: com.tumbil.core.model.Money.ZERO, style = MaterialTheme.typography.titleLarge)
            Text(
                draft.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
