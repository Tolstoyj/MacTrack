package com.dps.droidpadmacos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.dps.droidpadmacos.help.HelpStrings
import com.dps.droidpadmacos.ui.theme.DroidPadMacOSTheme
import java.util.Locale

class HelpActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("droidpad_help", MODE_PRIVATE)
        val preferred = prefs.getString("language", Locale.getDefault().language)
        setContent {
            DroidPadMacOSTheme {
                var language by rememberSaveable {
                    mutableStateOf(HelpStrings.Language.values().find { it.code == preferred } ?: HelpStrings.Language.ENGLISH)
                }
                var chooseLanguage by remember { mutableStateOf(false) }
                var query by rememberSaveable(language) { mutableStateOf("") }
                val guide = remember(language) { HelpStrings.getHelpContent(language) }
                val matches = guide.topics.filter { it.title.contains(query.trim(), true) || it.body.contains(query.trim(), true) }
                CompositionLocalProvider(LocalLayoutDirection provides if (language == HelpStrings.Language.ARABIC)
                    LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                            LazyColumn(Modifier.widthIn(max = 640.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { finish() }) { Icon(Icons.Rounded.ArrowBack, "Back") }
                                        Text(guide.title, Modifier.weight(1f).semantics { heading() },
                                            style = MaterialTheme.typography.titleLarge)
                                        Box {
                                            TextButton(onClick = { chooseLanguage = true }) { Text(language.displayName) }
                                            DropdownMenu(chooseLanguage, { chooseLanguage = false }) {
                                                HelpStrings.Language.values().forEach { option ->
                                                    DropdownMenuItem(text = { Text(option.displayName) }, onClick = {
                                                        language = option
                                                        prefs.edit().putString("language", option.code).apply()
                                                        chooseLanguage = false
                                                    })
                                                }
                                            }
                                        }
                                    }
                                }
                                item {
                                    OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(),
                                        singleLine = true, label = { Text(guide.search) },
                                        leadingIcon = { Icon(Icons.Rounded.Search, null) })
                                }
                                if (matches.isEmpty()) item { Text(guide.noResults) }
                                items(matches, key = { it.title }) { topic ->
                                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                            Text(topic.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                                            Spacer(Modifier.height(6.dp))
                                            Text(topic.body, style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
