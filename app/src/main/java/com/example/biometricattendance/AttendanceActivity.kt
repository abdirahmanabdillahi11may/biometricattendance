package com.example.biometricattendance

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.biometricattendance.databinding.ActivityAttendanceBinding
import com.example.biometricattendance.data.Repository
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class AttendanceActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAttendanceBinding
    private val repo by lazy { Repository.getInstance(applicationContext) }
    private val scope = MainScope()
    private var userId: Long = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAttendanceBinding.inflate(layoutInflater)
        setContentView(binding.root)
        userId = intent.getLongExtra("userId", -1)
        if (userId == -1L) finish()
        load()
    }

    private fun load() {
        scope.launch {
            val list = repo.getAttendanceForUser(userId)
            runOnUiThread {
                binding.container.removeAllViews()
                if (list.isEmpty()) {
                    val tv = android.widget.TextView(this@AttendanceActivity)
                    tv.text = "No attendance records"
                    binding.container.addView(tv)
                } else {
                    for (a in list) {
                        val tv = android.widget.TextView(this@AttendanceActivity)
                        tv.text = "${a.date}: In=${a.checkInTime ?: "-"} Out=${a.checkOutTime ?: "-"} @(${String.format("%.4f", a.latitude)}, ${String.format("%.4f", a.longitude)})"
                        binding.container.addView(tv)
                    }
                }
            }
        }
    }
}
