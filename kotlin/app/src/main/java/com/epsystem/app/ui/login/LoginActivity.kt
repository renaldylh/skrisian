package com.epsystem.app.ui.login

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.epsystem.app.R
import com.epsystem.app.data.repository.AuthRepository
import com.epsystem.app.databinding.ActivityLoginBinding
import com.epsystem.app.ui.main.MainActivity
import kotlinx.coroutines.launch

/**
 * Login screen for user authentication - EPSystem
 */
class LoginActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityLoginBinding
    private val authRepository = AuthRepository()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Check if already logged in
        if (authRepository.isLoggedIn()) {
            navigateToMain()
            return
        }
        
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupViews()
    }
    
    private fun setupViews() {
        binding.apply {
            btnLogin.setOnClickListener {
                val email = etEmail.text.toString().trim()
                val password = etPassword.text.toString().trim()
                
                if (validateInput(email, password)) {
                    performLogin(email, password)
                }
            }
            
            // Toggle password visibility
            ivTogglePassword.setOnClickListener {
                val inputType = etPassword.inputType
                if (inputType == android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD) {
                    etPassword.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    ivTogglePassword.setImageResource(R.drawable.ic_visibility)
                } else {
                    etPassword.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                    ivTogglePassword.setImageResource(R.drawable.ic_visibility_off)
                }
                etPassword.setSelection(etPassword.text?.length ?: 0)
            }
        }
    }
    
    private fun validateInput(email: String, password: String): Boolean {
        var isValid = true
        
        binding.apply {
            if (email.isEmpty()) {
                Toast.makeText(this@LoginActivity, getString(R.string.error_email_required), Toast.LENGTH_SHORT).show()
                isValid = false
            } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this@LoginActivity, "Format email tidak valid", Toast.LENGTH_SHORT).show()
                isValid = false
            }
            
            if (password.isEmpty()) {
                Toast.makeText(this@LoginActivity, getString(R.string.error_password_required), Toast.LENGTH_SHORT).show()
                isValid = false
            } else if (password.length < 6) {
                Toast.makeText(this@LoginActivity, "Password minimal 6 karakter", Toast.LENGTH_SHORT).show()
                isValid = false
            }
        }
        
        return isValid
    }
    
    private fun performLogin(email: String, password: String) {
        showLoading(true)
        Log.d("LoginActivity", "Attempting login with email: $email")
        
        lifecycleScope.launch {
            try {
                val result = authRepository.login(email, password)
                result.fold(
                    onSuccess = {
                        Log.d("LoginActivity", "Login successful")
                        showLoading(false)
                        navigateToMain()
                    },
                    onFailure = { exception ->
                        Log.e("LoginActivity", "Login failed: ${exception.message}", exception)
                        showLoading(false)
                        // Tampilkan error asli dari Firebase untuk debugging
                        val errorMessage = when {
                            exception.message?.contains("password is invalid") == true -> 
                                "Password salah"
                            exception.message?.contains("no user record") == true -> 
                                "Email tidak terdaftar"
                            exception.message?.contains("network") == true -> 
                                "Tidak ada koneksi internet"
                            exception.message?.contains("blocked") == true -> 
                                "Akun diblokir karena terlalu banyak percobaan"
                            else -> "Login gagal: ${exception.message}"
                        }
                        Toast.makeText(
                            this@LoginActivity,
                            errorMessage,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            } catch (e: Exception) {
                Log.e("LoginActivity", "Login exception: ${e.message}", e)
                showLoading(false)
                Toast.makeText(
                    this@LoginActivity,
                    "Error: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    
    private fun showLoading(show: Boolean) {
        binding.apply {
            progressBar.visibility = if (show) View.VISIBLE else View.GONE
            btnLogin.isEnabled = !show
        }
    }
    
    private fun navigateToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
