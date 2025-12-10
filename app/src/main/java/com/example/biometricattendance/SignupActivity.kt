package com.example.biometricattendance

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.biometricattendance.databinding.ActivitySignupBinding
import com.example.biometricattendance.util.Utils

class SignupActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySignupBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnNext.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()
            if (name.isEmpty() || email.isEmpty()) {
                binding.tvError.text = "Enter name and email"
                binding.tvError.visibility = android.view.View.VISIBLE
                return@setOnClickListener
            }
            if (!Utils.isValidEmail(email)) {
                binding.tvError.text = "Invalid email"
                binding.tvError.visibility = android.view.View.VISIBLE
                return@setOnClickListener
            }
            binding.tvError.visibility = android.view.View.GONE
            val intent = Intent(this, SetPasswordActivity::class.java)
            intent.putExtra("name", name)
            intent.putExtra("email", email)
            startActivity(intent)
        }
    }
}