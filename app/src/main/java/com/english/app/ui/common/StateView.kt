package com.english.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.english.app.R

/**
 * 全局统一的加载/空态/错误态展示组件。
 *
 * 覆盖在页面内容之上，默认 [View.GONE]；三种状态互斥显示，[hide] 后恢复页面内容。
 */
class StateView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val progress: ProgressBar
    private val messageView: TextView
    private val actionButton: Button

    init {
        View.inflate(context, R.layout.view_state, this)
        progress = findViewById(R.id.stateProgress)
        messageView = findViewById(R.id.stateMessage)
        actionButton = findViewById(R.id.stateAction)
        // 状态层显示时拦截点击，避免触达下层内容。
        isClickable = true
        visibility = View.GONE
    }

    fun showLoading() {
        visibility = View.VISIBLE
        progress.visibility = View.VISIBLE
        messageView.setText(R.string.state_loading)
        actionButton.visibility = View.GONE
        actionButton.setOnClickListener(null)
    }

    fun showEmpty(message: CharSequence) {
        visibility = View.VISIBLE
        progress.visibility = View.GONE
        messageView.text = message
        actionButton.visibility = View.GONE
        actionButton.setOnClickListener(null)
    }

    fun showError(message: CharSequence, onRetry: () -> Unit) {
        showError(message, context.getString(R.string.state_retry), onRetry)
    }

    fun showError(message: CharSequence, actionLabel: CharSequence, onAction: () -> Unit) {
        visibility = View.VISIBLE
        progress.visibility = View.GONE
        messageView.text = message
        actionButton.text = actionLabel
        actionButton.visibility = View.VISIBLE
        actionButton.setOnClickListener { onAction() }
    }

    fun hide() {
        visibility = View.GONE
    }
}
