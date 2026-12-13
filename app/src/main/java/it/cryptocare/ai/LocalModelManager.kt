package it.cryptocare.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import it.cryptocare.R
import it.cryptocare.model.BUILTIN_LOCAL_ENGINE_ID
import it.cryptocare.model.ImportedLocalModelMeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

data class LocalModelSpec(
    val id: String,
    val name: String,
    val quantization: String,
    val estimatedSizeMb: Int,
    val license: String,
    val descriptionIt: String,
    val downloadUrl: String?,
    val fileName: String?,
    val minTotalRamMb: Int = 0,
    val recommendedRamMb: Int = 0,
    val requiredStorageMb: Long = 0L,
    val minSdkVersion: Int = 24,
    val requires64BitAbi: Boolean = false,
    val isBuiltIn: Boolean = false,
    val isCustomImported: Boolean = false,
    @StringRes val nameRes: Int? = null,
    @StringRes val quantizationRes: Int? = null,
    @StringRes val licenseRes: Int? = null,
    @StringRes val descriptionRes: Int? = null
)

sealed interface LocalModelInstallStatus {
    data object BuiltInReady : LocalModelInstallStatus
    data object NotDownloaded : LocalModelInstallStatus
    data class Downloading(val progressPercent: Int?, val downloadedMb: Long, val totalMb: Long?) : LocalModelInstallStatus
    data class Installed(val fileSizeBytes: Long, val filePath: String) : LocalModelInstallStatus
    data class Error(val messageIt: String) : LocalModelInstallStatus
}

data class LocalModelItemUi(
    val spec: LocalModelSpec,
    val status: LocalModelInstallStatus,
    val isSelected: Boolean,
    val compatibility: ModelCompatibilityReport? = null
)

object LocalModelCatalog {
    val builtInEngine = LocalModelSpec(
        id = BUILTIN_LOCAL_ENGINE_ID,
        name = "Motore Clinico Offline Integrato",
        quantization = "Deterministico • Zero Download",
        estimatedSizeMb = 0,
        license = "Integrato in CryptoCare",
        descriptionIt = "Motore di sintesi e ricerca strutturata 100% offline già incluso nell'app. Estrae dati dalla cartella cifrata senza alcuna connessione di rete.",
        downloadUrl = null,
        fileName = null,
        isBuiltIn = true,
        nameRes = R.string.model_builtin_name,
        quantizationRes = R.string.model_builtin_quant,
        licenseRes = R.string.model_builtin_license,
        descriptionRes = R.string.model_builtin_desc
    )

    val downloadableModels = listOf(
        LocalModelSpec(
            id = "llama_3_2_1b_q4",
            name = "Llama 3.2 1B Instruct",
            quantization = "GGUF Q4_K_M",
            estimatedSizeMb = 808,
            license = "Llama 3.2 Community License",
            descriptionIt = "Modello compatto a pesi aperti ottimizzato per smartphone con almeno 3-4 GB di RAM e CPU 64-bit.",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            minTotalRamMb = 3072,
            recommendedRamMb = 4096,
            requiredStorageMb = 1050L,
            minSdkVersion = 26,
            requires64BitAbi = true,
            descriptionRes = R.string.model_llama_desc
        ),
        LocalModelSpec(
            id = "qwen_2_5_1_5b_q4",
            name = "Qwen 2.5 1.5B Instruct",
            quantization = "GGUF Q4_K_M",
            estimatedSizeMb = 1120,
            license = "Apache 2.0",
            descriptionIt = "Modello multilingue italiano/inglese ad alta fedeltà per riepiloghi strutturati di referti e terapie in locale.",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            minTotalRamMb = 3800,
            recommendedRamMb = 6144,
            requiredStorageMb = 1400L,
            minSdkVersion = 26,
            requires64BitAbi = true,
            descriptionRes = R.string.model_qwen_desc
        ),
        LocalModelSpec(
            id = "gemma_2_2b_it_q4",
            name = "Gemma 2 2B Instruct",
            quantization = "GGUF Q4_K_M",
            estimatedSizeMb = 1650,
            license = "Gemma Terms of Use",
            descriptionIt = "Modello avanzato 2B quantizzato a 4 bit per dispositivi con almeno 5-6 GB di RAM e ampio spazio libero.",
            downloadUrl = "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf",
            fileName = "gemma-2-2b-it-Q4_K_M.gguf",
            minTotalRamMb = 5200,
            recommendedRamMb = 8192,
            requiredStorageMb = 2000L,
            minSdkVersion = 26,
            requires64BitAbi = true,
            descriptionRes = R.string.model_gemma_desc
        )
    )

    val allCatalogSpecs: List<LocalModelSpec> = listOf(builtInEngine) + downloadableModels

    fun findCatalogSpec(id: String): LocalModelSpec? = allCatalogSpecs.firstOrNull { it.id == id }
}

class LocalModelManager(private val filesDir: File) {

    private val modelsDir: File = File(filesDir, "local_models").apply { mkdirs() }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _downloadProgress = MutableStateFlow<Map<String, LocalModelInstallStatus>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, LocalModelInstallStatus>> = _downloadProgress.asStateFlow()

    private val activeJobs = mutableMapOf<String, Job>()

    fun buildModelItems(
        selectedModelId: String,
        importedModels: List<ImportedLocalModelMeta>,
        capabilities: SystemCapabilities? = null,
        context: Context? = null
    ): List<LocalModelItemUi> {
        val progressMap = _downloadProgress.value
        val catalogItems = LocalModelCatalog.allCatalogSpecs.map { rawSpec ->
            val spec = if (context != null) {
                rawSpec.copy(
                    name = rawSpec.nameRes?.let { context.getString(it) } ?: rawSpec.name,
                    quantization = rawSpec.quantizationRes?.let { context.getString(it) } ?: rawSpec.quantization,
                    license = rawSpec.licenseRes?.let { context.getString(it) } ?: rawSpec.license,
                    descriptionIt = rawSpec.descriptionRes?.let { context.getString(it) } ?: rawSpec.descriptionIt
                )
            } else rawSpec
            val status = when {
                spec.isBuiltIn -> LocalModelInstallStatus.BuiltInReady
                progressMap[spec.id] is LocalModelInstallStatus.Downloading -> progressMap[spec.id]!!
                else -> {
                    val f = spec.fileName?.let { File(modelsDir, it) }
                    if (f != null && f.exists() && f.length() > 0L) {
                        LocalModelInstallStatus.Installed(f.length(), f.absolutePath)
                    } else {
                        progressMap[spec.id] as? LocalModelInstallStatus.Error
                            ?: LocalModelInstallStatus.NotDownloaded
                    }
                }
            }
            val compatibility = capabilities?.let { caps ->
                SystemRequirementsChecker.evaluateCompatibility(spec, caps, context)
            }
            LocalModelItemUi(
                spec = spec,
                status = status,
                isSelected = spec.id == selectedModelId,
                compatibility = compatibility
            )
        }

        val customItems = importedModels.mapNotNull { meta ->
            val f = File(modelsDir, meta.fileName)
            if (!f.exists() || f.length() <= 0L) return@mapNotNull null
            val spec = LocalModelSpec(
                id = meta.id,
                name = meta.displayName,
                quantization = context?.getString(R.string.model_custom_quant) ?: "File locale importato",
                estimatedSizeMb = (f.length() / (1024L * 1024L)).toInt().coerceAtLeast(1),
                license = context?.getString(R.string.model_custom_license) ?: "Importato dall'utente",
                descriptionIt = context?.getString(R.string.model_custom_desc, meta.fileName)
                    ?: "Modello offline importato manualmente dalla memoria del dispositivo (${meta.fileName}).",
                downloadUrl = null,
                fileName = meta.fileName,
                isBuiltIn = false,
                isCustomImported = true
            )
            LocalModelItemUi(
                spec = spec,
                status = LocalModelInstallStatus.Installed(f.length(), f.absolutePath),
                isSelected = meta.id == selectedModelId,
                compatibility = capabilities?.let { caps ->
                    SystemRequirementsChecker.evaluateCompatibility(spec, caps, context)
                }
            )
        }

        return catalogItems + customItems
    }

    fun isModelAvailableOffline(modelId: String, importedModels: List<ImportedLocalModelMeta>): Boolean {
        if (modelId == BUILTIN_LOCAL_ENGINE_ID) return true
        val catalogSpec = LocalModelCatalog.findCatalogSpec(modelId)
        if (catalogSpec?.fileName != null) {
            val f = File(modelsDir, catalogSpec.fileName)
            return f.exists() && f.length() > 0L
        }
        val imported = importedModels.firstOrNull { it.id == modelId } ?: return false
        val f = File(modelsDir, imported.fileName)
        return f.exists() && f.length() > 0L
    }

    fun resolveDisplayName(
        modelId: String,
        importedModels: List<ImportedLocalModelMeta>,
        context: Context? = null
    ): String {
        LocalModelCatalog.findCatalogSpec(modelId)?.let { spec ->
            val name = spec.nameRes?.let { res -> context?.getString(res) } ?: spec.name
            val quant = spec.quantizationRes?.let { res -> context?.getString(res) } ?: spec.quantization
            return "$name ($quant)"
        }
        importedModels.firstOrNull { it.id == modelId }?.let {
            return context?.getString(R.string.model_custom_label, it.displayName) ?: "${it.displayName} (Locale)"
        }
        return context?.getString(R.string.model_builtin_name) ?: LocalModelCatalog.builtInEngine.name
    }

    fun registerJob(modelId: String, job: Job) {
        activeJobs[modelId]?.cancel()
        activeJobs[modelId] = job
    }

    fun cancelDownload(modelId: String) {
        activeJobs[modelId]?.cancel()
        activeJobs.remove(modelId)
        val spec = LocalModelCatalog.findCatalogSpec(modelId)
        if (spec?.fileName != null) {
            File(modelsDir, "${spec.fileName}.part").delete()
        }
        _downloadProgress.value = _downloadProgress.value - modelId
    }

    suspend fun downloadCatalogModel(
        spec: LocalModelSpec,
        capabilities: SystemCapabilities? = null,
        context: Context? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        if (capabilities != null) {
            val report = SystemRequirementsChecker.evaluateCompatibility(spec, capabilities, context)
            if (!report.canDownload) {
                val reason = report.blockingReasonIt ?: context?.getString(R.string.model_err_incompatible) ?: "dispositivo non compatibile"
                val msg = context?.getString(R.string.model_err_requirements, reason)
                    ?: "Requisiti di sistema non soddisfatti — $reason"
                _downloadProgress.value = _downloadProgress.value + (spec.id to LocalModelInstallStatus.Error(msg))
                return@withContext Result.failure(IllegalStateException(msg))
            }
        }

        val url = spec.downloadUrl ?: return@withContext Result.failure(
            IllegalArgumentException(context?.getString(R.string.model_err_no_url) ?: "Modello privo di URL di scaricamento.")
        )
        val fileName = spec.fileName ?: return@withContext Result.failure(
            IllegalArgumentException(context?.getString(R.string.model_err_invalid_name) ?: "Nome file non valido.")
        )
        modelsDir.mkdirs()

        val targetFile = File(modelsDir, fileName)
        val partFile = File(modelsDir, "$fileName.part")

        _downloadProgress.value = _downloadProgress.value + (
            spec.id to LocalModelInstallStatus.Downloading(
                progressPercent = 0,
                downloadedMb = 0L,
                totalMb = spec.estimatedSizeMb.toLong()
            )
        )

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "CryptoCare-Android-OfflineVault/1.0")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val msg = context?.getString(R.string.model_err_http, response.code)
                        ?: "Download non riuscito (HTTP ${response.code}). Verifica la connessione o importa un file locale .gguf/.task."
                    _downloadProgress.value = _downloadProgress.value + (spec.id to LocalModelInstallStatus.Error(msg))
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val body = response.body ?: run {
                    val msg = context?.getString(R.string.model_err_empty_body) ?: "Risposta vuota dal repository pesi."
                    _downloadProgress.value = _downloadProgress.value + (spec.id to LocalModelInstallStatus.Error(msg))
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val contentLength = body.contentLength().takeIf { it > 0L }
                val totalMb = contentLength?.let { it / (1024L * 1024L) } ?: spec.estimatedSizeMb.toLong()
                var downloadedBytes = 0L
                var lastUiUpdateMs = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            val nowMs = System.currentTimeMillis()
                            if (nowMs - lastUiUpdateMs >= 250L) {
                                lastUiUpdateMs = nowMs
                                val pct = contentLength?.let { ((downloadedBytes * 100L) / it).toInt().coerceIn(0, 100) }
                                _downloadProgress.value = _downloadProgress.value + (
                                    spec.id to LocalModelInstallStatus.Downloading(
                                        progressPercent = pct,
                                        downloadedMb = downloadedBytes / (1024L * 1024L),
                                        totalMb = totalMb
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                _downloadProgress.value = _downloadProgress.value - spec.id
                Result.success(targetFile)
            }
        } catch (ce: CancellationException) {
            partFile.delete()
            _downloadProgress.value = _downloadProgress.value - spec.id
            throw ce
        } catch (e: Exception) {
            partFile.delete()
            val msg = context?.getString(R.string.model_err_offline, e.javaClass.simpleName)
                ?: "Dispositivo offline o download interrotto (${e.javaClass.simpleName}). Puoi continuare col Motore Offline Integrato o importare un file locale."
            _downloadProgress.value = _downloadProgress.value + (spec.id to LocalModelInstallStatus.Error(msg))
            Result.failure(e)
        }
    }

    suspend fun importLocalModelFromUri(context: Context, uri: Uri): Result<ImportedLocalModelMeta> = withContext(Dispatchers.IO) {
        try {
            modelsDir.mkdirs()
            val rawName = queryDisplayName(context, uri) ?: "modello_locale.gguf"
            val lower = rawName.lowercase()
            val allowedExt = lower.endsWith(".gguf") || lower.endsWith(".task") || lower.endsWith(".bin") || lower.endsWith(".tflite")
            if (!allowedExt) {
                return@withContext Result.failure(
                    IllegalArgumentException(context.getString(R.string.model_err_unsupported_ext))
                )
            }

            val id = "custom_${UUID.randomUUID().toString().take(8)}"
            val safeFileName = "${id}_${rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
            val destFile = File(modelsDir, safeFileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException(context.getString(R.string.model_err_cannot_open)))

            if (destFile.length() <= 0L) {
                destFile.delete()
                return@withContext Result.failure(IllegalStateException(context.getString(R.string.model_err_empty_file)))
            }

            val displayName = rawName.substringBeforeLast('.')
            Result.success(
                ImportedLocalModelMeta(
                    id = id,
                    displayName = displayName,
                    fileName = safeFileName,
                    sizeBytes = destFile.length()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteModelFiles(modelId: String, importedModels: List<ImportedLocalModelMeta>): Boolean {
        cancelDownload(modelId)
        val catalogSpec = LocalModelCatalog.findCatalogSpec(modelId)
        if (catalogSpec?.fileName != null) {
            val f = File(modelsDir, catalogSpec.fileName)
            val deleted = !f.exists() || f.delete()
            _downloadProgress.value = _downloadProgress.value - modelId
            return deleted
        }
        val custom = importedModels.firstOrNull { it.id == modelId } ?: return false
        val f = File(modelsDir, custom.fileName)
        return !f.exists() || f.delete()
    }

    fun wipeAllModels() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        _downloadProgress.value = emptyMap()
        modelsDir.deleteRecursively()
        modelsDir.mkdirs()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
