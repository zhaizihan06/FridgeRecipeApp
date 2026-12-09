package com.example.fridgerecipeapp.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.fridgerecipeapp.entity.ShoppingItem
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingDao {

    @Insert
    suspend fun insert(item: ShoppingItem): Long

    @Update
    suspend fun update(item: ShoppingItem)

    @Delete
    suspend fun delete(item: ShoppingItem)

    @Query("SELECT * FROM shopping_item ORDER BY done ASC, addedTime DESC")
    fun observeAll(): Flow<List<ShoppingItem>>

    @Query("SELECT * FROM shopping_item ORDER BY done ASC, addedTime DESC")
    suspend fun getAllOnce(): List<ShoppingItem>

    @Query("SELECT * FROM shopping_item WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): ShoppingItem?

    @Query("DELETE FROM shopping_item WHERE done = 1")
    suspend fun deleteDone()

    @Query("DELETE FROM shopping_item")
    suspend fun deleteAll()
}
