package com.example.biometricattendance.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class Repository private constructor(context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val userDao = db.userDao()
    private val attendanceDao = db.attendanceDao()

    suspend fun createUser(user: User): Long = withContext(Dispatchers.IO) { userDao.insert(user) }
    suspend fun findUserByEmail(email: String): User? = withContext(Dispatchers.IO) { userDao.findByEmail(email) }
    suspend fun updateUser(user: User) = withContext(Dispatchers.IO) { userDao.update(user) }
    suspend fun insertAttendance(att: Attendance): Long = withContext(Dispatchers.IO) { attendanceDao.insert(att) }
    suspend fun getAttendanceForUser(userId: Long): List<Attendance> = withContext(Dispatchers.IO) { attendanceDao.getForUser(userId) }
    suspend fun getAttendanceForUserOnDate(userId: Long, date: String): Attendance? = withContext(Dispatchers.IO) { attendanceDao.getForUserOnDate(userId, date) }

    companion object {
        @Volatile private var INSTANCE: Repository? = null
        fun getInstance(context: Context): Repository =
            INSTANCE ?: synchronized(this) { INSTANCE ?: Repository(context.applicationContext).also { INSTANCE = it } }
    }
}