package com.example.biometricattendance

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import com.example.biometricattendance.databinding.ActivitySetPasswordBinding
import com.example.biometricattendance.data.User
import com.example.biometricattendance.data.Repository
import com.example.biometricattendance.util.Utils

class SetPasswordActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySetPasswordBinding
    private val repo by lazy { Repository.getInstance(applicationContext) }
    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySetPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val name = intent.getStringExtra("name") ?: ""
        val email = intent.getStringExtra("email") ?: ""
        binding.tvInfo.text = "Signing up: $name\n$email"

        binding.btnSignup.setOnClickListener {
            val pass = binding.etPassword.text.toString()
            val conf = binding.etConfirm.text.toString()
            if (pass.length < 6) {
                binding.tvError.text = "Password must be >=6 chars"
                binding.tvError.visibility = android.view.View.VISIBLE
                return@setOnClickListener
            }
            if (pass != conf) {
                binding.tvError.text = "Passwords do not match"
                binding.tvError.visibility = android.view.View.VISIBLE
                return@setOnClickListener
            }
            binding.tvError.visibility = android.view.View.GONE
            scope.launch {
                val existing = repo.findUserByEmail(email)
                if (existing != null) {
                    binding.tvError.text = "User already exists"
                    binding.tvError.visibility = android.view.View.VISIBLE
                    return@launch
                }
                val u = User(name = name, email = email, passwordHash = Utils.hash(pass))
                val id = repo.createUser(u)
                // Navigate to SignIn with a success message
                val intent = Intent(this@SetPasswordActivity, SignInActivity::class.java)
                intent.putExtra("newUserEmail", email)
                startActivity(intent)
                finish()
            }
        }
    }
}