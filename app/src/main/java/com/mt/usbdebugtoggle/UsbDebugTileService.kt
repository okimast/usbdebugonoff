package com.mt.usbdebugtoggle

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast

/**
 * 通知シェードのクイック設定タイル。
 *
 * シェードを開いている間だけ生きて、閉じると解放される。常駐しない。
 */
class UsbDebugTileService : TileService() {

    /** シェードが開かれた。今の状態をタイルに反映する。 */
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()

        if (!AdbSettings.hasPermission(this)) {
            openSetupScreen()
            return
        }

        if (AdbSettings.toggle(this) == null) {
            Toast.makeText(this, R.string.toggle_failed, Toast.LENGTH_SHORT).show()
        }
        refreshTile()
        UsbDebugWidget.updateAll(this)
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val enabled = AdbSettings.isEnabled(this)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.icon = Icon.createWithResource(
            this,
            if (enabled) R.drawable.ic_usb_on else R.drawable.ic_usb_off,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(if (enabled) R.string.state_on else R.string.state_off)
        }
        tile.updateTile()
    }

    /** 権限が無い時は切り替えを試みず、手順を案内する画面を開く。 */
    private fun openSetupScreen() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_CODE_SETUP,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private companion object {
        const val REQUEST_CODE_SETUP = 2
    }
}
