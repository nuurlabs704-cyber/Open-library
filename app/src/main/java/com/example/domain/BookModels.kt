package com.example.domain

data class BookSummary(
    val id: String,
    val workKey: String,
    val title: String,
    val authors: List<String>,
    val publishYear: Int?,
    val coverUrl: String?,
    val coverLargeUrl: String?,
    val iaIds: List<String>,
    val isPublicScan: Boolean,
    val hasFullText: Boolean,
    val ebookAccess: String?,
    val subjects: List<String>
) {
    val primaryAuthor: String
        get() = authors.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Unknown Author"

    val isLikelyFreeReadable: Boolean
        get() = (ebookAccess == "public" || isPublicScan) && iaIds.isNotEmpty()

    val openLibraryUrl: String
        get() = "https://openlibrary.org$workKey"
}

sealed interface FormatAvailability {
    data object Checking : FormatAvailability
    data class Available(
        val iaId: String,
        val fileName: String,
        val formatLabel: String,
        val sizeBytes: Long?
    ) : FormatAvailability

    data class BorrowOnly(val openLibraryUrl: String) : FormatAvailability
    data class Unavailable(val reason: String) : FormatAvailability
}

data class DiscoveryCategory(
    val id: String,
    val label: String,
    val searchQuery: String
)

val DefaultDiscoveryCategories = listOf(
    DiscoveryCategory("classics", "Classics", "subject:\"classic literature\" OR subject:fiction"),
    DiscoveryCategory("philosophy", "Philosophy", "subject:philosophy"),
    DiscoveryCategory("science", "Science", "subject:science"),
    DiscoveryCategory("history", "History", "subject:history"),
    DiscoveryCategory("poetry", "Poetry", "subject:poetry"),
    DiscoveryCategory("africa", "Africa & Ethiopia", "Ethiopia OR Africa history literature"),
    DiscoveryCategory("biography", "Biography", "subject:biography")
)
