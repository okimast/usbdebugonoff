package com.mt.usbdebugtoggle

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * USBデバッグの状態を読み書きするための処理をまとめたもの。
 *
 * 読み取りは誰でもできるが、書き込みには WRITE_SECURE_SETTINGS が必要で、
 * この権限は adb もしくは root からしか付与できない。
 */
object AdbSettings {

    private const val TAG = "AdbSettings"

    /** USBデバッグの状態を保持している設定項目の名前。 */
    const val SETTING_KEY = Settings.Global.ADB_ENABLED

    /** 書き込み権限の名前。付与コマンドの表示にも使う。 */
    const val PERMISSION = Manifest.permission.WRITE_SECURE_SETTINGS

    private const val VALUE_ON = 1
    private const val VALUE_OFF = 0

    /** 現在USBデバッグが有効かどうか。読み取りに権限は要らない。 */
    fun isEnabled(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, SETTING_KEY, VALUE_OFF) == VALUE_ON

    /** 書き込み権限が付与済みかどうか。 */
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /**
     * USBデバッグの状態を書き換える。
     *
     * 権限が無い場合や、メーカー独自の制限で書き込みが拒否された場合は false を返す。
     * 呼び出し側で必ず結果を確認し、失敗をユーザーに伝えること。
     */
    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        val value = if (enabled) VALUE_ON else VALUE_OFF
        return try {
            Settings.Global.putInt(context.contentResolver, SETTING_KEY, value)
        } catch (e: SecurityException) {
            Log.w(TAG, "USBデバッグの書き込みが拒否されました", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "USBデバッグの設定項目を書き換えられませんでした", e)
            false
        }
    }

    /** 現在の状態を反転させる。成功したら反転後の状態、失敗したら null を返す。 */
    fun toggle(context: Context): Boolean? {
        val next = !isEnabled(context)
        return if (setEnabled(context, next)) next else null
    }

    /** 権限付与に使う adb コマンド。案内画面とroot付与の両方で使う。 */
    fun grantCommand(context: Context): String =
        "pm grant ${context.packageName} $PERMISSION"
}
