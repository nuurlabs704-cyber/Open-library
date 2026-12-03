package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM saved_books ORDER BY lastReadAt DESC")
    fun observeSavedBooks(): Flow<List<SavedBookEntity>>

    @Query("SELECT * FROM saved_books WHERE id = :bookId LIMIT 1")
    fun observeBookById(bookId: String): Flow<SavedBookEntity?>

    @Query("SELECT * FROM saved_books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: String): SavedBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: SavedBookEntity)

    @Query("UPDATE saved_books SET currentPage = :pageIndex, lastReadAt = :timestamp WHERE id = :bookId")
    suspend fun updateReadingProgress(bookId: String, pageIndex: Int, timestamp: Long)

    @Query("DELETE FROM saved_books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: String)

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY pageIndex ASC")
    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId AND pageIndex = :pageIndex")
    suspend fun deleteBookmarkByPage(bookId: String, pageIndex: Int)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId")
    suspend fun deleteBookmarksForBook(bookId: String)
}

@Database(
    entities = [SavedBookEntity::class, BookmarkEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "openshelf_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
