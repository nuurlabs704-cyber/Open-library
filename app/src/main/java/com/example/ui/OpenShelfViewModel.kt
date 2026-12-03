package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookRepository
import com.example.data.local.AppDatabase
import com.example.data.local.BookmarkEntity
import com.example.data.local.ReaderPreferences
import com.example.data.local.ReaderPreferencesStore
import com.example.data.local.ReaderThemeMode
import com.example.data.local.SavedBookEntity
import com.example.data.remote.BookTextParser
import com.example.domain.BookSummary
import com.example.domain.DefaultDiscoveryCategories
import com.example.domain.DiscoveryCategory
import com.example.domain.FormatAvailability
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoverUiState(
    val searchQuery: String = "",
    val freeReadableOnly: Boolean = true,
    val selectedCategoryId: String? = DefaultDiscoveryCategories.first().id,
    val books: List<BookSummary> = emptyList(),
    val totalFound: Int = 0,
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

data class BookDetailUiState(
    val book: BookSummary? = null,
    val description: String? = null,
    val extraSubjects: List<String> = emptyList(),
    val isLoadingDetails: Boolean = false,
    val formatAvailability: FormatAvailability = FormatAvailability.Checking,
    val isOpeningOnline: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadError: String? = null
)

data class ReaderUiState(
    val book: SavedBookEntity? = null,
    val pages: List<String> = emptyList(),
    val currentPage: Int = 0,
    val isOnlineOnly: Boolean = false,
    val isSavingOffline: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

private data class OnlineSessionPayload(
    val book: BookSummary,
    val description: String,
    val availability: FormatAvailability.Available,
    val extractedText: String
)

class OpenShelfViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = BookRepository(application, database.bookDao())
    private val preferencesStore = ReaderPreferencesStore(application)

    val savedBooks: StateFlow<List<SavedBookEntity>> = repository.savedBooks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val readerPreferences: StateFlow<ReaderPreferences> = preferencesStore.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ReaderPreferences()
        )

    private val _discoverState = MutableStateFlow(DiscoverUiState())
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    private val _detailState = MutableStateFlow(BookDetailUiState())
    val detailState: StateFlow<BookDetailUiState> = _detailState.asStateFlow()

    private val _readerState = MutableStateFlow(ReaderUiState())
    val readerState: StateFlow<ReaderUiState> = _readerState.asStateFlow()

    private val _activeBookmarks = MutableStateFlow<List<BookmarkEntity>>(emptyList())
    val activeBookmarks: StateFlow<List<BookmarkEntity>> = _activeBookmarks.asStateFlow()

    private var searchJob: Job? = null
    private var detailJob: Job? = null
    private var bookmarkObserverJob: Job? = null
    private var activeOnlinePayload: OnlineSessionPayload? = null

    init {
        selectCategory(DefaultDiscoveryCategories.first())
    }

    fun onSearchQueryChanged(query: String) {
        _discoverState.update { it.copy(searchQuery = query) }
    }

    fun submitSearch() {
        val current = _discoverState.value
        val activeQuery = current.searchQuery.trim()
        if (activeQuery.isNotEmpty()) {
            _discoverState.update { it.copy(selectedCategoryId = null) }
            runSearch(query = activeQuery, freeReadableOnly = current.freeReadableOnly, page = 1, append = false)
        } else {
            val category = DefaultDiscoveryCategories.firstOrNull { it.id == current.selectedCategoryId }
                ?: DefaultDiscoveryCategories.first()
            selectCategory(category)
        }
    }

    fun toggleFreeReadableOnly(freeOnly: Boolean) {
        _discoverState.update { it.copy(freeReadableOnly = freeOnly) }
        val state = _discoverState.value
        val query = state.searchQuery.trim().ifEmpty {
            DefaultDiscoveryCategories.firstOrNull { it.id == state.selectedCategoryId }?.searchQuery
                ?: DefaultDiscoveryCategories.first().searchQuery
        }
        runSearch(query = query, freeReadableOnly = freeOnly, page = 1, append = false)
    }

    fun selectCategory(category: DiscoveryCategory) {
        _discoverState.update {
            it.copy(
                selectedCategoryId = category.id,
                searchQuery = "",
                errorMessage = null
            )
        }
        runSearch(
            query = category.searchQuery,
            freeReadableOnly = _discoverState.value.freeReadableOnly,
            page = 1,
            append = false
        )
    }

    fun retrySearch() {
        val state = _discoverState.value
        val query = state.searchQuery.trim().ifEmpty {
            DefaultDiscoveryCategories.firstOrNull { it.id == state.selectedCategoryId }?.searchQuery
                ?: DefaultDiscoveryCategories.first().searchQuery
        }
        runSearch(query = query, freeReadableOnly = state.freeReadableOnly, page = 1, append = false)
    }

    fun loadMoreBooks() {
        val state = _discoverState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        val nextPage = state.currentPage + 1
        val query = state.searchQuery.trim().ifEmpty {
            DefaultDiscoveryCategories.firstOrNull { it.id == state.selectedCategoryId }?.searchQuery
                ?: DefaultDiscoveryCategories.first().searchQuery
        }
        runSearch(query = query, freeReadableOnly = state.freeReadableOnly, page = nextPage, append = true)
    }

    private fun runSearch(
        query: String,
        freeReadableOnly: Boolean,
        page: Int,
        append: Boolean
    ) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _discoverState.update {
                if (append) it.copy(isLoadingMore = true, errorMessage = null)
                else it.copy(isLoading = true, errorMessage = null)
            }
            runCatching {
                repository.searchBooks(
                    rawQuery = query,
                    freeReadableOnly = freeReadableOnly,
                    page = page
                )
            }.onSuccess { result ->
                _discoverState.update { prev ->
                    val merged = if (append) {
                        (prev.books + result.books).distinctBy { it.id }
                    } else {
                        result.books
                    }
                    prev.copy(
                        books = merged,
                        totalFound = result.totalFound,
                        currentPage = page,
                        hasMore = result.hasMore,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _discoverState.update { prev ->
                    prev.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = err.localizedMessage ?: "Unable to connect to Open Library."
                    )
                }
            }
        }
    }

    fun selectBook(book: BookSummary) {
        detailJob?.cancel()
        _detailState.value = BookDetailUiState(
            book = book,
            isLoadingDetails = true,
            formatAvailability = FormatAvailability.Checking
        )
        detailJob = viewModelScope.launch {
            launch {
                runCatching { repository.fetchWorkDescription(book.workKey) }
                    .onSuccess { (desc, extraSubjects) ->
                        _detailState.update {
                            it.copy(
                                description = desc,
                                extraSubjects = extraSubjects,
                                isLoadingDetails = false
                            )
                        }
                    }
                    .onFailure {
                        _detailState.update { it.copy(isLoadingDetails = false) }
                    }
            }
            launch {
                val availability = runCatching { repository.checkReadableFormat(book) }
                    .getOrElse {
                        FormatAvailability.Unavailable(
                            it.localizedMessage ?: "Could not inspect Archive.org formats."
                        )
                    }
                _detailState.update { it.copy(formatAvailability = availability) }
            }
        }
    }

    fun readSelectedBookOnline(onReadyToRead: (String) -> Unit) {
        val state = _detailState.value
        val book = state.book ?: return
        val available = state.formatAvailability as? FormatAvailability.Available ?: return
        if (state.isOpeningOnline || state.isDownloading) return

        viewModelScope.launch {
            _detailState.update { it.copy(isOpeningOnline = true, downloadError = null) }
            runCatching {
                val extractedText = repository.fetchBookTextOnline(available)
                val pages = BookTextParser.paginate(extractedText)
                val sessionEntity = SavedBookEntity(
                    id = book.id,
                    title = book.title,
                    authors = book.authors.joinToString(", ").ifBlank { "Unknown Author" },
                    coverUrl = book.coverLargeUrl ?: book.coverUrl,
                    publishYear = book.publishYear,
                    description = state.description.orEmpty(),
                    subjects = book.subjects.take(8).joinToString(", "),
                    iaId = available.iaId,
                    sourceFormat = available.formatLabel,
                    localFilePath = "",
                    totalPages = pages.size.coerceAtLeast(1),
                    currentPage = 0
                )
                Triple(extractedText, sessionEntity, pages)
            }.onSuccess { (extractedText, sessionEntity, pages) ->
                activeOnlinePayload = OnlineSessionPayload(
                    book = book,
                    description = state.description.orEmpty(),
                    availability = available,
                    extractedText = extractedText
                )
                observeBookmarksForBook(book.id)
                _readerState.value = ReaderUiState(
                    book = sessionEntity,
                    pages = pages,
                    currentPage = 0,
                    isOnlineOnly = true,
                    isSavingOffline = false,
                    isLoading = false
                )
                _detailState.update { it.copy(isOpeningOnline = false, downloadError = null) }
                onReadyToRead(book.id)
            }.onFailure { err ->
                _detailState.update {
                    it.copy(
                        isOpeningOnline = false,
                        downloadError = err.localizedMessage ?: "Failed to open book online."
                    )
                }
            }
        }
    }

    fun downloadSelectedBook(onReadyToRead: (String) -> Unit) {
        val state = _detailState.value
        val book = state.book ?: return
        val available = state.formatAvailability as? FormatAvailability.Available ?: return
        if (state.isDownloading || state.isOpeningOnline) return

        viewModelScope.launch {
            _detailState.update { it.copy(isDownloading = true, downloadError = null) }
            runCatching {
                repository.downloadAndSaveBook(
                    book = book,
                    description = state.description.orEmpty(),
                    availability = available
                )
            }.onSuccess { saved ->
                activeOnlinePayload = null
                _detailState.update { it.copy(isDownloading = false, downloadError = null) }
                onReadyToRead(saved.id)
            }.onFailure { err ->
                _detailState.update {
                    it.copy(
                        isDownloading = false,
                        downloadError = err.localizedMessage ?: "Failed to download book text."
                    )
                }
            }
        }
    }

    fun saveCurrentOnlineBookOffline() {
        val state = _readerState.value
        val payload = activeOnlinePayload ?: return
        if (!state.isOnlineOnly || state.isSavingOffline) return
        if (state.book?.id != payload.book.id) return

        viewModelScope.launch {
            _readerState.update { it.copy(isSavingOffline = true) }
            runCatching {
                repository.saveBookTextOffline(
                    book = payload.book,
                    description = payload.description,
                    availability = payload.availability,
                    extractedText = payload.extractedText,
                    currentPage = state.currentPage
                )
            }.onSuccess { savedEntity ->
                activeOnlinePayload = null
                _readerState.update {
                    it.copy(
                        book = savedEntity,
                        isOnlineOnly = false,
                        isSavingOffline = false
                    )
                }
            }.onFailure {
                _readerState.update { it.copy(isSavingOffline = false) }
            }
        }
    }

    private fun observeBookmarksForBook(bookId: String) {
        bookmarkObserverJob?.cancel()
        bookmarkObserverJob = viewModelScope.launch {
            repository.observeBookmarks(bookId).collect { list ->
                _activeBookmarks.value = list
            }
        }
    }

    fun openBookInReader(bookId: String) {
        observeBookmarksForBook(bookId)

        val currentReader = _readerState.value
        if (currentReader.isOnlineOnly &&
            currentReader.book?.id == bookId &&
            currentReader.pages.isNotEmpty()
        ) {
            return
        }

        _readerState.value = ReaderUiState(isLoading = true)
        viewModelScope.launch {
            runCatching { repository.loadBookPages(bookId) }
                .onSuccess { loaded ->
                    if (loaded == null) {
                        _readerState.value = ReaderUiState(
                            isLoading = false,
                            errorMessage = "This book file could not be found on your device."
                        )
                    } else {
                        val (entity, pages) = loaded
                        val safePage = entity.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                        _readerState.value = ReaderUiState(
                            book = entity,
                            pages = pages,
                            currentPage = safePage,
                            isOnlineOnly = false,
                            isSavingOffline = false,
                            isLoading = false
                        )
                    }
                }
                .onFailure { err ->
                    _readerState.value = ReaderUiState(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Failed to open book."
                    )
                }
        }
    }

    fun onReaderPageChanged(pageIndex: Int) {
        val current = _readerState.value
        val book = current.book ?: return
        val maxIdx = (current.pages.size - 1).coerceAtLeast(0)
        val clamped = pageIndex.coerceIn(0, maxIdx)
        if (clamped == current.currentPage) return

        _readerState.update { it.copy(currentPage = clamped) }
        viewModelScope.launch {
            repository.updateReadingProgress(book.id, clamped)
        }
    }

    fun toggleBookmarkOnCurrentPage() {
        val state = _readerState.value
        val book = state.book ?: return
        val pageIndex = state.currentPage
        val pageText = state.pages.getOrNull(pageIndex).orEmpty()
        val isBookmarked = _activeBookmarks.value.any { it.pageIndex == pageIndex }

        viewModelScope.launch {
            repository.toggleBookmark(book.id, pageIndex, pageText, isBookmarked)
        }
    }

    fun deleteSavedBook(bookId: String) {
        viewModelScope.launch {
            repository.deleteSavedBook(bookId)
        }
    }

    fun setReaderTheme(mode: ReaderThemeMode) {
        viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    }

    fun setReaderFontSize(sizeSp: Float) {
        viewModelScope.launch { preferencesStore.setFontSize(sizeSp) }
    }

    fun setReaderLineSpacing(multiplier: Float) {
        viewModelScope.launch { preferencesStore.setLineSpacing(multiplier) }
    }

    fun setUseSerifFont(useSerif: Boolean) {
        viewModelScope.launch { preferencesStore.setUseSerifFont(useSerif) }
    }
}
