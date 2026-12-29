package com.kuotix.app.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.net.Uri
import androidx.core.content.FileProvider
import android.provider.Settings
import android.util.Log
import com.kuotix.app.BuildConfig
import com.kuotix.app.core.network.AppVersionDto
import com.kuotix.app.core.network.SupabaseRestApi
import com.kuotix.app.core.network.apiErrorMessage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val info: AppVersionDto, val mandatory: Boolean) : UpdateUiState
    data class Downloading(val progress: Int) : UpdateUiState
    data class InstallPermissionNeeded(val mandatory: Boolean) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

@Singleton
class UpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: SupabaseRestApi,
    private val store: UpdateStore
) {
    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state

    private var pendingFile: File? = null
    private var pendingMandatory: Boolean = false

    private val installedCode: Int
        get() = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()

    suspend fun checkIfNeeded(force: Boolean = false) {
        if (!BuildConfig.ENABLE_SELF_UPDATE) return
        val now = System.currentTimeMillis()
        if (!force && !UpdateRules.shouldCheck(now, store.lastCheckAt(), store.snoozeUntil())) return

        store.setLastCheckAt(now)
        _state.value = UpdateUiState.Checking

        try {
            val response = api.getAppConfigs()
            val rows = response.body().orEmpty()
            if (!response.isSuccessful || rows.isEmpty()) {
                _state.value = UpdateUiState.Error(response.apiErrorMessage("No se pudo verificar la versión."))
                return
            }
            val map = rows.associate { it.key to it.value }
            val info = AppVersionDto(
                latestVersionName = map["latest_version_name"] ?: BuildConfig.VERSION_NAME,
                latestVersionCode = map["latest_version_code"]?.toIntOrNull() ?: BuildConfig.VERSION_CODE,
                minVersionCode = map["min_version_code"]?.toIntOrNull() ?: BuildConfig.VERSION_CODE,
                releaseUrl = map["release_url"],
                apkUrl = map["apk_url"],
                apkSha256 = map["apk_sha256"],
                notes = map["release_notes"]
            )

            if (UpdateRules.isUpdateAvailable(info.latestVersionCode, info.minVersionCode, installedCode) &&
                !store.dismissedVersionCode().let { it >= info.latestVersionCode }
            ) {
                _state.value = UpdateUiState.Available(
                    info = info,
                    mandatory = UpdateRules.isMandatory(info.minVersionCode, installedCode)
                )
            } else {
                _state.value = UpdateUiState.Idle
            }
        } catch (_: Exception) {
            _state.value = UpdateUiState.Error("Sin conexión. No se pudo verificar la versión.")
        }
    }

    suspend fun snooze() {
        store.setSnoozeUntil(System.currentTimeMillis() + UpdateRules.SNOOZE_MS)
        _state.value = UpdateUiState.Idle
    }

    suspend fun dismiss() {
        val available = _state.value as? UpdateUiState.Available
        if (available != null) store.setDismissedVersionCode(available.info.latestVersionCode)
        store.setExpanded(false)
        _state.value = UpdateUiState.Idle
    }

    suspend fun isDismissed(versionCode: Int): Boolean = store.dismissedVersionCode() >= versionCode
    suspend fun reopen() {
        store.setDismissedVersionCode(0)
        checkIfNeeded(force = true)
    }

    suspend fun setExpanded(expanded: Boolean) = store.setExpanded(expanded)
    suspend fun expanded(): Boolean = store.isExpanded()

    suspend fun retryCheck() {
        checkIfNeeded(force = true)
    }

    suspend fun downloadAndInstall() {
        val available = _state.value as? UpdateUiState.Available ?: return
        val url = available.info.apkUrl
        val expectedSha = available.info.apkSha256

        if (url.isNullOrBlank() || expectedSha.isNullOrBlank()) {
            _state.value = UpdateUiState.Error("La release no incluye un APK o su SHA-256.")
            return
        }

        pendingMandatory = available.mandatory
        _state.value = UpdateUiState.Downloading(0)
        val file = File(context.cacheDir, "kuotix-update.apk")
        if (file.exists()) file.delete()

        try {
            val response = api.downloadApk(url)
            val body = response.body()
            if (!response.isSuccessful || body == null) {
                _state.value = UpdateUiState.Error(response.apiErrorMessage("No se pudo descargar el APK."))
                return
            }

            val total = body.contentLength().coerceAtLeast(0L)
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastProgress = -1

            body.byteStream().use { input ->
                FileOutputStream(file).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            val progress = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (progress != lastProgress) {
                                lastProgress = progress
                                _state.value = UpdateUiState.Downloading(progress)
                            }
                        }
                    }
                    output.flush()
                }
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(expectedSha.trim(), ignoreCase = true)) {
                file.delete()
                _state.value = UpdateUiState.Error("La verificación SHA-256 falló. No se instaló el APK.")
                return
            }

            pendingFile = file
            if (!canInstallPackages()) {
                _state.value = UpdateUiState.InstallPermissionNeeded(pendingMandatory)
                return
            }
            install(file)
        } catch (e: SecurityException) {
            Log.e("UpdateManager", "Security error downloading update", e)
            _state.value = UpdateUiState.Error("No se pudo verificar el APK descargado.")
        } catch (e: Exception) {
            Log.e("UpdateManager", "Error downloading update", e)
            _state.value = UpdateUiState.Error("Error al descargar o instalar la actualización.")
        }
    }

    fun onInstallResult(status: Int, message: String?) {
        if (status == PackageInstaller.STATUS_SUCCESS) {
            pendingFile?.delete()
            pendingFile = null
            _state.value = UpdateUiState.Idle
        } else {
            Log.e("UpdateManager", "PackageInstaller status=$status message=$message")
            val file = pendingFile
            if (file != null && file.exists()) {
                try {
                    launchSystemInstaller(file)
                } catch (e: Exception) {
                    Log.e("UpdateManager", "Fallback installer failed", e)
                    _state.value = UpdateUiState.Error("No se pudo instalar la actualización (código $status).")
                }
            } else {
                _state.value = UpdateUiState.Error("No se pudo instalar la actualización (código $status).")
            }
        }
    }

    private fun launchSystemInstaller(file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            _state.value = UpdateUiState.Idle
        } catch (e: Exception) {
            Log.e("UpdateManager", "No se pudo abrir el instalador del sistema", e)
            _state.value = UpdateUiState.Error("No se pudo iniciar la instalación del APK.")
        }
    }

    fun installPermissionIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    suspend fun resumePendingInstall() {
        if (!BuildConfig.ENABLE_SELF_UPDATE) return
        val file = pendingFile ?: return
        if (!file.exists()) {
            pendingFile = null
            _state.value = UpdateUiState.Idle
            return
        }
        if (canInstallPackages()) {
            install(file)
        } else {
            _state.value = UpdateUiState.InstallPermissionNeeded(pendingMandatory)
        }
    }

    private fun canInstallPackages(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    private fun install(file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setSize(file.length())
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        var committed = false

        try {
            val output = session.openWrite("base.apk", 0, file.length())
            file.inputStream().use { it.copyTo(output) }
            session.fsync(output)
            output.close()

            val intent = Intent("${context.packageName}.INSTALL_COMPLETE").setPackage(context.packageName)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, flags)
            session.commit(pendingIntent.intentSender)
            committed = true
            _state.value = UpdateUiState.Idle
        } catch (e: Exception) {
            Log.e("UpdateManager", "No se pudo iniciar la instalación del APK", e)
            launchSystemInstaller(file)
        } finally {
            if (!committed) runCatching { session.abandon() }
            runCatching { session.close() }
        }
    }
}
