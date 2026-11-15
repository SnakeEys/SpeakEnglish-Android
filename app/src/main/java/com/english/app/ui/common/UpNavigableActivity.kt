package com.english.app.ui.common

import android.os.Bundle
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity

/**
 * 二级/三级页面基类：ActionBar 显示返回箭头，点击后与系统返回一致（出栈）。
 * 返回目标由返回栈决定：跟读页可从跟读列表或内容库进入，故不声明 parentActivityName。
 */
abstract class UpNavigableActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
