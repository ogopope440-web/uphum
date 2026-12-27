package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.tools.PhoneTools
import com.example.ui.HumuUiState
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CardViolet
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HumuGradients
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NeonOrchid
import com.example.ui.theme.TextSecondary

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ForgeScreen(
    uiState: HumuUiState,
    onBack: () -> Unit,
    onSelectProject: (String) -> Unit,
    onNewProject: () -> Unit,
    onBuild: (String) -> Unit
) {
    val context = LocalContext.current
    var prompt by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Preview, 1 = Code

    val activeProject = uiState.forgeProjects.firstOrNull { it.id == uiState.selectedForgeProjectId }
    val displayHtml = when {
        uiState.isForgeBuilding && uiState.forgeStreamingHtml.isNotBlank() -> uiState.forgeStreamingHtml
        activeProject != null -> activeProject.html
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HumuGradients.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("forge_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White
                )
            }
            Icon(Icons.Filled.Code, contentDescription = null, tint = CyanSpark)
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.forge_title),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            if (activeProject != null) {
                IconButton(onClick = { PhoneTools.shareHtmlFile(context, activeProject.name, activeProject.html) }) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = stringResource(R.string.forge_share),
                        tint = CyanSpark
                    )
                }
            }
            IconButton(
                onClick = onNewProject,
                modifier = Modifier.testTag("forge_new_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.forge_new_project),
                    tint = Color.White
                )
            }
        }

        // Project selector chips
        if (uiState.forgeProjects.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                uiState.forgeProjects.forEachIndexed { idx, project ->
                    FilterChip(
                        selected = project.id == uiState.selectedForgeProjectId,
                        onClick = { onSelectProject(project.id) },
                        label = { Text(project.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanSpark.copy(alpha = 0.25f),
                            selectedLabelColor = CyanSpark
                        ),
                        modifier = Modifier.testTag("forge_project_chip_$idx")
                    )
                }
            }
        }

        if (!uiState.forgeError.isNullOrBlank()) {
            Text(
                text = uiState.forgeError,
                style = MaterialTheme.typography.bodyMedium,
                color = CoralError,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Preview / Code Tabs
        TabRow(
            selectedTabIndex = activeTab,
            containerColor = Color.Transparent,
            contentColor = CyanSpark,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text(stringResource(R.string.forge_preview_tab)) }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text(stringResource(R.string.forge_code_tab)) }
            )
        }

        Spacer(Modifier.height(8.dp))

        // Main Workspace
        Surface(
            color = CardViolet,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .border(1.dp, BorderGlow, RoundedCornerShape(20.dp))
        ) {
            when {
                displayHtml.isBlank() && !uiState.isForgeBuilding -> {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = CyanSpark,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.forge_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                    }
                }
                activeTab == 0 && !uiState.isForgeBuilding -> {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webViewClient = WebViewClient()
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL(
                                "https://forge.local/",
                                displayHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(20.dp))
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            text = displayHtml.ifBlank { "Building HTML with Gemini…" },
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
            }
        }

        // Bottom prompt bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = {
                    Text(
                        text = if (activeProject != null) {
                            stringResource(R.string.forge_update_hint)
                        } else {
                            stringResource(R.string.forge_prompt_hint)
                        },
                        color = TextSecondary.copy(alpha = 0.7f)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardViolet,
                    unfocusedContainerColor = CardViolet,
                    focusedBorderColor = CyanSpark,
                    unfocusedBorderColor = BorderGlow,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("forge_prompt_input")
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (prompt.isNotBlank() && !uiState.isForgeBuilding) {
                        onBuild(prompt)
                        prompt = ""
                    }
                },
                enabled = !uiState.isForgeBuilding,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("forge_build_button")
            ) {
                if (uiState.isForgeBuilding) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(stringResource(R.string.forge_build), color = Color.White)
                }
            }
        }
    }
}
