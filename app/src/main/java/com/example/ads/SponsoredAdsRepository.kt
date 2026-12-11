package com.example.ads

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.media.VideoMediaRepository
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.concurrent.TimeUnit

class SponsoredAdsRepository(
    private val context: Context?,
    private val endpointResolver: (String) -> String = { path -> VideoMediaRepository.resolveHttpEndpoint(path) }
) {
    companion object {
        private const val PREFS_NAME = "akash_sponsored_ads_prefs"
        private const val KEY_OWNER_TOKEN = "owner_ads_bearer_token"
        private const val KEY_OWNER_EXP = "owner_ads_token_exp"
        private const val KEY_WALLET_PREFIX = "ad_wallet_cache_"
        private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L
        private val IMAGE_MIME_ALLOWED = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
        private val IMAGE_EXT_ALLOWED = setOf("jpg", "jpeg", "png", "webp")
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val prefs by lazy {
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private var ownerBearerToken: String? = prefs?.getString(KEY_OWNER_TOKEN, null)
    private var ownerTokenExpiryMs: Long = prefs?.getLong(KEY_OWNER_EXP, 0L) ?: 0L

    private val _ownerAuthState = MutableStateFlow(
        OwnerBackendAuthState(
            isAuthenticated = !ownerBearerToken.isNullOrBlank() && ownerTokenExpiryMs > System.currentTimeMillis(),
            tokenExpiresAtMs = ownerTokenExpiryMs
        )
    )
    val ownerAuthState: StateFlow<OwnerBackendAuthState> = _ownerAuthState.asStateFlow()

    private val _adminCampaigns = MutableStateFlow<List<SponsoredAdCampaign>>(emptyList())
    val adminCampaigns: StateFlow<List<SponsoredAdCampaign>> = _adminCampaigns.asStateFlow()

    private val _isLoadingCampaigns = MutableStateFlow(false)
    val isLoadingCampaigns: StateFlow<Boolean> = _isLoadingCampaigns.asStateFlow()

    private val _analyticsReport = MutableStateFlow<AdAnalyticsReport?>(null)
    val analyticsReport: StateFlow<AdAnalyticsReport?> = _analyticsReport.asStateFlow()

    private val _isLoadingAnalytics = MutableStateFlow(false)
    val isLoadingAnalytics: StateFlow<Boolean> = _isLoadingAnalytics.asStateFlow()

    private val _eligibleAdResult = MutableStateFlow(EligibleAdResult())
    val eligibleAdResult: StateFlow<EligibleAdResult> = _eligibleAdResult.asStateFlow()

    private val _isLoadingEligibleAd = MutableStateFlow(false)
    val isLoadingEligibleAd: StateFlow<Boolean> = _isLoadingEligibleAd.asStateFlow()

    private val _adWallet = MutableStateFlow(AdRewardWallet())
    val adWallet: StateFlow<AdRewardWallet> = _adWallet.asStateFlow()

    private val _adTransactions = MutableStateFlow<List<AdRewardTransaction>>(emptyList())
    val adTransactions: StateFlow<List<AdRewardTransaction>> = _adTransactions.asStateFlow()

    private val _assetUploadState = MutableStateFlow<AdAssetUploadState>(AdAssetUploadState.Idle)
    val assetUploadState: StateFlow<AdAssetUploadState> = _assetUploadState.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun clearError() {
        _lastError.value = null
    }

    fun clearUploadState() {
        _assetUploadState.value = AdAssetUploadState.Idle
    }

    fun getOwnerAuthToken(): String? {
        return ownerBearerToken?.takeIf { it.isNotBlank() && ownerTokenExpiryMs > System.currentTimeMillis() }
    }

    fun resolveFullMediaUrl(pathOrUrl: String): String {
        val clean = pathOrUrl.trim()
        if (clean.isEmpty()) return ""
        return if (clean.startsWith("http://") || clean.startsWith("https://")) {
            clean
        } else {
            endpointResolver(if (clean.startsWith("/")) clean else "/$clean")
        }
    }

    // ----------------- OWNER AUTH & RBAC -----------------

    suspend fun refreshOwnerAuthStatus(): Result<OwnerBackendAuthState> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(endpointResolver("/api/owner/auth/status"))
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful) {
                    val msg = json.optString("message", "Unable to reach backend Owner authentication service.")
                    _ownerAuthState.value = _ownerAuthState.value.copy(
                        backendReachable = true,
                        errorMessage = msg
                    )
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val validToken = !ownerBearerToken.isNullOrBlank() && ownerTokenExpiryMs > System.currentTimeMillis()
                val updated = _ownerAuthState.value.copy(
                    ownerUserId = json.optString("ownerUserId", "user_akash_dev"),
                    isConfigured = json.optBoolean("isConfigured", false),
                    requiresSetup = json.optBoolean("requiresSetup", true),
                    hasRecoverySecret = json.optBoolean("hasRecoverySecret", false),
                    hasEnvAdminSecret = json.optBoolean("hasEnvAdminSecret", false),
                    backendReachable = true,
                    isAuthenticated = validToken,
                    tokenExpiresAtMs = ownerTokenExpiryMs,
                    errorMessage = null
                )
                _ownerAuthState.value = updated
                Result.success(updated)
            }
        } catch (e: Exception) {
            val msg = "Backend unreachable for Owner verification: ${e.message ?: "Network error"}"
            _ownerAuthState.value = _ownerAuthState.value.copy(
                backendReachable = false,
                errorMessage = msg
            )
            Result.failure(e)
        }
    }

    suspend fun setupOwnerPasskey(
        userId: String,
        passkey: String,
        confirmPasskey: String? = null
    ): Result<OwnerBackendAuthState> = withContext(Dispatchers.IO) {
        _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = true, errorMessage = null)
        try {
            val body = JSONObject().apply {
                put("userId", userId)
                put("passkey", passkey)
                if (confirmPasskey != null) {
                    put("confirmPasskey", confirmPasskey)
                }
            }
            val req = Request.Builder()
                .url(endpointResolver("/api/owner/auth/setup"))
                .addHeader("X-User-Id", userId)
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful) {
                    val msg = json.optString("message", "Owner setup rejected (${resp.code})")
                    _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = false, backendReachable = true, errorMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val token = json.getString("token")
                val exp = json.getLong("expiresAtMs")
                persistOwnerSession(token, exp)
                val next = _ownerAuthState.value.copy(
                    ownerUserId = userId,
                    isConfigured = true,
                    requiresSetup = false,
                    backendReachable = true,
                    isAuthenticated = true,
                    tokenExpiresAtMs = exp,
                    isLoading = false,
                    errorMessage = null
                )
                _ownerAuthState.value = next
                Result.success(next)
            }
        } catch (e: Exception) {
            val msg = e.message ?: "Owner setup failed"
            _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = false, backendReachable = false, errorMessage = msg)
            Result.failure(e)
        }
    }

    suspend fun loginOwnerPasskey(userId: String, passkey: String): Result<OwnerBackendAuthState> = withContext(Dispatchers.IO) {
        _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = true, errorMessage = null)
        try {
            val body = JSONObject().apply {
                put("userId", userId)
                put("passkey", passkey)
            }
            val req = Request.Builder()
                .url(endpointResolver("/api/owner/auth/login"))
                .addHeader("X-User-Id", userId)
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful) {
                    val msg = json.optString("message", "Owner login rejected (${resp.code})")
                    val requiresSetup = resp.code == 428 || json.optString("code") == "SETUP_REQUIRED"
                    _ownerAuthState.value = _ownerAuthState.value.copy(
                        isLoading = false,
                        isAuthenticated = false,
                        backendReachable = true,
                        requiresSetup = requiresSetup,
                        isConfigured = !requiresSetup,
                        errorMessage = msg
                    )
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val token = json.getString("token")
                val exp = json.getLong("expiresAtMs")
                persistOwnerSession(token, exp)
                val next = _ownerAuthState.value.copy(
                    ownerUserId = userId,
                    isConfigured = true,
                    requiresSetup = false,
                    backendReachable = true,
                    isAuthenticated = true,
                    tokenExpiresAtMs = exp,
                    isLoading = false,
                    errorMessage = null
                )
                _ownerAuthState.value = next
                Result.success(next)
            }
        } catch (e: Exception) {
            val msg = e.message ?: "Owner login failed"
            _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = false, backendReachable = false, errorMessage = msg)
            Result.failure(e)
        }
    }

    suspend fun resetOwnerPasskey(
        userId: String,
        recoverySecret: String
    ): Result<OwnerBackendAuthState> = withContext(Dispatchers.IO) {
        _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = true, errorMessage = null)
        try {
            val body = JSONObject().apply {
                put("userId", userId)
                put("recoverySecret", recoverySecret)
            }
            val builder = Request.Builder()
                .url(endpointResolver("/api/owner/auth/reset"))
                .addHeader("X-User-Id", userId)
            getOwnerAuthToken()?.let { token ->
                builder.addHeader("Authorization", "Bearer $token")
            }
            val req = builder
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful) {
                    val msg = json.optString("message", "Owner password reset rejected (${resp.code})")
                    _ownerAuthState.value = _ownerAuthState.value.copy(
                        isLoading = false,
                        backendReachable = true,
                        errorMessage = msg
                    )
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                ownerBearerToken = null
                ownerTokenExpiryMs = 0L
                prefs?.edit()?.remove(KEY_OWNER_TOKEN)?.remove(KEY_OWNER_EXP)?.commit()
                val next = _ownerAuthState.value.copy(
                    ownerUserId = userId,
                    isConfigured = false,
                    requiresSetup = true,
                    backendReachable = true,
                    isAuthenticated = false,
                    tokenExpiresAtMs = 0L,
                    isLoading = false,
                    errorMessage = null
                )
                _ownerAuthState.value = next
                Result.success(next)
            }
        } catch (e: Exception) {
            val msg = "Backend unreachable for Owner recovery: ${e.message ?: "Network error"}"
            _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = false, backendReachable = false, errorMessage = msg)
            Result.failure(e)
        }
    }

    suspend fun changeOwnerPasskey(
        userId: String,
        currentPasskey: String,
        newPasskey: String,
        confirmPasskey: String
    ): Result<OwnerBackendAuthState> = withContext(Dispatchers.IO) {
        val token = getOwnerAuthToken()
            ?: return@withContext Result.failure(IllegalStateException("Verified Owner session required to change password."))
        _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = true, errorMessage = null)
        try {
            val body = JSONObject().apply {
                put("userId", userId)
                put("currentPasskey", currentPasskey)
                put("newPasskey", newPasskey)
                put("confirmPasskey", confirmPasskey)
            }
            val req = Request.Builder()
                .url(endpointResolver("/api/owner/auth/change-password"))
                .addHeader("Authorization", "Bearer $token")
                .addHeader("X-User-Id", userId)
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful) {
                    val msg = json.optString("message", "Password change rejected (${resp.code})")
                    _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = false, errorMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val newToken = json.getString("token")
                val exp = json.getLong("expiresAtMs")
                persistOwnerSession(newToken, exp)
                val next = _ownerAuthState.value.copy(
                    ownerUserId = userId,
                    isConfigured = true,
                    requiresSetup = false,
                    backendReachable = true,
                    isAuthenticated = true,
                    tokenExpiresAtMs = exp,
                    isLoading = false,
                    errorMessage = null
                )
                _ownerAuthState.value = next
                Result.success(next)
            }
        } catch (e: Exception) {
            val msg = e.message ?: "Owner password change failed"
            _ownerAuthState.value = _ownerAuthState.value.copy(isLoading = false, errorMessage = msg)
            Result.failure(e)
        }
    }

    fun lockOwnerSession() {
        ownerBearerToken = null
        ownerTokenExpiryMs = 0L
        prefs?.edit()?.remove(KEY_OWNER_TOKEN)?.remove(KEY_OWNER_EXP)?.commit()
        _ownerAuthState.value = _ownerAuthState.value.copy(isAuthenticated = false, tokenExpiresAtMs = 0L)
        _adminCampaigns.value = emptyList()
        _analyticsReport.value = null
    }

    private fun persistOwnerSession(token: String, exp: Long) {
        ownerBearerToken = token
        ownerTokenExpiryMs = exp
        prefs?.edit()?.putString(KEY_OWNER_TOKEN, token)?.putLong(KEY_OWNER_EXP, exp)?.commit()
    }

    // ----------------- MEDIA UPLOAD (AD VIDEO, THUMBNAIL, LOGO) -----------------

    suspend fun uploadAdAssetFromUri(
        kind: String, // "ad_video", "ad_thumbnail", "ad_logo"
        uri: Uri,
        userId: String
    ): Result<AdAssetUploadState.Success> = withContext(Dispatchers.IO) {
        val ctx = context ?: return@withContext Result.failure(IllegalStateException("Context unavailable"))
        val resolver = ctx.contentResolver
        var fileName = if (kind == "ad_video") "ad_video.mp4" else "ad_image.jpg"
        var sizeBytes = 0L
        val mimeType = resolver.getType(uri) ?: if (kind == "ad_video") "video/mp4" else "image/jpeg"

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nIdx >= 0) fileName = cursor.getString(nIdx) ?: fileName
                if (sIdx >= 0) sizeBytes = cursor.getLong(sIdx)
            }
        }

        var durationSec = 0
        if (kind == "ad_video") {
            val check = VideoMediaRepository.validateVideoSpec(fileName, mimeType, sizeBytes)
            if (!check.isValid) {
                val msg = check.errorMessage ?: "Invalid ad video format"
                _assetUploadState.value = AdAssetUploadState.Error(kind, msg)
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(ctx, uri)
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                durationSec = (durMs / 1000L).toInt().coerceAtLeast(3)
            } catch (_: Exception) {
                durationSec = 15
            } finally {
                try { retriever.release() } catch (_: Exception) {}
            }
        } else {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            val mimeValid = IMAGE_MIME_ALLOWED.contains(mimeType.lowercase()) || IMAGE_EXT_ALLOWED.contains(ext)
            if (!mimeValid) {
                val msg = "Image must be JPG, PNG, or WebP."
                _assetUploadState.value = AdAssetUploadState.Error(kind, msg)
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            if (sizeBytes > MAX_IMAGE_BYTES) {
                val msg = "Image exceeds maximum 10 MB size limit."
                _assetUploadState.value = AdAssetUploadState.Error(kind, msg)
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
        }

        val token = ownerBearerToken ?: run {
            val msg = "Owner authentication required before uploading ad assets."
            _assetUploadState.value = AdAssetUploadState.Error(kind, msg)
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _assetUploadState.value = AdAssetUploadState.Uploading(kind, fileName, 0.02f)

        try {
            val streamBody = object : RequestBody() {
                override fun contentType() = mimeType.toMediaTypeOrNull()
                override fun contentLength() = if (sizeBytes > 0L) sizeBytes else -1L
                override fun writeTo(sink: BufferedSink) {
                    val input: InputStream = resolver.openInputStream(uri)
                        ?: throw IllegalStateException("Unable to read selected file")
                    input.use { ins ->
                        val buffer = ByteArray(16384)
                        var uploaded = 0L
                        while (true) {
                            val read = ins.read(buffer)
                            if (read == -1) break
                            sink.write(buffer, 0, read)
                            uploaded += read
                            if (sizeBytes > 0L) {
                                _assetUploadState.value = AdAssetUploadState.Uploading(
                                    kind = kind,
                                    fileName = fileName,
                                    progress = (uploaded.toFloat() / sizeBytes.toFloat()).coerceIn(0.02f, 0.99f)
                                )
                            }
                        }
                    }
                }
            }

            val req = Request.Builder()
                .url(endpointResolver("/api/media/upload"))
                .addHeader("Authorization", "Bearer $token")
                .addHeader("X-User-Id", userId)
                .addHeader("X-File-Name", fileName)
                .addHeader("X-Media-Kind", kind)
                .post(streamBody)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful || json.optString("status") != "ok") {
                    val msg = json.optString("message", "Upload failed (${resp.code})")
                    _assetUploadState.value = AdAssetUploadState.Error(kind, msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val result = AdAssetUploadState.Success(
                    kind = kind,
                    mediaUrl = json.getString("mediaUrl"),
                    fileName = json.optString("fileName", fileName),
                    durationSeconds = durationSec
                )
                _assetUploadState.value = result
                Result.success(result)
            }
        } catch (e: Exception) {
            val msg = "Upload interrupted: ${e.message ?: "Network failure"}"
            _assetUploadState.value = AdAssetUploadState.Error(kind, msg)
            Result.failure(e)
        }
    }

    suspend fun uploadAdAssetBytes(
        kind: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        userId: String,
        durationSeconds: Int = 15
    ): Result<AdAssetUploadState.Success> = withContext(Dispatchers.IO) {
        val token = ownerBearerToken ?: return@withContext Result.failure(IllegalStateException("Owner authentication required"))
        _assetUploadState.value = AdAssetUploadState.Uploading(kind, fileName, 0.5f)
        try {
            val req = Request.Builder()
                .url(endpointResolver("/api/media/upload"))
                .addHeader("Authorization", "Bearer $token")
                .addHeader("X-User-Id", userId)
                .addHeader("X-File-Name", fileName)
                .addHeader("X-Media-Kind", kind)
                .post(bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful || json.optString("status") != "ok") {
                    val msg = json.optString("message", "Upload failed (${resp.code})")
                    _assetUploadState.value = AdAssetUploadState.Error(kind, msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val res = AdAssetUploadState.Success(
                    kind = kind,
                    mediaUrl = json.getString("mediaUrl"),
                    fileName = json.optString("fileName", fileName),
                    durationSeconds = durationSeconds
                )
                _assetUploadState.value = res
                Result.success(res)
            }
        } catch (e: Exception) {
            val msg = e.message ?: "Upload failed"
            _assetUploadState.value = AdAssetUploadState.Error(kind, msg)
            Result.failure(e)
        }
    }

    // ----------------- OWNER CAMPAIGN MANAGEMENT -----------------

    suspend fun refreshAdminCampaigns(userId: String): Result<List<SponsoredAdCampaign>> = withContext(Dispatchers.IO) {
        val token = ownerBearerToken ?: return@withContext Result.failure(IllegalStateException("Owner authentication required"))
        _isLoadingCampaigns.value = true
        try {
            val req = Request.Builder()
                .url(endpointResolver("/api/admin/ads/campaigns"))
                .addHeader("Authorization", "Bearer $token")
                .addHeader("X-User-Id", userId)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                _isLoadingCampaigns.value = false
                if (!resp.isSuccessful) {
                    if (resp.code == 401 || resp.code == 403) {
                        _ownerAuthState.value = _ownerAuthState.value.copy(isAuthenticated = false)
                    }
                    val msg = json.optString("message", "Unable to load campaigns (${resp.code})")
                    _lastError.value = msg
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val arr = json.optJSONArray("campaigns") ?: JSONArray()
                val list = (0 until arr.length()).map { parseCampaign(arr.getJSONObject(it)) }
                _adminCampaigns.value = list
                Result.success(list)
            }
        } catch (e: Exception) {
            _isLoadingCampaigns.value = false
            _lastError.value = e.message
            Result.failure(e)
        }
    }

    suspend fun saveCampaign(input: CampaignDraftInput, userId: String): Result<SponsoredAdCampaign> = withContext(Dispatchers.IO) {
        val token = ownerBearerToken ?: return@withContext Result.failure(IllegalStateException("Owner authentication required"))
        if (AdPolicyCategories.isProhibited(input.category)) {
            return@withContext Result.failure(IllegalArgumentException("Category '${input.category}' is prohibited."))
        }
        try {
            val payload = JSONObject().apply {
                put("sponsorName", input.sponsorName.trim())
                put("sponsorLogoUrl", input.sponsorLogoUrl.trim())
                put("category", input.category.trim())
                put("title", input.title.trim())
                put("description", input.description.trim())
                put("thumbnailUrl", input.thumbnailUrl.trim())
                put("videoUrl", input.videoUrl.trim())
                put("videoDurationSeconds", input.videoDurationSeconds)
                put("startAtMs", input.startAtMs)
                put("endAtMs", input.endAtMs)
                put("rewardAmount", input.rewardAmount)
                put("completionPercentRequired", input.completionPercentRequired)
                put("minWatchSecondsRequired", input.minWatchSecondsRequired)
                put("maxEligibleCompletions", input.maxEligibleCompletions)
                put("totalBudget", input.totalBudget)
                put("perUserLimit", input.perUserLimit)
                put("dailyFrequencyCap", input.dailyFrequencyCap)
                put("publishImmediately", input.publishImmediately)
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
            val builder = Request.Builder()
                .addHeader("Authorization", "Bearer $token")
                .addHeader("X-User-Id", userId)

            val req = if (input.existingId.isNullOrBlank()) {
                builder.url(endpointResolver("/api/admin/ads/campaigns")).post(body).build()
            } else {
                builder.url(endpointResolver("/api/admin/ads/campaigns/${input.existingId}")).put(body).build()
            }

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful || json.optString("status") != "ok") {
                    val msg = json.optString("message", "Save failed (${resp.code})")
                    _lastError.value = msg
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val saved = parseCampaign(json.getJSONObject("campaign"))
                refreshAdminCampaigns(userId)
                Result.success(saved)
            }
        } catch (e: Exception) {
            _lastError.value = e.message
            Result.failure(e)
        }
    }

    suspend fun changeCampaignStatus(campaignId: String, action: String, userId: String): Result<SponsoredAdCampaign> = withContext(Dispatchers.IO) {
        val token = ownerBearerToken ?: return@withContext Result.failure(IllegalStateException("Owner authentication required"))
        try {
            val payload = JSONObject().apply { put("action", action) }
            val req = Request.Builder()
                .url(endpointResolver("/api/admin/ads/campaigns/$campaignId/status"))
                .addHeader("Authorization", "Bearer $token")
                .addHeader("X-User-Id", userId)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful || json.optString("status") != "ok") {
                    val msg = json.optString("message", "Status change failed (${resp.code})")
                    _lastError.value = msg
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val camp = parseCampaign(json.getJSONObject("campaign"))
                refreshAdminCampaigns(userId)
                Result.success(camp)
            }
        } catch (e: Exception) {
            _lastError.value = e.message
            Result.failure(e)
        }
    }

    suspend fun fetchCampaignAnalytics(
        campaignId: String,
        range: AdAnalyticsRange,
        userId: String,
        customStartDate: String = "",
        customEndDate: String = ""
    ): Result<AdAnalyticsReport> = withContext(Dispatchers.IO) {
        val token = ownerBearerToken ?: return@withContext Result.failure(IllegalStateException("Owner authentication required"))
        _isLoadingAnalytics.value = true
        try {
            val query = buildString {
                append("range=").append(range.apiKey)
                if (range == AdAnalyticsRange.CUSTOM && customStartDate.isNotBlank() && customEndDate.isNotBlank()) {
                    append("&startDate=").append(customStartDate)
                    append("&endDate=").append(customEndDate)
                }
            }
            val req = Request.Builder()
                .url(endpointResolver("/api/admin/ads/campaigns/$campaignId/analytics?$query"))
                .addHeader("Authorization", "Bearer $token")
                .addHeader("X-User-Id", userId)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                _isLoadingAnalytics.value = false
                if (!resp.isSuccessful || json.optString("status") != "ok") {
                    val msg = json.optString("message", "Unable to fetch analytics (${resp.code})")
                    _lastError.value = msg
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val dailyArr = json.optJSONArray("dailyBreakdown") ?: JSONArray()
                val dailyRows = (0 until dailyArr.length()).map { idx ->
                    val r = dailyArr.getJSONObject(idx)
                    AdDailyAnalyticsRow(
                        date = r.optString("date", ""),
                        starts = r.optInt("starts", 0),
                        completions = r.optInt("completions", 0),
                        uniqueViewers = r.optInt("uniqueViewers", 0),
                        repeatViewers = r.optInt("repeatViewers", 0),
                        rewardsDistributed = r.optLong("rewardsDistributed", 0L)
                    )
                }
                val report = AdAnalyticsReport(
                    campaignId = json.optString("campaignId", campaignId),
                    campaignTitle = json.optString("campaignTitle", ""),
                    sponsorName = json.optString("sponsorName", ""),
                    campaignStatus = json.optString("campaignStatus", ""),
                    startAtMs = json.optLong("startAtMs", 0L),
                    endAtMs = json.optLong("endAtMs", 0L),
                    timezone = json.optString("timezone", "Asia/Kolkata"),
                    filterRange = json.optString("filterRange", range.apiKey),
                    filterStartDate = json.optString("filterStartDate", ""),
                    filterEndDate = json.optString("filterEndDate", ""),
                    totalStarts = json.optInt("totalStarts", 0),
                    totalCompletions = json.optInt("totalCompletions", 0),
                    uniqueViewers = json.optInt("uniqueViewers", 0),
                    repeatViewers = json.optInt("repeatViewers", 0),
                    completionRatePercent = json.optDouble("completionRatePercent", 0.0),
                    totalRewardsDistributed = json.optLong("totalRewardsDistributed", 0L),
                    lifetimeRewardsDistributed = json.optLong("lifetimeRewardsDistributed", 0L),
                    remainingBudget = json.optLong("remainingBudget", 0L),
                    totalBudget = json.optLong("totalBudget", 0L),
                    dailyBreakdown = dailyRows
                )
                _analyticsReport.value = report
                Result.success(report)
            }
        } catch (e: Exception) {
            _isLoadingAnalytics.value = false
            _lastError.value = e.message
            Result.failure(e)
        }
    }

    // ----------------- USER AD ROTATION, PLAYBACK & REWARD WALLET -----------------

    suspend fun refreshEligibleCampaign(
        userId: String,
        excludeCampaignId: String? = null
    ): Result<EligibleAdResult> = withContext(Dispatchers.IO) {
        if (userId.isBlank() || userId.equals("guest", ignoreCase = true)) {
            val empty = EligibleAdResult(campaign = null, eligibleCount = 0, reason = "GUEST_RESTRICTED")
            _eligibleAdResult.value = empty
            return@withContext Result.success(empty)
        }
        _isLoadingEligibleAd.value = true
        try {
            val query = buildString {
                append("userId=").append(userId)
                if (!excludeCampaignId.isNullOrBlank()) {
                    append("&excludeCampaignId=").append(excludeCampaignId)
                }
            }
            val req = Request.Builder()
                .url(endpointResolver("/api/ads/eligible?$query"))
                .addHeader("X-User-Id", userId)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                _isLoadingEligibleAd.value = false
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(json.optString("message", "Unable to fetch eligible ads")))
                }
                val campObj = json.optJSONObject("campaign")
                val result = EligibleAdResult(
                    campaign = campObj?.let { parseCampaign(it) },
                    eligibleCount = json.optInt("eligibleCount", 0),
                    otherEligibleCount = json.optInt("otherEligibleCount", 0),
                    reason = json.optString("reason", "")
                )
                _eligibleAdResult.value = result
                Result.success(result)
            }
        } catch (e: Exception) {
            _isLoadingEligibleAd.value = false
            // Never fabricate fake ads on network failure — keep null cleanly
            val empty = EligibleAdResult(campaign = null, eligibleCount = 0, reason = "BACKEND_UNAVAILABLE")
            _eligibleAdResult.value = empty
            Result.failure(e)
        }
    }

    suspend fun startWatchSession(userId: String, campaignId: String, eventId: String? = null): Result<AdWatchSession> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("userId", userId)
                put("campaignId", campaignId)
                if (eventId != null) put("eventId", eventId)
            }
            val req = Request.Builder()
                .url(endpointResolver("/api/ads/watch/start"))
                .addHeader("X-User-Id", userId)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful || json.optString("status") != "ok") {
                    return@withContext Result.failure(IllegalStateException(json.optString("message", "Could not start ad session")))
                }
                Result.success(
                    AdWatchSession(
                        sessionId = json.getString("sessionId"),
                        watchToken = json.getString("watchToken"),
                        campaignId = campaignId,
                        requiredWatchSeconds = json.getInt("requiredWatchSeconds"),
                        rewardAmount = json.getLong("rewardAmount"),
                        startedAtMs = json.getLong("startedAtMs")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reportWatchProgress(
        userId: String,
        session: AdWatchSession,
        positionSeconds: Double,
        durationSeconds: Double,
        isPlaying: Boolean,
        eventId: String? = null
    ): Result<Double> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("userId", userId)
                put("sessionId", session.sessionId)
                put("watchToken", session.watchToken)
                put("positionSeconds", positionSeconds)
                put("durationSeconds", durationSeconds)
                put("isPlaying", isPlaying)
                if (eventId != null) put("eventId", eventId)
            }
            val req = Request.Builder()
                .url(endpointResolver("/api/ads/watch/progress"))
                .addHeader("X-User-Id", userId)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(json.optString("message", "Progress verification failed")))
                }
                Result.success(json.optDouble("verifiedWatchedSeconds", 0.0))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeWatchAndClaimReward(
        userId: String,
        session: AdWatchSession,
        watchedSeconds: Double,
        durationSeconds: Double
    ): Result<AdRewardTransaction?> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("userId", userId)
                put("campaignId", session.campaignId)
                put("sessionId", session.sessionId)
                put("watchToken", session.watchToken)
                put("watchedSeconds", watchedSeconds)
                put("durationSeconds", durationSeconds)
            }
            val req = Request.Builder()
                .url(endpointResolver("/api/ads/watch/complete"))
                .addHeader("X-User-Id", userId)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful || json.optString("status") != "ok") {
                    val msg = json.optString("message", "Reward verification failed (${resp.code})")
                    _lastError.value = msg
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val txnObj = json.optJSONObject("transaction")
                val txn = txnObj?.let { parseTransaction(it) }
                json.optJSONObject("wallet")?.let { w ->
                    val updatedWallet = parseWallet(w, userId)
                    _adWallet.value = updatedWallet
                    cacheWalletSnapshot(userId, updatedWallet, _adTransactions.value)
                }
                refreshAdWallet(userId)
                refreshEligibleCampaign(userId, excludeCampaignId = session.campaignId)
                Result.success(txn)
            }
        } catch (e: Exception) {
            _lastError.value = e.message
            Result.failure(e)
        }
    }

    suspend fun refreshAdWallet(userId: String): Result<AdRewardWallet> = withContext(Dispatchers.IO) {
        if (userId.isBlank() || userId.equals("guest", ignoreCase = true)) {
            val empty = AdRewardWallet(userId = userId)
            _adWallet.value = empty
            _adTransactions.value = emptyList()
            return@withContext Result.success(empty)
        }
        loadCachedWalletSnapshot(userId)
        try {
            val req = Request.Builder()
                .url(endpointResolver("/api/ads/wallet?userId=$userId"))
                .addHeader("X-User-Id", userId)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(json.optString("message", "Wallet sync failed")))
                }
                val wallet = json.optJSONObject("wallet")?.let { parseWallet(it, userId) } ?: AdRewardWallet(userId = userId)
                val txnArr = json.optJSONArray("transactions") ?: JSONArray()
                val txns = (0 until txnArr.length()).map { parseTransaction(txnArr.getJSONObject(it)) }
                _adWallet.value = wallet
                _adTransactions.value = txns
                cacheWalletSnapshot(userId, wallet, txns)
                Result.success(wallet)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun loadCachedWalletSnapshot(userId: String) {
        val raw = prefs?.getString(KEY_WALLET_PREFIX + userId, null) ?: return
        try {
            val json = JSONObject(raw)
            json.optJSONObject("wallet")?.let { _adWallet.value = parseWallet(it, userId) }
            val arr = json.optJSONArray("transactions")
            if (arr != null) {
                _adTransactions.value = (0 until arr.length()).map { parseTransaction(arr.getJSONObject(it)) }
            }
        } catch (_: Exception) {}
    }

    private fun cacheWalletSnapshot(userId: String, wallet: AdRewardWallet, txns: List<AdRewardTransaction>) {
        try {
            val json = JSONObject().apply {
                put("wallet", JSONObject().apply {
                    put("userId", wallet.userId)
                    put("balance", wallet.balance)
                    put("lifetimeEarned", wallet.lifetimeEarned)
                    put("completedAdsCount", wallet.completedAdsCount)
                    put("lastRewardedAtMs", wallet.lastRewardedAtMs)
                })
                put("transactions", JSONArray().apply {
                    txns.take(50).forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("userId", t.userId)
                            put("campaignId", t.campaignId)
                            put("campaignTitle", t.campaignTitle)
                            put("sponsorName", t.sponsorName)
                            put("amount", t.amount)
                            put("status", t.status)
                            put("sessionId", t.sessionId)
                            put("createdAtMs", t.createdAtMs)
                            put("dateKeyIST", t.dateKeyIST)
                        })
                    }
                })
            }
            prefs?.edit()?.putString(KEY_WALLET_PREFIX + userId, json.toString())?.apply()
        } catch (_: Exception) {}
    }

    private fun parseCampaign(o: JSONObject): SponsoredAdCampaign {
        return SponsoredAdCampaign(
            id = o.optString("id", ""),
            sponsorName = o.optString("sponsorName", ""),
            sponsorLogoUrl = o.optString("sponsorLogoUrl", ""),
            category = o.optString("category", "Local Business"),
            title = o.optString("title", ""),
            description = o.optString("description", ""),
            thumbnailUrl = o.optString("thumbnailUrl", ""),
            videoUrl = o.optString("videoUrl", ""),
            videoDurationSeconds = o.optInt("videoDurationSeconds", 15),
            startAtMs = o.optLong("startAtMs", 0L),
            endAtMs = o.optLong("endAtMs", 0L),
            rewardAmount = o.optLong("rewardAmount", 0L),
            completionPercentRequired = o.optInt("completionPercentRequired", 90),
            minWatchSecondsRequired = o.optInt("minWatchSecondsRequired", 12),
            maxEligibleCompletions = o.optInt("maxEligibleCompletions", 1),
            totalBudget = o.optLong("totalBudget", 0L),
            remainingBudget = o.optLong("remainingBudget", 0L),
            perUserLimit = o.optInt("perUserLimit", 1),
            dailyFrequencyCap = o.optInt("dailyFrequencyCap", 1),
            status = o.optString("status", "PUBLISHED"),
            effectiveStatus = o.optString("effectiveStatus", o.optString("status", "PUBLISHED")),
            verifiedCompletionsCount = o.optInt("verifiedCompletionsCount", 0),
            totalStartsCount = o.optInt("totalStartsCount", 0),
            totalDistributedRewards = o.optLong("totalDistributedRewards", 0L),
            createdAtMs = o.optLong("createdAtMs", 0L),
            updatedAtMs = o.optLong("updatedAtMs", 0L),
            userCompletionsCount = o.optInt("userCompletionsCount", 0),
            userTodayCompletionsCount = o.optInt("userTodayCompletionsCount", 0),
            userRemainingParticipations = o.optInt("userRemainingParticipations", 1)
        )
    }

    private fun parseWallet(o: JSONObject, fallbackUserId: String): AdRewardWallet {
        return AdRewardWallet(
            userId = o.optString("userId", fallbackUserId),
            balance = o.optLong("balance", 0L),
            lifetimeEarned = o.optLong("lifetimeEarned", 0L),
            completedAdsCount = o.optInt("completedAdsCount", 0),
            lastRewardedAtMs = o.optLong("lastRewardedAtMs", 0L)
        )
    }

    private fun parseTransaction(o: JSONObject): AdRewardTransaction {
        return AdRewardTransaction(
            id = o.optString("id", ""),
            userId = o.optString("userId", ""),
            campaignId = o.optString("campaignId", ""),
            campaignTitle = o.optString("campaignTitle", ""),
            sponsorName = o.optString("sponsorName", ""),
            amount = o.optLong("amount", 0L),
            status = o.optString("status", "CREDITED"),
            sessionId = o.optString("sessionId", ""),
            createdAtMs = o.optLong("createdAtMs", 0L),
            dateKeyIST = o.optString("dateKeyIST", "")
        )
    }
}
