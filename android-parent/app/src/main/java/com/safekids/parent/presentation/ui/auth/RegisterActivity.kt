package com.safekids.parent.presentation.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.safekids.parent.SafeKidsApp
import com.safekids.parent.databinding.ActivityRegisterBinding
import com.safekids.parent.presentation.ui.home.MainActivity
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupViews()
    }

    private fun setupViews() {
        binding.btnRegister.setOnClickListener {
            val phone = binding.etPhone.text.toString().trim()
            val password = binding.etPassword.text.toString()
            val confirmPassword = binding.etConfirmPassword.text.toString()

            if (!validateInput(phone, password, confirmPassword)) return@setOnClickListener

            register(phone, password)
        }

        binding.btnGoLogin.setOnClickListener {
            finish()
        }
    }

    private fun validateInput(phone: String, password: String, confirmPassword: String): Boolean {
        if (phone.isEmpty() || phone.length != 11) {
            binding.tilPhone.error = getString(com.safekids.parent.R.string.invalid_phone)
            return false
        }
        binding.tilPhone.error = null

        if (password.length < 3) {
            binding.tilPassword.error = getString(com.safekids.parent.R.string.invalid_password)
            return false
        }
        binding.tilPassword.error = null

        if (password != confirmPassword) {
            binding.tilConfirmPassword.error = getString(com.safekids.parent.R.string.password_mismatch)
            return false
        }
        binding.tilConfirmPassword.error = null

        return true
    }

    private fun register(phone: String, password: String) {
        setLoading(true)

        lifecycleScope.launch {
            val result = SafeKidsApp.instance.repository.register(phone, password)
            setLoading(false)

            when (result) {
                is com.safekids.parent.data.repository.Result.Success -> {
                    Toast.makeText(this@RegisterActivity, com.safekids.parent.R.string.register_success, Toast.LENGTH_SHORT).show()
                    // Auto login after register
                    startActivity(Intent(this@RegisterActivity, MainActivity::class.java))
                    finish()
                }
                is com.safekids.parent.data.repository.Result.Error -> {
                    Toast.makeText(this@RegisterActivity, result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnRegister.isEnabled = !loading
        binding.btnGoLogin.isEnabled = !loading
    }
}