package it.cryptocare.ai

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.StatFs
import androidx.annotation.StringRes
import it.cryptocare.R
import java.io.File
import java.util.Locale

enum class RequirementStatus {
    PASS,
    WARNING,
    FAIL
}

data class SystemCapabilities(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val freeStorageMb: Long,
    val cpuCores: Int,
    val supportedAbis: List<String>,
    val is64Bit: Boolean,
    val androidSdkInt: Int,
    val isLowRamDevice: Boolean,
    val isNetworkConnected: Boolean,
    val isUnmeteredNetwork: Boolean
) {
    val primaryAbi: String
        get() = supportedAbis.firstOrNull() ?: "sconosciuta"

    fun localizedPrimaryAbi(context: Context?): String =
        supportedAbis.firstOrNull() ?: context?.getString(R.string.sysreq_unknown_abi) ?: "sconosciuta"
}

data class RequirementCheckItem(
    val titleIt: String,
    val detailIt: String,
    val status: RequirementStatus,
    @StringRes val titleRes: Int = 0,
    @StringRes val detailRes: Int = 0,
    val detailArgs: List<Any> = emptyList()
)

data class ModelCompatibilityReport(
    val spec: LocalModelSpec,
    val capabilities: SystemCapabilities,
    val checks: List<RequirementCheckItem>,
    val canDownload: Boolean,
    val hasWarnings: Boolean,
    val blockingReasonIt: String?
)

object SystemRequirementsChecker {

    fun readDeviceCapabilities(context: Context, storageDir: File): SystemCapabilities {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
        val availableRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val isLowRamDevice = activityManager?.isLowRamDevice ?: false

        val statFs = StatFs(storageDir.absolutePath)
        val freeStorageMb = (statFs.availableBytes / (1024L * 1024L)).coerceAtLeast(0L)

        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val supportedAbis = Build.SUPPORTED_ABIS.toList()
        val is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
        val sdkInt = Build.VERSION.SDK_INT

        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = connectivityManager?.activeNetwork
        val networkCaps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val isConnected = networkCaps != null && (
            networkCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            ) || (
            networkCaps != null && (
                networkCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    networkCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    networkCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                )
            )
        val isUnmetered = networkCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true ||
            networkCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            networkCaps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

        return SystemCapabilities(
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            freeStorageMb = freeStorageMb,
            cpuCores = cpuCores,
            supportedAbis = supportedAbis,
            is64Bit = is64Bit,
            androidSdkInt = sdkInt,
            isLowRamDevice = isLowRamDevice,
            isNetworkConnected = isConnected,
            isUnmeteredNetwork = isUnmetered
        )
    }

    fun evaluateCompatibility(
        spec: LocalModelSpec,
        capabilities: SystemCapabilities,
        context: Context? = null
    ): ModelCompatibilityReport {
        if (spec.isBuiltIn || spec.isCustomImported) {
            val readyTitle = context?.getString(R.string.sysreq_ready_title) ?: "Pronto in locale"
            val readyDetail = context?.getString(R.string.sysreq_ready_detail)
                ?: "Non richiede download né requisiti aggiuntivi."
            return ModelCompatibilityReport(
                spec = spec,
                capabilities = capabilities,
                checks = listOf(
                    RequirementCheckItem(
                        titleIt = readyTitle,
                        detailIt = readyDetail,
                        status = RequirementStatus.PASS,
                        titleRes = R.string.sysreq_ready_title,
                        detailRes = R.string.sysreq_ready_detail
                    )
                ),
                canDownload = true,
                hasWarnings = false,
                blockingReasonIt = null
            )
        }

        val checks = mutableListOf<RequirementCheckItem>()

        // 1. Spazio di archiviazione libero (peso modello + margine sicurezza .part)
        val requiredStorageMb = spec.requiredStorageMb
        val storageStatus = when {
            capabilities.freeStorageMb < requiredStorageMb -> RequirementStatus.FAIL
            capabilities.freeStorageMb < requiredStorageMb + 512L -> RequirementStatus.WARNING
            else -> RequirementStatus.PASS
        }
        val availStorageStr = formatMbAsGb(capabilities.freeStorageMb, context)
        val reqStorageStr = formatMbAsGb(requiredStorageMb, context)
        val storageTitle = context?.getString(R.string.sysreq_storage_title) ?: "Spazio di archiviazione"
        val storageDetail = context?.getString(
            R.string.sysreq_storage_detail,
            availStorageStr,
            reqStorageStr,
            spec.estimatedSizeMb
        ) ?: "Disponibili $availStorageStr • Richiesti min. $reqStorageStr (peso ~${spec.estimatedSizeMb} MB + margine)"
        checks += RequirementCheckItem(
            titleIt = storageTitle,
            detailIt = storageDetail,
            status = storageStatus,
            titleRes = R.string.sysreq_storage_title,
            detailRes = R.string.sysreq_storage_detail,
            detailArgs = listOf(availStorageStr, reqStorageStr, spec.estimatedSizeMb)
        )

        // 2. Memoria RAM totale & dispositivo Low-RAM
        val ramStatus = when {
            capabilities.isLowRamDevice || capabilities.totalRamMb < spec.minTotalRamMb -> RequirementStatus.FAIL
            capabilities.totalRamMb < spec.recommendedRamMb || capabilities.availableRamMb < (spec.estimatedSizeMb * 0.75) -> RequirementStatus.WARNING
            else -> RequirementStatus.PASS
        }
        val lowRamNote = if (capabilities.isLowRamDevice) " [Android Go / Low-RAM]" else ""
        val totalRamStr = formatMbAsGb(capabilities.totalRamMb, context)
        val minRamStr = formatMbAsGb(spec.minTotalRamMb.toLong(), context)
        val recRamStr = formatMbAsGb(spec.recommendedRamMb.toLong(), context)
        val ramTitle = context?.getString(R.string.sysreq_ram_title) ?: "Memoria RAM"
        val ramDetail = context?.getString(
            R.string.sysreq_ram_detail,
            totalRamStr,
            capabilities.availableRamMb,
            lowRamNote,
            minRamStr,
            recRamStr
        ) ?: "Totale $totalRamStr (liberi ${capabilities.availableRamMb} MB)$lowRamNote • Minimo $minRamStr (consigliati $recRamStr)"
        checks += RequirementCheckItem(
            titleIt = ramTitle,
            detailIt = ramDetail,
            status = ramStatus,
            titleRes = R.string.sysreq_ram_title,
            detailRes = R.string.sysreq_ram_detail,
            detailArgs = listOf(totalRamStr, capabilities.availableRamMb, lowRamNote, minRamStr, recRamStr)
        )

        // 3. Architettura CPU 64-bit & Core
        val abiStatus = when {
            spec.requires64BitAbi && !capabilities.is64Bit -> RequirementStatus.FAIL
            capabilities.cpuCores < 4 -> RequirementStatus.WARNING
            else -> RequirementStatus.PASS
        }
        val abiLabel = if (capabilities.is64Bit) {
            context?.getString(R.string.sysreq_cpu_64bit) ?: "64-bit supportato"
        } else {
            context?.getString(R.string.sysreq_cpu_32bit) ?: "solo 32-bit"
        }
        val primaryAbi = capabilities.localizedPrimaryAbi(context)
        val cpuTitle = context?.getString(R.string.sysreq_cpu_title) ?: "Processore & ABI 64-bit"
        val cpuDetail = context?.getString(
            R.string.sysreq_cpu_detail,
            primaryAbi,
            capabilities.cpuCores,
            abiLabel
        ) ?: "$primaryAbi • ${capabilities.cpuCores} core ($abiLabel)"
        checks += RequirementCheckItem(
            titleIt = cpuTitle,
            detailIt = cpuDetail,
            status = abiStatus,
            titleRes = R.string.sysreq_cpu_title,
            detailRes = R.string.sysreq_cpu_detail,
            detailArgs = listOf(primaryAbi, capabilities.cpuCores, abiLabel)
        )

        // 4. Versione Android
        val sdkStatus = if (capabilities.androidSdkInt >= spec.minSdkVersion) {
            RequirementStatus.PASS
        } else {
            RequirementStatus.FAIL
        }
        val osTitle = context?.getString(R.string.sysreq_os_title) ?: "Sistema Operativo Android"
        val osDetail = context?.getString(
            R.string.sysreq_os_detail,
            capabilities.androidSdkInt,
            spec.minSdkVersion
        ) ?: "API ${capabilities.androidSdkInt} • Richiesto API ${spec.minSdkVersion}+"
        checks += RequirementCheckItem(
            titleIt = osTitle,
            detailIt = osDetail,
            status = sdkStatus,
            titleRes = R.string.sysreq_os_title,
            detailRes = R.string.sysreq_os_detail,
            detailArgs = listOf(capabilities.androidSdkInt, spec.minSdkVersion)
        )

        // 5. Connettività per il solo download iniziale
        val netStatus = when {
            !capabilities.isNetworkConnected -> RequirementStatus.FAIL
            !capabilities.isUnmeteredNetwork -> RequirementStatus.WARNING
            else -> RequirementStatus.PASS
        }
        val netDetailRes = when {
            !capabilities.isNetworkConnected -> R.string.sysreq_net_offline
            !capabilities.isUnmeteredNetwork -> R.string.sysreq_net_metered
            else -> R.string.sysreq_net_wifi
        }
        val netText = if (context != null) {
            when {
                !capabilities.isNetworkConnected || !capabilities.isUnmeteredNetwork ->
                    context.getString(netDetailRes, spec.estimatedSizeMb)
                else -> context.getString(netDetailRes)
            }
        } else {
            when {
                !capabilities.isNetworkConnected -> "Dispositivo offline: connettiti a Internet per scaricare i pesi (~${spec.estimatedSizeMb} MB)."
                !capabilities.isUnmeteredNetwork -> "Rete mobile / a consumo rilevata: consigliato Wi-Fi per ~${spec.estimatedSizeMb} MB."
                else -> "Connessione Wi-Fi / non a consumo attiva per il download iniziale."
            }
        }
        val netTitle = context?.getString(R.string.sysreq_net_title) ?: "Rete per il download"
        checks += RequirementCheckItem(
            titleIt = netTitle,
            detailIt = netText,
            status = netStatus,
            titleRes = R.string.sysreq_net_title,
            detailRes = netDetailRes,
            detailArgs = if (!capabilities.isNetworkConnected || !capabilities.isUnmeteredNetwork) {
                listOf(spec.estimatedSizeMb)
            } else {
                emptyList()
            }
        )

        val failedChecks = checks.filter { it.status == RequirementStatus.FAIL }
        val canDownload = failedChecks.isEmpty()
        val hasWarnings = checks.any { it.status == RequirementStatus.WARNING }
        val blockingReason = failedChecks.firstOrNull()?.let {
            "${it.titleIt}: ${it.detailIt}"
        }

        return ModelCompatibilityReport(
            spec = spec,
            capabilities = capabilities,
            checks = checks,
            canDownload = canDownload,
            hasWarnings = hasWarnings,
            blockingReasonIt = blockingReason
        )
    }

    fun formatMbAsGb(mb: Long, context: Context? = null): String {
        return if (mb >= 1024L) {
            val locale = context?.resources?.configuration?.locales?.get(0) ?: Locale.ITALY
            String.format(locale, "%.1f GB", mb / 1024.0)
        } else {
            "$mb MB"
        }
    }
}
