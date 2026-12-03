package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.local.ReaderPreferences
import com.example.data.local.ReaderThemeMode
import com.example.ui.ReaderUiState
import com.example.ui.theme.JakartaSansFontFamily
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.ReaderIvoryBg
import com.example.ui.theme.ReaderIvoryInk
import com.example.ui.theme.ReaderMidnightBg
import com.example.ui.theme.ReaderMidnightInk
import com.example.ui.theme.ReaderParchmentBg
import com.example.ui.theme.ReaderParchmentInk
import com.example.ui.theme.ReaderSepiaBg
import com.example.ui.theme.ReaderSepiaInk
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    readerState: ReaderUiState,
    preferences: ReaderPreferences,
    bookmarks: List<BookmarkEntity>,
    onBack: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onToggleBookmark: () -> Unit,
    onSaveOffline: () -> Unit,
    onSetThemeMode: (ReaderThemeMode) -> Unit,
    onSetFontSize: (Float) -> Unit,
    onSetLineSpacing: (Float) -> Unit,
    onSetUseSerif: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }

    val (surfaceBg, inkColor) = when (preferences.themeMode) {
        ReaderThemeMode.IVORY -> ReaderIvoryBg to ReaderIvoryInk
        ReaderThemeMode.PARCHMENT -> ReaderParchmentBg to ReaderParchmentInk
        ReaderThemeMode.SEPIA -> ReaderSepiaBg to ReaderSepiaInk
        ReaderThemeMode.MIDNIGHT -> ReaderMidnightBg to ReaderMidnightInk
    }

    val barSurfaceColor = if (preferences.themeMode == ReaderThemeMode.MIDNIGHT) {
        Color(0xFF080908)
    } else {
        surfaceBg
    }
    val dividerColor = inkColor.copy(alpha = 0.12f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBg)
    ) {
        when {
            readerState.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = inkColor)
                }
            }

            readerState.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = readerState.errorMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = inkColor
                    )
                }
            }

            readerState.pages.isNotEmpty() -> {
                val pages = readerState.pages
                val pagerState = rememberPagerState(
                    initialPage = readerState.currentPage.coerceIn(0, pages.lastIndex),
                    pageCount = { pages.size }
                )
                val coroutineScope = rememberCoroutineScope()

                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.currentPage }
                        .distinctUntilChanged()
                        .collect { page ->
                            onPageChanged(page)
                        }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("reader_pager")
                ) { pageIndex ->
                    val scrollState = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { controlsVisible = !controlsVisible }
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .verticalScroll(scrollState)
                            .padding(
                                top = 80.dp,
                                bottom = 96.dp,
                                start = 22.dp,
                                end = 22.dp
                            ),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                        ) {
                            Text(
                                text = pages[pageIndex],
                                color = inkColor,
                                fontSize = preferences.fontSizeSp.sp,
                                lineHeight = (preferences.fontSizeSp * preferences.lineSpacingMultiplier).sp,
                                fontFamily = if (preferences.useSerifFont) LoraFontFamily else JakartaSansFontFamily
                            )
                            Spacer(modifier = Modifier.height(28.dp))
                            Text(
                                text = "Page ${pageIndex + 1} of ${pages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = inkColor.copy(alpha = 0.52f),
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }

                val isCurrentBookmarked = bookmarks.any { it.pageIndex == pagerState.currentPage }

                // Top Overlay Bar
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Surface(
                        color = barSurfaceColor,
                        tonalElevation = 0.dp,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = inkColor
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = readerState.book?.title.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = inkColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val modeLabel = if (readerState.isOnlineOnly) "Online" else "Offline"
                                Text(
                                    text = "Page ${pagerState.currentPage + 1} / ${pages.size} • $modeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = inkColor.copy(alpha = 0.65f)
                                )
                            }

                            if (readerState.isOnlineOnly) {
                                IconButton(
                                    onClick = onSaveOffline,
                                    enabled = !readerState.isSavingOffline,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("reader_save_offline_button")
                                ) {
                                    if (readerState.isSavingOffline) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = inkColor
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = stringResource(R.string.cd_save_offline),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = stringResource(R.string.badge_offline_ready),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = onToggleBookmark,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_bookmark_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = stringResource(R.string.cd_bookmark),
                                    tint = if (isCurrentBookmarked) MaterialTheme.colorScheme.secondary else inkColor
                                )
                            }

                            IconButton(
                                onClick = { showBookmarksSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_bookmarks_list_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmarks,
                                    contentDescription = stringResource(R.string.cd_bookmarks_list),
                                    tint = inkColor
                                )
                            }

                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FormatSize,
                                    contentDescription = stringResource(R.string.cd_reader_settings),
                                    tint = inkColor
                                )
                            }
                        }
                            HorizontalDivider(color = dividerColor)
                        }
                    }
                }

                // Bottom Overlay Bar
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 4.dp)
                    ) {
                        Surface(
                            color = barSurfaceColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(color = dividerColor)
                                Row(
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                            coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                                        },
                                        enabled = pagerState.currentPage > 0,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("reader_prev_page_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                            contentDescription = "Previous page",
                                            tint = inkColor.copy(alpha = if (pagerState.currentPage > 0) 1f else 0.35f)
                                        )
                                    }

                                    if (pages.size > 1) {
                                        val sliderColors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = inkColor.copy(alpha = 0.16f)
                                        )
                                        Slider(
                                            value = pagerState.currentPage.toFloat(),
                                            onValueChange = { target ->
                                                val idx = target.toInt().coerceIn(0, pages.lastIndex)
                                                coroutineScope.launch { pagerState.scrollToPage(idx) }
                                            },
                                            valueRange = 0f..pages.lastIndex.toFloat(),
                                            colors = sliderColors,
                                            thumb = {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shadowElevation = 2.dp,
                                                    modifier = Modifier.size(16.dp)
                                                ) {}
                                            },
                                            track = { sliderState ->
                                                SliderDefaults.Track(
                                                    sliderState = sliderState,
                                                    colors = sliderColors,
                                                    drawStopIndicator = null,
                                                    thumbTrackGapSize = 0.dp,
                                                    modifier = Modifier.height(4.dp)
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("reader_page_slider")
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }

                                    IconButton(
                                        onClick = {
                                            val next = (pagerState.currentPage + 1).coerceAtMost(pages.lastIndex)
                                            coroutineScope.launch { pagerState.animateScrollToPage(next) }
                                        },
                                        enabled = pagerState.currentPage < pages.lastIndex,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("reader_next_page_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Next page",
                                            tint = inkColor.copy(alpha = if (pagerState.currentPage < pages.lastIndex) 1f else 0.35f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showSettingsSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showSettingsSheet = false },
                        modifier = Modifier.testTag("reader_settings_sheet")
                    ) {
                        ReaderAppearanceSheet(
                            preferences = preferences,
                            onSelectTheme = onSetThemeMode,
                            onFontSizeChange = onSetFontSize,
                            onLineSpacingChange = onSetLineSpacing,
                            onUseSerifChange = onSetUseSerif
                        )
                    }
                }

                if (showBookmarksSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showBookmarksSheet = false },
                        modifier = Modifier.testTag("reader_bookmarks_sheet")
                    ) {
                        BookmarksSheetContent(
                            bookmarks = bookmarks,
                            onJumpToPage = { pageIdx ->
                                showBookmarksSheet = false
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(pageIdx.coerceIn(0, pages.lastIndex))
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderAppearanceSheet(
    preferences: ReaderPreferences,
    onSelectTheme: (ReaderThemeMode) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onUseSerifChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.reader_settings_title),
            style = MaterialTheme.typography.titleLarge
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val themeSwatches = listOf(
                Triple(ReaderThemeMode.IVORY, stringResource(R.string.reader_theme_ivory), ReaderIvoryBg),
                Triple(ReaderThemeMode.PARCHMENT, stringResource(R.string.reader_theme_parchment), ReaderParchmentBg),
                Triple(ReaderThemeMode.SEPIA, stringResource(R.string.reader_theme_sepia), ReaderSepiaBg),
                Triple(ReaderThemeMode.MIDNIGHT, stringResource(R.string.reader_theme_midnight), ReaderMidnightBg)
            )
            themeSwatches.forEach { (mode, label, bgColor) ->
                val selected = preferences.themeMode == mode
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTheme(mode) }
                        .padding(6.dp)
                        .testTag("theme_swatch_${mode.name.lowercase()}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = bgColor,
                        border = BorderStroke(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.size(44.dp)
                    ) {}
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = preferences.useSerifFont,
                onClick = { onUseSerifChange(true) },
                label = { Text(stringResource(R.string.reader_font_serif)) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = !preferences.useSerifFont,
                onClick = { onUseSerifChange(false) },
                label = { Text(stringResource(R.string.reader_font_sans)) },
                modifier = Modifier.weight(1f)
            )
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.reader_text_size), style = MaterialTheme.typography.titleSmall)
                Text("${preferences.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelMedium)
            }
            Slider(
                value = preferences.fontSizeSp,
                onValueChange = onFontSizeChange,
                valueRange = 14f..26f
            )
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.reader_line_spacing), style = MaterialTheme.typography.titleSmall)
                Text(
                    String.format("%.2fx", preferences.lineSpacingMultiplier),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Slider(
                value = preferences.lineSpacingMultiplier,
                onValueChange = onLineSpacingChange,
                valueRange = 1.3f..2.1f
            )
        }
    }
}

@Composable
private fun BookmarksSheetContent(
    bookmarks: List<BookmarkEntity>,
    onJumpToPage: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.reader_bookmarks_title),
            style = MaterialTheme.typography.titleLarge
        )
        if (bookmarks.isEmpty()) {
            Text(
                text = stringResource(R.string.reader_no_bookmarks),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(bookmarks, key = { it.id }) { bookmark ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onJumpToPage(bookmark.pageIndex) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "P.${bookmark.pageIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = bookmark.excerpt,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
