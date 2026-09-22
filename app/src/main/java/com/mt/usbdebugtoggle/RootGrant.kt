package com.mt.usbdebugtoggle

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * root が使える端末で、権限付与を端末内で完結させるための処理。
 *
 * 実体は「su に pm grant を渡して実行するだけ」。
 * root が無い端末では何もできないので、その場合は adb での手動付与を案内する。
 */
object RootGrant {

    private const val TAG = "RootGrant"
    private const val SU = "su"
    private const val TIMEOUT_SECONDS = 15L

    /** root が使えるかどうか。su の起動自体が失敗する端末では false。 */
    suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) {
        runSu("id").isSuccess
    }

    /**
     * root 経由で書き込み権限を付与する。
     *
     * 成功したら true。su が無い・許可が下りない・コマンドが失敗した場合は false を返し、
     * 理由はログに残す。呼び出し側は結果をそのまま画面に出すこと。
     */
    suspend fun grantPermission(context: Context): Boolean = withContext(Dispatchers.IO) {
        val command = AdbSettings.grantCommand(context)
        val result = runSu(command)
        result.getOrElse {
            Log.w(TAG, "root経由の権限付与に失敗しました", it)
            false
        }
    }

    /** su でコマンドを1つ実行し、終了コードが 0 なら true を返す。 */
    private fun runSu(command: String): Result<Boolean> =
        try {
            val process = ProcessBuilder(SU, "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                Log.w(TAG, "suの応答がありませんでした: $command")
                Result.success(false)
            } else {
                Result.success(process.exitValue() == 0)
            }
        } catch (e: IOException) {
            // su が存在しない端末はここに来る(=rootなし)。
            Result.failure(e)
        } catch (e: SecurityException) {
            Result.failure(e)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            Result.failure(e)
        }
}
