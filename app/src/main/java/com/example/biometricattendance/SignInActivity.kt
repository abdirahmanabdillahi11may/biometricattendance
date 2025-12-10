package com.example.biometricattendance

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.biometricattendance.databinding.ActivitySignInBinding
import com.example.biometricattendance.data.Repository
import com.example.biometricattendance.util.Utils
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class SignInActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySignInBinding
    private val repo by lazy { Repository.getInstance(applicationContext) }
    private val scope = MainScope()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignInBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val newEmail = intent.getStringExtra("newUserEmail")
        if (!newEmail.isNullOrEmpty()) binding.etEmail.setText(newEmail)

        binding.btnSignup.setOnClickListener {
            startActivity(Intent(this, SignupActivity::class.java))
        }

        binding.btnSignIn.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val pass = binding.etPassword.text.toString()
            if (!Utils.isValidEmail(email)) {
                binding.tvError.text = "Invalid email"
                binding.tvError.visibility = android.view.View.VISIBLE
                return@setOnClickListener
            }
            scope.launch {
                val user = repo.findUserByEmail(email)
                if (user == null || user.passwordHash != Utils.hash(pass)) {
                    binding.tvError.text = "Invalid credentials"
                    binding.tvError.visibility = android.view.View.VISIBLE
                    return@launch
                }
                // Auth success; pass userId to HomeActivity
                val i = Intent(this@SignInActivity, HomeActivity::class.java)
                i.putExtra("userId", user.id)
                startActivity(i)
                finish()
            }
        }
    }
}