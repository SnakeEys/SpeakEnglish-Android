package com.english.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.commit
import androidx.lifecycle.lifecycleScope
import com.english.app.R
import com.english.app.data.pronunciation.ModelDownloadManager
import com.english.app.data.pronunciation.ModelDownloadState
import com.english.app.data.pronunciation.ModelVersionChecker
import com.english.app.ui.common.OperationThrottle
import com.english.app.ui.library.LibraryFragment
import com.english.app.ui.mine.MineFragment
import com.english.app.ui.settings.SettingsActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 首页容器：底部 ARTICLES / MINE 双 TAB，Fragment 用 add + show/hide 保持状态。 */
class HomeActivity : AppCompatActivity() {

    private val throttle = OperationThrottle()

    private lateinit var bottomNav: BottomNavigationView
    private var selectedTab = HomeTab.ARTICLES
    private var suppressListener = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        bottomNav = findViewById(R.id.homeBottomNav)
        if (savedInstanceState == null) {
            val mine = MineFragment()
            supportFragmentManager.commit {
                add(R.id.homeFragmentContainer, LibraryFragment(), TAG_LIBRARY)
                add(R.id.homeFragmentContainer, mine, TAG_MINE)
                hide(mine)
            }
        } else {
            selectedTab = savedInstanceState.getString(KEY_SELECTED_TAB)
                ?.let { name -> HomeTab.entries.firstOrNull { it.name == name } }
                ?: HomeTab.ARTICLES
        }

        bottomNav.setOnItemSelectedListener { item ->
            val tab = when (item.itemId) {
                R.id.nav_articles -> HomeTab.ARTICLES
                R.id.nav_mine -> HomeTab.MINE
                else -> return@setOnItemSelectedListener false
            }
            if (suppressListener || tab == selectedTab) return@setOnItemSelectedListener false
            selectTab(tab, updateNav = false)
            true
        }

        applyTab(selectedTab, restoreNav = true)
        checkModelVersionOnceAWeek()
    }

    /** 每周首开检查一次模型版本；失败不落标记，下次启动重试。 */
    private fun checkModelVersionOnceAWeek() {
        lifecycleScope.launch {
            val checker = ModelVersionChecker.create(applicationContext)
            if (!ModelVersionChecker.shouldCheckLocalModel(checker.localVersion(filesDir))) {
                return@launch
            }
            if (!checker.isDue()) return@launch
            val fetched = withContext(Dispatchers.IO) { checker.fetchRemoteVersion() }
            val remote = fetched.getOrNull() ?: return@launch
            checker.markChecked()
            val local = checker.localVersion(filesDir)
            if (remote == local) return@launch
            if (ModelDownloadManager.get(this@HomeActivity).state.value is ModelDownloadState.Downloading) {
                return@launch
            }
            MaterialAlertDialogBuilder(this@HomeActivity)
                .setTitle(R.string.model_version_dialog_title)
                .setMessage(getString(R.string.model_version_dialog_message, remote, local ?: "—"))
                .setPositiveButton(R.string.model_version_dialog_confirm) { _, _ ->
                    ModelDownloadManager.get(this@HomeActivity).ensureDownloading()
                }
                .setNegativeButton(R.string.model_version_dialog_cancel, null)
                .show()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (selectedTab == HomeTab.ARTICLES) {
            menuInflater.inflate(R.menu.menu_library, menu)
        } else {
            menuInflater.inflate(R.menu.menu_mine, menu)
        }
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.actionRefresh -> {
                if (throttle.tryAcquire("refresh")) {
                    (supportFragmentManager.findFragmentByTag(TAG_LIBRARY) as? LibraryFragment)
                        ?.onRefreshRequested()
                }
                true
            }
            R.id.actionSettings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SELECTED_TAB, selectedTab.name)
    }

    private fun selectTab(tab: HomeTab, updateNav: Boolean) {
        applyTab(tab, restoreNav = updateNav)
    }

    private fun applyTab(tab: HomeTab, restoreNav: Boolean) {
        selectedTab = tab
        val library = supportFragmentManager.findFragmentByTag(TAG_LIBRARY)
        val mine = supportFragmentManager.findFragmentByTag(TAG_MINE)
        if (library != null && mine != null) {
            suppressListener = true
            supportFragmentManager.commit {
                if (tab == HomeTab.ARTICLES) {
                    show(library)
                    hide(mine)
                } else {
                    hide(library)
                    show(mine)
                }
            }
        }
        supportActionBar?.title = getString(
            if (tab == HomeTab.ARTICLES) R.string.tab_articles else R.string.tab_mine,
        )
        invalidateOptionsMenu()
        if (restoreNav) {
            suppressListener = true
            bottomNav.selectedItemId =
                if (tab == HomeTab.ARTICLES) R.id.nav_articles else R.id.nav_mine
        }
        suppressListener = false
    }

    private companion object {
        const val TAG_LIBRARY = "library"
        const val TAG_MINE = "mine"
        const val KEY_SELECTED_TAB = "selected_tab"
    }
}
