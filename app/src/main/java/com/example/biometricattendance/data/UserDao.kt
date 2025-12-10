package com.example.biometricattendance.data

import androidx.room.*

@Dao
interface UserDao {
    @Insert fun insert(user: User): Long
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1") suspend fun findByEmail(email: String): User?
    @Update fun update(user: User)
}
