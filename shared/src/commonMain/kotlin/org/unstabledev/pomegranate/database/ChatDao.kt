package org.unstabledev.pomegranate.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Insert
    suspend fun insert(chat: ChatDC)

    @Upsert
    suspend fun upsert(chat: ChatDC): Long

    suspend fun upsertAndGet(chat: ChatDC): Flow<ChatDC> {
        val id = upsert(chat)
        return getByKey(id)
    }

    @Query("SELECT * FROM chat")
    fun getAll(): Flow<List<ChatDC>>

    @Query("SELECT * FROM chat WHERE chatCreator = :chatCreator")
    fun getAllOwnedChats(chatCreator: String): Flow<List<ChatDC>>

    @Query("SELECT * FROM chat WHERE chatCreator = :chatCreator AND chatType = :chatType")
    fun tryGet(chatType: String, chatCreator: String): Flow<ChatDC?>

    @Query("SELECT * FROM chat WHERE chatCreator = :chatCreator AND chatType = :chatType AND chatName = :name")
    fun tryGetWithName(name: String, chatType: String, chatCreator: String): Flow<ChatDC?>

    @Query("SELECT * FROM chat WHERE personsEmails LIKE '%' || :email || '%'")
    fun getAllChatsWith(email: String): Flow<List<ChatDC>>

    @Query("SELECT COUNT(*) FROM chat WHERE personsEmails LIKE '%' || :email || '%'")
    fun countChatsWith(email: String): Flow<Int>

    @Query("SELECT * FROM chat WHERE chatName = :chatName LIMIT 1")
    fun getByName(chatName: String): Flow<ChatDC>

    @Query("SELECT * FROM chat WHERE `key` = :key LIMIT 1")
    fun getByKey(key: Long): Flow<ChatDC>

    @Query("SELECT EXISTS(SELECT 1 FROM chat WHERE chatName = :chatName AND chatCreator = :chatCreator AND chatType = :chatType LIMIT 1)")
    suspend fun exists(chatName: String, chatCreator: String, chatType: String): Boolean

    @Query("SELECT chatName FROM chat WHERE chatCreator = :chatCreator AND chatType = :chatType LIMIT 1")
    suspend fun getName(chatCreator: String, chatType: String): String?

    @Query("DELETE FROM chat")
    suspend fun deleteAll()

    @Delete
    suspend fun delete(chat: ChatDC)
}