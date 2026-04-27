package com.safekids.parent.presentation.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.safekids.parent.SafeKidsApp
import com.safekids.parent.databinding.ActivityLoginBinding
import com.safekids.parent.presentation.ui.home.MainActivity
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupViews()
    }

    private fun setupViews() {
        binding.btnLogin.setOnClickListener {
            val phone = binding.etPhone.text.toString().trim()
            val password = binding.etPassword.text.toString()

            if (!validateInput(phone, password)) return@setOnClickListener

            login(phone, password)
        }

        binding.btnGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // 快速测试登录按钮 - 使用测试账号 final/1
        binding.btnGoRegister.setOnLongClickListener {
            login("final", "1")
            true
        }
    }

    private fun validateInput(phone: String, password: String): Boolean {
        // 简化验证：只需非空
        if (phone.isEmpty()) {
            binding.tilPhone.error = "请输入用户名"
            return false
        }
        binding.tilPhone.error = null

        if (password.isEmpty()) {
            binding.tilPassword.error = "请输入密码"
            return false
        }
        binding.tilPassword.error = null

        return true
    }

    private fun login(phone: String, password: String) {
        setLoading(true)

        lifecycleScope.launch {
            val result = SafeKidsApp.instance.repository.login(phone, password)
            setLoading(false)

            when (result) {
                is com.safekids.parent.data.repository.Result.Success -> {
                    Toast.makeText(this@LoginActivity, com.safekids.parent.R.string.login_success, Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()
                }
                is com.safekids.parent.data.repository.Result.Error -> {
                    Toast.makeText(this@LoginActivity, result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnLogin.isEnabled = !loading
        binding.btnGoRegister.isEnabled = !loading
    }
}