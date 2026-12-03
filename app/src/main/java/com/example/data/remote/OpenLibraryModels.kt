package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenLibrarySearchResponse(
    @Json(name = "numFound") val numFound: Int = 0,
    @Json(name = "start") val start: Int = 0,
    @Json(name = "docs") val docs: List<OpenLibraryDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OpenLibraryDoc(
    @Json(name = "key") val key: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "author_name") val authorName: List<String>? = null,
    @Json(name = "first_publish_year") val firstPublishYear: Int? = null,
    @Json(name = "cover_i") val coverId: Long? = null,
    @Json(name = "ia") val ia: List<String>? = null,
    @Json(name = "public_scan_b") val publicScan: Boolean? = null,
    @Json(name = "has_fulltext") val hasFulltext: Boolean? = null,
    @Json(name = "ebook_access") val ebookAccess: String? = null,
    @Json(name = "subject") val subject: List<String>? = null,
    @Json(name = "language") val language: List<String>? = null,
    @Json(name = "edition_count") val editionCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class OpenLibraryWorkResponse(
    @Json(name = "title") val title: String? = null,
    @Json(name = "description") val description: Any? = null,
    @Json(name = "subjects") val subjects: List<String>? = null
) {
    fun extractDescription(): String? {
        return when (val desc = description) {
            is String -> desc.trim().takeIf { it.isNotEmpty() }
            is Map<*, *> -> (desc["value"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            else -> null
        }
    }
}

@JsonClass(generateAdapter = true)
data class ArchiveMetadataResponse(
    @Json(name = "metadata") val metadata: Map<String, Any>? = null,
    @Json(name = "files") val files: List<ArchiveFileEntry>? = null
) {
    fun isRestricted(): Boolean {
        val restricted = metadata?.get("access-restricted-item")?.toString()
        return restricted.equals("true", ignoreCase = true)
    }
}

@JsonClass(generateAdapter = true)
data class ArchiveFileEntry(
    @Json(name = "name") val name: String? = null,
    @Json(name = "format") val format: String? = null,
    @Json(name = "size") val size: String? = null
)
