package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.local.BookDao
import com.example.data.local.BookmarkEntity
import com.example.data.local.SavedBookEntity
import com.example.data.remote.ArchiveOrgApi
import com.example.data.remote.BookTextParser
import com.example.data.remote.NetworkModule
import com.example.data.remote.OpenLibraryApi
import com.example.data.remote.OpenLibraryDoc
import com.example.domain.BookSummary
import com.example.domain.FormatAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

data class SearchPageResult(
    val books: List<BookSummary>,
    val totalFound: Int,
    val hasMore: Boolean
)

class BookRepository(
    private val context: Context,
    private val bookDao: BookDao,
    private val openLibraryApi: OpenLibraryApi = NetworkModule.openLibraryApi,
    private val archiveOrgApi: ArchiveOrgApi = NetworkModule.archiveOrgApi,
    private val okHttpClient: OkHttpClient = NetworkModule.okHttpClient
) {
    val savedBooks: Flow<List<SavedBookEntity>> = bookDao.observeSavedBooks()

    fun observeSavedBook(bookId: String): Flow<SavedBookEntity?> = bookDao.observeBookById(bookId)

    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>> = bookDao.observeBookmarks(bookId)

    suspend fun searchBooks(
        rawQuery: String,
        freeReadableOnly: Boolean,
        page: Int,
        limit: Int = 24
    ): SearchPageResult = withContext(Dispatchers.IO) {
        val baseQuery = rawQuery.trim().ifEmpty { "subject:\"classic literature\"" }
        val effectiveQuery = if (freeReadableOnly) {
            "($baseQuery) AND ebook_access:public"
        } else {
            baseQuery
        }

        val response = openLibraryApi.searchBooks(
            query = effectiveQuery,
            page = page,
            limit = limit
        )

        val mapped = response.docs.mapNotNull { it.toBookSummary() }
        val loadedSoFar = (page - 1) * limit + response.docs.size
        SearchPageResult(
            books = mapped,
            totalFound = response.numFound,
            hasMore = loadedSoFar < response.numFound && response.docs.isNotEmpty()
        )
    }

    suspend fun fetchWorkDescription(workKey: String): Pair<String?, List<String>> =
        withContext(Dispatchers.IO) {
            val cleanId = workKey.removePrefix("/works/").trim('/')
            if (cleanId.isEmpty()) return@withContext null to emptyList()
            val details = openLibraryApi.getWorkDetails(cleanId)
            val description = details.extractDescription()
            val subjects = details.subjects?.take(8) ?: emptyList()
            description to subjects
        }

    suspend fun checkReadableFormat(book: BookSummary): FormatAvailability =
        withContext(Dispatchers.IO) {
            if (book.iaIds.isEmpty()) {
                return@withContext if (book.ebookAccess == "borrowable") {
                    FormatAvailability.BorrowOnly(book.openLibraryUrl)
                } else {
                    FormatAvailability.Unavailable("No digital scan linked to this catalog record.")
                }
            }

            var sawRestricted = false
            for (iaId in book.iaIds.take(5)) {
                val meta = runCatching { archiveOrgApi.getItemMetadata(iaId) }.getOrNull() ?: continue
                if (meta.isRestricted()) {
                    sawRestricted = true
                    continue
                }
                val files = meta.files ?: continue

                val cleanTxt = files.firstOrNull { entry ->
                    val name = entry.name?.lowercase().orEmpty()
                    name.endsWith(".txt") &&
                        !name.endsWith("_djvu.txt") &&
                        !name.contains("meta") &&
                        !name.contains("_files")
                }
                if (cleanTxt?.name != null) {
                    return@withContext FormatAvailability.Available(
                        iaId = iaId,
                        fileName = cleanTxt.name,
                        formatLabel = "Plain Text",
                        sizeBytes = cleanTxt.size?.toLongOrNull()
                    )
                }

                val epub = files.firstOrNull { entry ->
                    entry.name?.lowercase()?.endsWith(".epub") == true
                }
                if (epub?.name != null) {
                    return@withContext FormatAvailability.Available(
                        iaId = iaId,
                        fileName = epub.name,
                        formatLabel = "EPUB",
                        sizeBytes = epub.size?.toLongOrNull()
                    )
                }

                val djvuTxt = files.firstOrNull { entry ->
                    entry.name?.lowercase()?.endsWith("_djvu.txt") == true
                }
                if (djvuTxt?.name != null) {
                    return@withContext FormatAvailability.Available(
                        iaId = iaId,
                        fileName = djvuTxt.name,
                        formatLabel = "OCR Full Text",
                        sizeBytes = djvuTxt.size?.toLongOrNull()
                    )
                }
            }

            if (sawRestricted || book.ebookAccess == "borrowable") {
                FormatAvailability.BorrowOnly(book.openLibraryUrl)
            } else {
                FormatAvailability.Unavailable("This edition only has image scans or external metadata.")
            }
        }

    suspend fun fetchBookTextOnline(
        availability: FormatAvailability.Available
    ): String = withContext(Dispatchers.IO) {
        val encodedFile = Uri.encode(availability.fileName, "/")
        val downloadUrl = "https://archive.org/download/${availability.iaId}/$encodedFile"

        val request = Request.Builder()
            .url(downloadUrl)
            .header("User-Agent", "OpenShelfAndroid/1.0 (Open Library Reader)")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to load book (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            if (availability.fileName.lowercase().endsWith(".epub")) {
                BookTextParser.extractEpubText(body.byteStream())
            } else {
                val raw = body.string()
                BookTextParser.cleanPlainText(raw)
            }
        }
    }

    suspend fun saveBookTextOffline(
        book: BookSummary,
        description: String,
        availability: FormatAvailability.Available,
        extractedText: String,
        currentPage: Int = 0
    ): SavedBookEntity = withContext(Dispatchers.IO) {
        val pages = BookTextParser.paginate(extractedText)
        val booksDir = File(context.filesDir, "books").apply { mkdirs() }
        val localFile = File(booksDir, "${book.id}.txt")
        localFile.writeText(extractedText)

        val safePage = currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        val entity = SavedBookEntity(
            id = book.id,
            title = book.title,
            authors = book.authors.joinToString(", ").ifBlank { "Unknown Author" },
            coverUrl = book.coverLargeUrl ?: book.coverUrl,
            publishYear = book.publishYear,
            description = description,
            subjects = book.subjects.take(8).joinToString(", "),
            iaId = availability.iaId,
            sourceFormat = availability.formatLabel,
            localFilePath = localFile.absolutePath,
            totalPages = pages.size.coerceAtLeast(1),
            currentPage = safePage,
            lastReadAt = System.currentTimeMillis(),
            downloadedAt = System.currentTimeMillis()
        )
        bookDao.upsertBook(entity)
        entity
    }

    suspend fun downloadAndSaveBook(
        book: BookSummary,
        description: String,
        availability: FormatAvailability.Available
    ): SavedBookEntity {
        val extractedText = fetchBookTextOnline(availability)
        return saveBookTextOffline(
            book = book,
            description = description,
            availability = availability,
            extractedText = extractedText
        )
    }

    suspend fun loadBookPages(bookId: String): Pair<SavedBookEntity, List<String>>? =
        withContext(Dispatchers.IO) {
            val entity = bookDao.getBookById(bookId) ?: return@withContext null
            val file = File(entity.localFilePath)
            if (!file.exists()) return@withContext null
            val rawText = file.readText()
            val cleanedText = BookTextParser.stripArchiveBoilerplate(rawText)
                .ifBlank { rawText }
            if (cleanedText != rawText) {
                file.writeText(cleanedText)
            }
            val pages = BookTextParser.paginate(cleanedText)
            val safeCurrent = entity.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            val updatedEntity = if (pages.size != entity.totalPages || safeCurrent != entity.currentPage) {
                entity.copy(
                    totalPages = pages.size.coerceAtLeast(1),
                    currentPage = safeCurrent
                ).also { bookDao.upsertBook(it) }
            } else {
                entity
            }
            updatedEntity to pages
        }

    suspend fun updateReadingProgress(bookId: String, pageIndex: Int) =
        withContext(Dispatchers.IO) {
            bookDao.updateReadingProgress(bookId, pageIndex, System.currentTimeMillis())
        }

    suspend fun toggleBookmark(bookId: String, pageIndex: Int, pageText: String, isBookmarked: Boolean) =
        withContext(Dispatchers.IO) {
            if (isBookmarked) {
                bookDao.deleteBookmarkByPage(bookId, pageIndex)
            } else {
                val snippet = pageText
                    .lineSequence()
                    .firstOrNull { it.isNotBlank() }
                    ?.take(90)
                    ?.trim()
                    ?: "Page ${pageIndex + 1}"
                bookDao.insertBookmark(
                    BookmarkEntity(
                        bookId = bookId,
                        pageIndex = pageIndex,
                        excerpt = snippet
                    )
                )
            }
        }

    suspend fun deleteSavedBook(bookId: String) = withContext(Dispatchers.IO) {
        val existing = bookDao.getBookById(bookId)
        if (existing != null) {
            runCatching { File(existing.localFilePath).delete() }
        }
        bookDao.deleteBookmarksForBook(bookId)
        bookDao.deleteBookById(bookId)
    }

    private fun OpenLibraryDoc.toBookSummary(): BookSummary? {
        val workKey = key?.takeIf { it.isNotBlank() } ?: return null
        val safeTitle = title?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val cleanId = workKey.substringAfterLast('/').ifBlank { workKey.hashCode().toString() }
        val mediumCover = coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }
        val largeCover = coverId?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg" }

        return BookSummary(
            id = cleanId,
            workKey = workKey,
            title = safeTitle,
            authors = authorName ?: emptyList(),
            publishYear = firstPublishYear,
            coverUrl = mediumCover,
            coverLargeUrl = largeCover,
            iaIds = ia ?: emptyList(),
            isPublicScan = publicScan == true,
            hasFullText = hasFulltext == true,
            ebookAccess = ebookAccess,
            subjects = subject?.take(6) ?: emptyList()
        )
    }
}
