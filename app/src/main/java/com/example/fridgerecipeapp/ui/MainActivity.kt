package com.example.fridgerecipeapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.fridgerecipeapp.R
import com.example.fridgerecipeapp.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentTag: String? = null

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_fridge -> switchTo(FridgeFragment(), "fridge")
                R.id.nav_recipe -> switchTo(RecipeFragment(), "recipe")
                R.id.nav_favorite -> switchTo(FavoriteFragment(), "favorite")
                R.id.nav_settings -> switchTo(SettingsFragment(), "settings")
            }
            true
        }

        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.nav_fridge
        } else {
            currentTag = savedInstanceState.getString(KEY_TAG)
            currentTag?.let { tag ->
                supportFragmentManager.findFragmentByTag(tag)?.let { fragment ->
                    supportFragmentManager.beginTransaction().show(fragment).commit()
                }
            }
        }

        askNotificationPermission()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_TAG, currentTag)
    }

    /** 供「推荐」页在未配置 Key 时跳转到设置页 */
    fun openSettings() {
        binding.bottomNav.selectedItemId = R.id.nav_settings
    }

    private fun switchTo(fragment: Fragment, tag: String) {
        if (currentTag == tag) return
        val fragmentManager = supportFragmentManager
        val transaction = fragmentManager.beginTransaction()
        fragmentManager.fragments.forEach { transaction.hide(it) }
        val existing = fragmentManager.findFragmentByTag(tag)
        if (existing == null) {
            transaction.add(R.id.fragment_container, fragment, tag)
        } else {
            transaction.show(existing)
        }
        transaction.commitAllowingStateLoss()
        currentTag = tag
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private companion object {
        const val KEY_TAG = "current_fragment_tag"
    }
}
