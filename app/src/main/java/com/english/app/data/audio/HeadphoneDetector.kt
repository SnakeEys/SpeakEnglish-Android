package com.english.app.data.audio

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper

/** 耳机输出检测、录音输入源选择与耳机断连监听。 */
class HeadphoneDetector(private val audioManager: AudioManager) {

    /** 任意输出设备类型属于耳机集合（有线/蓝牙 A2DP 与 SCO/USB/BLE）。 */
    fun hasHeadphoneOutput(): Boolean = try {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { isHeadphoneType(it.type) }
    } catch (_: Throwable) {
        false
    }

    /** 录音输入源：设备支持 UNPROCESSED 时优先，否则 MIC。 */
    fun preferredRecordSource(): Int = try {
        if (audioManager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true") {
            MediaRecorder.AudioSource.UNPROCESSED
        } else {
            MediaRecorder.AudioSource.MIC
        }
    } catch (_: Throwable) {
        MediaRecorder.AudioSource.MIC
    }

    /** 注册耳机断连监听：耳机输出全部消失时回调（主线程）；返回注销函数。 */
    fun registerHeadphoneLoss(callback: () -> Unit): () -> Unit {
        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
                if (removedDevices.any { isHeadphoneType(it.type) } && !hasHeadphoneOutput()) {
                    callback()
                }
            }
        }
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        return { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
    }

    companion object {
        /** 探针 `isHeadphoneType` 的类型集合（含 BLE 音箱，风险表已登记）。 */
        fun isHeadphoneType(type: Int): Boolean = when (type) {
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            -> true
            else -> false
        }
    }
}
