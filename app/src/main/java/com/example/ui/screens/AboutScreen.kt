package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.PostcardPaperBackground
import com.example.ui.components.PostmarkCancellationSeal
import com.example.ui.components.VintagePostcardSurface
import com.example.ui.mascot.DakbhaiMood
import com.example.ui.mascot.DakbhaiPostalScene
import com.example.ui.mascot.DakbhaiSceneType
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.FadedInk
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.SepiaInk

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    PostcardPaperBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = PostcardPaper.copy(alpha = 0.94f),
                        titleContentColor = SepiaInk
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    title = { Text(stringResource(R.string.settings_about)) }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DakbhaiPostalScene(
                        scene = DakbhaiSceneType.POSTBOX_WATCH,
                        mood = DakbhaiMood.HAPPY,
                        sceneWidth = 148.dp,
                        sceneHeight = 122.dp,
                        mascotSize = 94.dp,
                        interactive = true
                    )
                    Text(
                        text = stringResource(R.string.header_brand_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SepiaInk,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.about_tagline),
                        style = MaterialTheme.typography.bodyLarge,
                        color = FadedInk,
                        textAlign = TextAlign.Center
                    )

                    VintagePostcardSurface(
                        showAirmailTop = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.about_how_it_works_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = SepiaInk
                            )
                            Text(
                                text = stringResource(R.string.about_how_it_works_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FadedInk
                            )
                        }
                    }

                    PostmarkCancellationSeal(
                        topText = stringResource(R.string.postmark_dhaka_top),
                        centerText = stringResource(R.string.postmark_dak_center),
                        bottomText = "BD",
                        inkColor = AirmailIndigo.copy(alpha = 0.72f),
                        size = 64.dp,
                        showWaveBars = true
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.about_privacy_note),
                        style = MaterialTheme.typography.labelMedium,
                        color = FadedInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}
