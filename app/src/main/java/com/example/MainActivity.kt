package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.OpenShelfViewModel
import com.example.ui.screens.BookDetailScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.ShelfScreen
import com.example.ui.theme.OpenShelfTheme

private object Routes {
    const val DISCOVER = "discover"
    const val SHELF = "shelf"
    const val DETAIL = "detail"
    const val READER = "reader/{bookId}"
    fun reader(bookId: String): String = "reader/$bookId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            OpenShelfTheme {
                OpenShelfApp()
            }
        }
    }
}

@Composable
fun OpenShelfApp(
    viewModel: OpenShelfViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val discoverState by viewModel.discoverState.collectAsStateWithLifecycle()
    val savedBooks by viewModel.savedBooks.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val readerState by viewModel.readerState.collectAsStateWithLifecycle()
    val readerPrefs by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val bookmarks by viewModel.activeBookmarks.collectAsStateWithLifecycle()

    val showTopLevelNav = currentRoute == Routes.DISCOVER || currentRoute == Routes.SHELF

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = if (currentRoute?.startsWith("reader/") == true) {
                WindowInsets(0, 0, 0, 0)
            } else {
                WindowInsets.safeDrawing
            },
            bottomBar = {
                if (showTopLevelNav && !useNavRail) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .navigationBarsPadding()
                            .padding(bottom = 4.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == Routes.DISCOVER,
                                onClick = {
                                    navController.navigate(Routes.DISCOVER) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == Routes.DISCOVER) Icons.Rounded.Explore else Icons.Outlined.Explore,
                                        contentDescription = stringResource(R.string.nav_discover)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_discover)) },
                                modifier = Modifier.testTag("nav_discover_tab")
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.SHELF,
                                onClick = {
                                    navController.navigate(Routes.SHELF) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (savedBooks.isNotEmpty()) {
                                                Badge { Text("${savedBooks.size}") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (currentRoute == Routes.SHELF) Icons.Rounded.Bookmarks else Icons.Outlined.Bookmarks,
                                            contentDescription = stringResource(R.string.nav_shelf)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_shelf)) },
                                modifier = Modifier.testTag("nav_shelf_tab")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavigationRailItem(
                            selected = currentRoute == Routes.DISCOVER,
                            onClick = {
                                navController.navigate(Routes.DISCOVER) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == Routes.DISCOVER) Icons.Rounded.Explore else Icons.Outlined.Explore,
                                    contentDescription = stringResource(R.string.nav_discover)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_discover)) },
                            modifier = Modifier.testTag("nav_discover_rail")
                        )
                        NavigationRailItem(
                            selected = currentRoute == Routes.SHELF,
                            onClick = {
                                navController.navigate(Routes.SHELF) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (savedBooks.isNotEmpty()) {
                                            Badge { Text("${savedBooks.size}") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (currentRoute == Routes.SHELF) Icons.Rounded.Bookmarks else Icons.Outlined.Bookmarks,
                                        contentDescription = stringResource(R.string.nav_shelf)
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.nav_shelf)) },
                            modifier = Modifier.testTag("nav_shelf_rail")
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.DISCOVER,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.DISCOVER) {
                        DiscoverScreen(
                            uiState = discoverState,
                            savedBooks = savedBooks,
                            onSearchQueryChange = viewModel::onSearchQueryChanged,
                            onSubmitSearch = viewModel::submitSearch,
                            onToggleFreeReadableOnly = viewModel::toggleFreeReadableOnly,
                            onSelectCategory = viewModel::selectCategory,
                            onRetry = viewModel::retrySearch,
                            onLoadMore = viewModel::loadMoreBooks,
                            onBookClick = { book ->
                                viewModel.selectBook(book)
                                navController.navigate(Routes.DETAIL)
                            },
                            onContinueReadingClick = { bookId ->
                                navController.navigate(Routes.reader(bookId))
                            }
                        )
                    }

                    composable(Routes.SHELF) {
                        ShelfScreen(
                            savedBooks = savedBooks,
                            onOpenBook = { bookId ->
                                navController.navigate(Routes.reader(bookId))
                            },
                            onDeleteBook = viewModel::deleteSavedBook,
                            onExploreClick = {
                                navController.navigate(Routes.DISCOVER) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(Routes.DETAIL) {
                        val selectedBookId = detailState.book?.id
                        val matchedSaved = savedBooks.firstOrNull { it.id == selectedBookId }
                        BookDetailScreen(
                            detailState = detailState,
                            savedBook = matchedSaved,
                            onBack = { navController.popBackStack() },
                            onReadOnline = {
                                viewModel.readSelectedBookOnline { onlineBookId ->
                                    navController.navigate(Routes.reader(onlineBookId))
                                }
                            },
                            onDownloadAndRead = {
                                viewModel.downloadSelectedBook { savedId ->
                                    navController.navigate(Routes.reader(savedId))
                                }
                            },
                            onContinueReading = { savedId ->
                                navController.navigate(Routes.reader(savedId))
                            }
                        )
                    }

                    composable(
                        route = Routes.READER,
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType })
                    ) { entry ->
                        val bookId = entry.arguments?.getString("bookId").orEmpty()
                        LaunchedEffect(bookId) {
                            if (bookId.isNotEmpty()) {
                                viewModel.openBookInReader(bookId)
                            }
                        }
                        ReaderScreen(
                            readerState = readerState,
                            preferences = readerPrefs,
                            bookmarks = bookmarks,
                            onBack = { navController.popBackStack() },
                            onPageChanged = viewModel::onReaderPageChanged,
                            onToggleBookmark = viewModel::toggleBookmarkOnCurrentPage,
                            onSaveOffline = viewModel::saveCurrentOnlineBookOffline,
                            onSetThemeMode = viewModel::setReaderTheme,
                            onSetFontSize = viewModel::setReaderFontSize,
                            onSetLineSpacing = viewModel::setReaderLineSpacing,
                            onSetUseSerif = viewModel::setUseSerifFont
                        )
                    }
                }
            }
        }
    }
}
