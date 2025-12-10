package com.example.biometricattendance.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface AttendanceDao {
    @Insert fun insert(att: Attendance): Long
    @Query("SELECT * FROM attendance WHERE userId = :userId ORDER BY date DESC") suspend fun getForUser(userId: Long): List<Attendance>
    @Query("SELECT * FROM attendance WHERE userId = :userId AND date = :date LIMIT 1") suspend fun getForUserOnDate(userId: Long, date: String): Attendance?
}