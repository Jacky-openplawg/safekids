package com.safekids.parent.presentation.ui.home

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.textfield.TextInputEditText
import com.safekids.parent.R
import com.safekids.parent.SafeKidsApp
import com.safekids.parent.data.repository.Result
import com.safekids.parent.data.repository.TokenRepository
import com.safekids.parent.databinding.ActivityMainBinding
import com.safekids.parent.domain.model.Child
import com.safekids.parent.domain.model.Family
import com.safekids.parent.presentation.ui.auth.LoginActivity
import com.safekids.parent.presentation.ui.request.PendingRequestsActivity
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentFamily: Family? = null
    private var children: List<Child> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerViews()
        setupSwipeRefresh()
        setupClickListeners()
        loadData()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
    }

    private fun setupRecyclerViews() {
        binding.rvChildren.layoutManager = LinearLayoutManager(this)
        binding.rvAlerts.layoutManager = LinearLayoutManager(this)
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setColorSchemeResources(R.color.primary)
        binding.swipeRefresh.setOnRefreshListener {
            loadData()
        }
    }

    private fun setupClickListeners() {
        binding.btnAddChild?.setOnClickListener {
            showAddChildDialog()
        }
        binding.btnAddChild2?.setOnClickListener {
            showAddChildDialog()
        }
        binding.btnPendingRequests.setOnClickListener {
            startActivity(android.content.Intent(this, PendingRequestsActivity::class.java))
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_logout -> {
                logout()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun logout() {
        lifecycleScope.launch {
            TokenRepository(this@MainActivity).clearToken()
            startActivity(android.content.Intent(this@MainActivity, LoginActivity::class.java))
            finish()
        }
    }

    private fun loadData() {
        showLoading(true)

        lifecycleScope.launch {
            // First get family list
            when (val result = SafeKidsApp.instance.repository.listFamilies()) {
                is Result.Success -> {
                    val families = result.data
                    if (families.isEmpty()) {
                        // No family, prompt to create one
                        showCreateFamilyDialog()
                    } else {
                        currentFamily = families.first()
                        loadFamilyDetail()
                    }
                }
                is Result.Error -> {
                    showLoading(false)
                    binding.swipeRefresh.isRefreshing = false
                    Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun loadFamilyDetail() {
        val family = currentFamily ?: return

        lifecycleScope.launch {
            when (val result = SafeKidsApp.instance.repository.getFamilyDetail(family.id)) {
                is Result.Success -> {
                    val (fam, childList, _) = result.data
                    currentFamily = fam
                    children = childList
                    updateUI()
                }
                is Result.Error -> {
                    Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                }
            }
            showLoading(false)
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun updateUI() {
        binding.tvFamilyName.text = currentFamily?.name ?: ""
        android.util.Log.d("MainActivity", "updateUI: children count = ${children.size}, family = ${currentFamily?.name}")

        if (children.isEmpty()) {
            binding.layoutEmpty.visibility = View.VISIBLE
            binding.rvChildren.visibility = View.GONE
            binding.btnAddChild2.visibility = View.GONE
        } else {
            binding.layoutEmpty.visibility = View.GONE
            binding.rvChildren.visibility = View.VISIBLE
            binding.btnAddChild2.visibility = View.VISIBLE
            children.forEach { c ->
                android.util.Log.d("MainActivity", "child: id=${c.id}, name=${c.name}, deviceType=${c.deviceType}")
            }
            binding.rvChildren.adapter = ChildrenAdapter(children, currentFamily?.id ?: "")
        }

        // Load alerts for each child
        loadAlerts()
    }

    private fun loadAlerts() {
        if (children.isEmpty()) {
            binding.tvNoAlerts.visibility = View.VISIBLE
            return
        }

        lifecycleScope.launch {
            var hasAlerts = false
            for (child in children) {
                when (val result = SafeKidsApp.instance.repository.getAlerts(child.id)) {
                    is Result.Success -> {
                        if (result.data.isNotEmpty()) {
                            hasAlerts = true
                            binding.rvAlerts.adapter = AlertsAdapter(result.data)
                            break
                        }
                    }
                    is Result.Error -> { /* ignore */ }
                }
            }
            binding.tvNoAlerts.visibility = if (hasAlerts) View.GONE else View.VISIBLE
        }
    }

    private fun showCreateFamilyDialog() {
        val input = TextInputEditText(this)
        input.hint = getString(R.string.family_name)

        AlertDialog.Builder(this)
            .setTitle(R.string.create_family)
            .setView(input)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    createFamily(name)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun createFamily(name: String) {
        lifecycleScope.launch {
            when (val result = SafeKidsApp.instance.repository.createFamily(name)) {
                is Result.Success -> {
                    currentFamily = result.data
                    Toast.makeText(this@MainActivity, "家庭已创建", Toast.LENGTH_SHORT).show()
                    loadFamilyDetail()
                }
                is Result.Error -> {
                    Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                    showLoading(false)
                }
            }
        }
    }

    private fun showAddChildDialog() {
        val input = TextInputEditText(this)
        input.hint = getString(R.string.child_name)

        AlertDialog.Builder(this)
            .setTitle(R.string.add_child)
            .setView(input)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    addChild(name)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun addChild(name: String) {
        val family = currentFamily ?: return

        lifecycleScope.launch {
            when (val result = SafeKidsApp.instance.repository.addChild(family.id, name, "android")) {
                is Result.Success -> {
                    Toast.makeText(this@MainActivity, "孩子设备已添加", Toast.LENGTH_SHORT).show()
                    loadFamilyDetail()
                }
                is Result.Error -> {
                    Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
    }
}