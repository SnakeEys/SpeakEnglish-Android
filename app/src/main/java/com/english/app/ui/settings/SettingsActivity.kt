package com.english.app.ui.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.english.app.R
import com.english.app.data.backup.BackupImportOptions
import com.english.app.data.backup.BackupImportResult
import com.english.app.data.backup.BackupProblem
import com.english.app.data.backup.BackupProtocol
import com.english.app.data.backup.BackupRejectedException
import com.english.app.data.backup.BackupRepository
import com.english.app.data.backup.ImportStrategy
import com.english.app.data.library.LibraryDatabase
import com.english.app.data.pronunciation.ModelDownloadManager
import com.english.app.data.pronunciation.ModelDownloadState
import com.english.app.data.pronunciation.ModelState
import com.english.app.data.pronunciation.PronunciationModels
import com.english.app.data.pronunciation.PronunciationProvider
import com.english.app.data.settings.FollowEntryMode
import com.english.app.data.settings.PronSettings
import com.english.app.ui.common.UpNavigableActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.switchmaterial.SwitchMaterial
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置页：承载评分开关、自动回放开关、评分模型状态、数据导入导出与版本信息；
 * 开关与跟读页共用 [PronSettings]。
 */
class SettingsActivity : UpNavigableActivity() {

    private val backupRepository by lazy {
        BackupRepository(LibraryDatabase(applicationContext))
    }

    private var progressDialog: AlertDialog? = null
    private var progressBar: LinearProgressIndicator? = null
    private var progressText: TextView? = null

    private var appVersionName: String = ""
    private var appVersionCode: Int = 0
    private lateinit var settingsFollowEntryValue: TextView

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument(BackupProtocol.MIME_TYPE)) { uri ->
            if (uri != null) startExport(uri)
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) showImportOptions(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        supportActionBar?.title = getString(R.string.settings_title)

        readAppVersion()
        bindBackupEntry()

        val settings = PronSettings.create(applicationContext)
        val scoringSwitch = findViewById<SwitchMaterial>(R.id.scoringSwitch)
        scoringSwitch.isChecked = settings.scoringEnabled
        scoringSwitch.setOnCheckedChangeListener { _, checked ->
            settings.setScoringEnabled(checked)
            settings.setPromptAnswered()
        }

        val autoReplaySwitch = findViewById<SwitchMaterial>(R.id.autoReplaySwitch)
        autoReplaySwitch.isChecked = settings.autoReplayEnabled
        autoReplaySwitch.setOnCheckedChangeListener { _, checked ->
            settings.setAutoReplayEnabled(checked)
        }

        val autoRecordSwitch = findViewById<SwitchMaterial>(R.id.autoRecordSwitch)
        autoRecordSwitch.isChecked = settings.autoRecordEnabled
        autoRecordSwitch.setOnCheckedChangeListener { _, checked ->
            settings.setAutoRecordEnabled(checked)
        }

        settingsFollowEntryValue = findViewById(R.id.settingsFollowEntryValue)
        renderFollowEntry(settings)
        findViewById<View>(R.id.settingsFollowEntryRow).setOnClickListener {
            showFollowEntryChoice(settings)
        }

        val manager = ModelDownloadManager.get(applicationContext)
        val models = PronunciationProvider.models(applicationContext)
        renderModelStatus(manager, models)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { manager.state.collect { renderModelStatus(manager, models) } }
                launch { models.state.collect { renderModelStatus(manager, models) } }
            }
        }

        findViewById<TextView>(R.id.settingsVersionText).text =
            getString(R.string.settings_version_format, appVersionName)
    }

    override fun onDestroy() {
        dismissProgress()
        super.onDestroy()
    }

    private fun readAppVersion() {
        runCatching {
            val info = packageManager.getPackageInfo(packageName, 0)
            appVersionName = info.versionName.orEmpty()
            appVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                info.versionCode
            }
        }
    }

    private fun renderFollowEntry(settings: PronSettings) {
        settingsFollowEntryValue.text = getString(followEntryLabelRes(settings.followEntryMode))
    }

    private fun followEntryLabelRes(mode: FollowEntryMode): Int = when (mode) {
        FollowEntryMode.ASK -> R.string.settings_follow_entry_ask
        FollowEntryMode.INTENSIVE -> R.string.settings_follow_entry_intensive
        FollowEntryMode.STREAMING -> R.string.settings_follow_entry_streaming
    }

    private fun showFollowEntryChoice(settings: PronSettings) {
        val checked = when (settings.followEntryMode) {
            FollowEntryMode.ASK -> 0
            FollowEntryMode.INTENSIVE -> 1
            FollowEntryMode.STREAMING -> 2
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_follow_entry_choice_title)
            .setSingleChoiceItems(R.array.settings_follow_entry_options, checked) { dialog, which ->
                settings.setFollowEntryMode(indexToFollowEntryMode(which))
                renderFollowEntry(settings)
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun indexToFollowEntryMode(index: Int): FollowEntryMode = when (index) {
        1 -> FollowEntryMode.INTENSIVE
        2 -> FollowEntryMode.STREAMING
        else -> FollowEntryMode.ASK
    }

    private fun bindBackupEntry() {
        findViewById<View>(R.id.settingsBackupAction).setOnClickListener { showBackupChoice() }
    }

    private fun showBackupChoice() {
        val actions = arrayOf(
            getString(R.string.settings_backup_export),
            getString(R.string.settings_backup_import),
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_backup_choice_title)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> startExportPicker()
                    1 -> startImportPicker()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun startExportPicker() {
        val name = BackupProtocol.defaultFileName(System.currentTimeMillis())
        try {
            exportLauncher.launch(name)
        } catch (e: ActivityNotFoundException) {
            showBackupError(e)
        }
    }

    private fun startImportPicker() {
        try {
            importLauncher.launch(
                arrayOf(
                    BackupProtocol.MIME_TYPE,
                    "text/plain",
                    "application/octet-stream",
                ),
            )
        } catch (e: ActivityNotFoundException) {
            showBackupError(e)
        }
    }

    private fun startExport(uri: Uri) {
        showProgressDialog(
            titleRes = R.string.settings_backup_exporting,
            initialText = getString(R.string.settings_backup_preparing),
        )
        lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = contentResolver.openOutputStream(uri)
                        ?: throw IOException(getString(R.string.settings_backup_error_malformed))
                    stream.use { out ->
                        backupRepository.export(
                            out = out,
                            appVersionName = appVersionName,
                            appVersionCode = appVersionCode,
                            exportedAtMs = System.currentTimeMillis(),
                            onProgress = ::publishProgress,
                        )
                    }
                }
            }
            dismissProgress()
            outcome.onFailure { failure ->
                // 半成品不留：导出失败时删除刚写入的目标文档。
                withContext(Dispatchers.IO) {
                    runCatching { contentResolver.delete(uri, null, null) }
                }
                showBackupError(failure)
            }
            outcome.onSuccess { summary ->
                showBackupMessage(
                    getString(
                        R.string.settings_backup_export_done_format,
                        summary.counts.total,
                        summary.counts.progress,
                        summary.counts.scores,
                        summary.counts.completions,
                        summary.counts.events,
                    ),
                )
            }
        }
    }

    private fun showImportOptions(uri: Uri) {
        val content = layoutInflater.inflate(R.layout.dialog_backup_import, null)
        val eventsCheck = content.findViewById<CheckBox>(R.id.backupEventsCheck)
        val strategyGroup = content.findViewById<RadioGroup>(R.id.backupStrategyGroup)
        // 覆盖会清空四张表：切到覆盖时默认勾选事件，避免用户无意识地丢掉练习流水。
        strategyGroup.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId == R.id.backupOverwriteRadio) eventsCheck.isChecked = true
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_backup_import_title)
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.settings_backup_start) { _, _ ->
                val includeEvents = eventsCheck.isChecked
                val overwrite = content.findViewById<RadioButton>(R.id.backupOverwriteRadio).isChecked
                if (overwrite) {
                    confirmOverwrite(uri, includeEvents)
                } else {
                    startImport(uri, BackupImportOptions(ImportStrategy.MERGE, includeEvents))
                }
            }
            .show()
    }

    private fun confirmOverwrite(uri: Uri, includeEvents: Boolean) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_backup_overwrite_confirm_title)
            .setMessage(R.string.settings_backup_overwrite_confirm_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                startImport(uri, BackupImportOptions(ImportStrategy.OVERWRITE, includeEvents))
            }
            .show()
    }

    private fun startImport(uri: Uri, options: BackupImportOptions) {
        showProgressDialog(
            titleRes = R.string.settings_backup_importing,
            initialText = getString(R.string.settings_backup_preparing),
        )
        lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    backupRepository.import(
                        source = {
                            contentResolver.openInputStream(uri)
                                ?: throw IOException(getString(R.string.settings_backup_error_malformed))
                        },
                        options = options,
                        onProgress = ::publishProgress,
                    )
                }
            }
            dismissProgress()
            outcome.onFailure { showBackupError(it) }
            outcome.onSuccess { showImportSummary(it) }
        }
    }

    private fun showImportSummary(result: BackupImportResult) {
        showBackupMessage(
            getString(
                R.string.settings_backup_import_done_format,
                result.written,
                result.skipped + result.unsupported,
                result.conflicts,
                result.orphans,
            ),
        )
    }

    private fun publishProgress(done: Int, total: Int) {
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            val bar = progressBar ?: return@runOnUiThread
            if (total > 0) {
                bar.isIndeterminate = false
                bar.max = total
                bar.setProgressCompat(done, true)
            }
            progressText?.text = getString(R.string.settings_backup_progress_format, done, total)
        }
    }

    private fun showProgressDialog(titleRes: Int, initialText: String) {
        val content = layoutInflater.inflate(R.layout.dialog_backup_progress, null)
        progressBar = content.findViewById(R.id.backupProgressBar)
        progressText = content.findViewById(R.id.backupProgressText)
        progressText?.text = initialText
        progressDialog = MaterialAlertDialogBuilder(this)
            .setTitle(titleRes)
            .setView(content)
            .setCancelable(false)
            .create()
            .also { it.show() }
    }

    private fun dismissProgress() {
        progressDialog?.dismiss()
        progressDialog = null
        progressBar = null
        progressText = null
    }

    private fun showBackupMessage(message: String) {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_backup_title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showBackupError(failure: Throwable) {
        if (isFinishing || isDestroyed) return
        val message = when (failure) {
            is BackupRejectedException -> when (failure.problem) {
                BackupProblem.NOT_BACKUP -> getString(R.string.settings_backup_error_not_backup)
                BackupProblem.VERSION_TOO_NEW -> getString(R.string.settings_backup_error_version)
                BackupProblem.INTEGRITY_MISMATCH -> getString(R.string.settings_backup_error_integrity)
                BackupProblem.COUNT_MISMATCH -> getString(R.string.settings_backup_error_counts)
                BackupProblem.MALFORMED -> getString(R.string.settings_backup_error_malformed)
            }

            else -> getString(
                R.string.settings_backup_error_io_format,
                failure.message ?: failure.javaClass.simpleName,
            )
        }
        showBackupMessage(message)
    }

    private fun renderModelStatus(
        manager: ModelDownloadManager,
        models: PronunciationModels,
    ) {
        val status = findViewById<TextView>(R.id.settingsModelStatus)
        val retry = findViewById<MaterialButton>(R.id.settingsModelRetry)
        retry.visibility = View.GONE
        status.text = when (val download = manager.state.value) {
            is ModelDownloadState.Downloading ->
                getString(R.string.settings_model_downloading_format, download.percent)
            ModelDownloadState.Verifying -> getString(R.string.settings_model_verifying)
            ModelDownloadState.Installing -> getString(R.string.settings_model_installing)
            is ModelDownloadState.Completed ->
                getString(R.string.settings_model_ready_format, download.version)
            is ModelDownloadState.Failed -> {
                retry.visibility = View.VISIBLE
                getString(R.string.settings_model_failed_format, download.message)
            }
            ModelDownloadState.Idle -> when (val state = models.state.value) {
                is ModelState.Ready -> getString(R.string.settings_model_ready_format, state.version)
                else -> getString(R.string.settings_model_none)
            }
        }
        retry.setOnClickListener { manager.retry() }
    }
}