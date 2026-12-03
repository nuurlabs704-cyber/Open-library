package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_books")
data class SavedBookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val authors: String,
    val coverUrl: String?,
    val publishYear: Int?,
    val description: String,
    val subjects: String,
    val iaId: String?,
    val sourceFormat: String,
    val localFilePath: String,
    val totalPages: Int,
    val currentPage: Int = 0,
    val lastReadAt: Long = System.currentTimeMillis(),
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: String,
    val pageIndex: Int,
    val excerpt: String,
    val createdAt: Long = System.currentTimeMillis()
)
