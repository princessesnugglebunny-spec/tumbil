package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tumbil.app.ui.components.LedgerBody
import com.tumbil.app.ui.components.SectionTitle
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space

/** One credited project or library. */
private data class Credit(val name: String, val licence: String, val note: String = "")

private val upstream = listOf(
    Credit("Open Jarvis", "MIT", "Copyright (c) 2024 TokenArc - agent runtime"),
    Credit("myCRM", "MIT", "CRM core"),
    Credit("OnlyMarketplace", "No licence", "Marketplace shell - all rights reserved"),
)

private val libraries = listOf(
    Credit("Kotlin, kotlinx.coroutines, kotlinx.serialization, kotlinx.datetime", "Apache-2.0"),
    Credit("AndroidX Core, Activity, Lifecycle, Navigation, WorkManager, Biometric, Security, WebKit", "Apache-2.0"),
    Credit("Jetpack Compose UI, Material 3, Material Icons", "Apache-2.0"),
    Credit("OkHttp", "Apache-2.0"),
    Credit("zxing core", "Apache-2.0"),
)

private val services = listOf(
    Credit("Open-Meteo", "CC BY 4.0", "Weather for the live background"),
    Credit("iFixit", "CC BY-NC-SA", "Repair guides you browse"),
)

/** Credits and licence summary. */
@Composable
fun LicensesScreen() {
    LedgerBody(contentPadding = PaddingValues(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        TumbilCard {
            Text("Tumbil", style = MaterialTheme.typography.titleMedium)
            Text(
                "Copyright the Tumbil operator. Distributed under the Google Play terms of use; no open-source licence is granted for Tumbil's own code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionTitle("Built on")
        upstream.forEach { CreditCard(it) }
        SectionTitle("Libraries")
        libraries.forEach { CreditCard(it) }
        SectionTitle("Data and content")
        services.forEach { CreditCard(it) }
        TumbilCard {
            Text("MIT notice", style = MaterialTheme.typography.titleMedium)
            Text(
                "Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the \"Software\"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions: the above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software. The Software is provided \"as is\", without warranty of any kind.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Apache-2.0: https://www.apache.org/licenses/LICENSE-2.0",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One credit line. */
@Composable
private fun CreditCard(credit: Credit) {
    TumbilCard {
        Text(credit.name, style = MaterialTheme.typography.titleMedium)
        Text(
            listOfNotNull(credit.licence, credit.note.ifBlank { null }).joinToString(" \u00b7 "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
