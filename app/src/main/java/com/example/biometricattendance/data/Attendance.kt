package com.example.biometricattendance.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "attendance")
data class Attendance(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val date: String, // ISO yyyy-MM-dd
    val checkInTime: String?, // HH:mm:ss or null
    val checkOutTime: String?, // HH:mm:ss or null
    val latitude: Double,
    val longitude: Double
)