package com.mykaraoke.app.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

data class EarphoneStatus(
    val isConnected: Boolean,
    val deviceLabel: String?
)

object AudioRoutingHelper {

    fun checkEarphonesConnected(context: Context): EarphoneStatus {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return EarphoneStatus(false, null)

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        for (device in outputs) {
            if (isHeadphoneOrEarphoneType(device.type)) {
                val label = device.productName?.toString()?.takeIf { it.isNotBlank() }
                return EarphoneStatus(isConnected = true, deviceLabel = label)
            }
        }
        return EarphoneStatus(isConnected = false, deviceLabel = null)
    }

    private fun isHeadphoneOrEarphoneType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            type == AudioDeviceInfo.TYPE_HEARING_AID
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        ) {
            return type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }
        return false
    }
}
