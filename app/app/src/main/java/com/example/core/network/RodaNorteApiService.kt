package com.example.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

@JsonClass(generateAdapter = true)
data class LoginRequestDto(
    @Json(name = "identifier") val identifier: String,
    @Json(name = "password") val password: String,
    @Json(name = "portalType") val portalType: String = "DRIVER",
    @Json(name = "devicePlatform") val devicePlatform: String = "android",
    @Json(name = "appVersion") val appVersion: String = "1.0",
    /** Chave de licença RA-... (usuário + senha + key). Opcional para contas ADM. */
    @Json(name = "licenseKey") val licenseKey: String? = null,
    /** Identificador estável do aparelho (SHA-256 hex). Vincula a licença ao device. */
    @Json(name = "hwid") val hwid: String? = null
)

@JsonClass(generateAdapter = true)
data class ReportRequestDto(
    @Json(name = "appVersion") val appVersion: String = "2.0",
    @Json(name = "versionCode") val versionCode: Long = 1L,
    @Json(name = "deviceCode") val deviceCode: String? = null
)

/**
 * Resposta do heartbeat (/api/v1/report). O servidor SEMPRE responde, mesmo
 * quando o acesso foi revogado, para que o app possa travar a interface
 * (blocked = true) e se desbloquear sozinho quando o ADM liberar.
 */
@JsonClass(generateAdapter = true)
data class ReportResponseDto(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "token") val token: String? = null,
    @Json(name = "blocked") val blocked: Boolean = false,
    @Json(name = "blockCode") val blockCode: String? = null,
    @Json(name = "blockMessage") val blockMessage: String? = null,
    @Json(name = "forceUpdate") val forceUpdate: Boolean = false,
    @Json(name = "robotEnabled") val robotEnabled: Boolean? = null,
    /** Politica de captura do ADM (device_flags.diagnostic_on no painel). */
    @Json(name = "screenCaptureAuthorized") val screenCaptureAuthorized: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class AppReleaseDto(
    @Json(name = "version") val version: Int = 0,
    @Json(name = "versionName") val versionName: String = "",
    @Json(name = "fileName") val fileName: String = "",
    @Json(name = "sizeBytes") val sizeBytes: Long = 0L,
    @Json(name = "sha256") val sha256: String = "",
    @Json(name = "changelog") val changelog: String = "",
    @Json(name = "forceUpdate") val forceUpdate: Boolean = false,
    @Json(name = "downloadUrl") val downloadUrl: String = "",
    @Json(name = "publishedAt") val publishedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class DriverProfileDto(
    @Json(name = "id") val id: String,
    @Json(name = "fullName") val fullName: String,
    @Json(name = "username") val username: String,
    @Json(name = "email") val email: String,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "city") val city: String? = null,
    @Json(name = "subscriptionPlan") val subscriptionPlan: String? = null,
    @Json(name = "subscriptionStatus") val subscriptionStatus: String? = null,
    @Json(name = "accountOrigin") val accountOrigin: String? = null,
    @Json(name = "role") val role: String? = "DRIVER",
    @Json(name = "robotEnabled") val robotEnabled: Boolean? = true,
    @Json(name = "screenCaptureAuthorized") val screenCaptureAuthorized: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class LoginResponseDto(
    @Json(name = "accessToken") val accessToken: String,
    @Json(name = "refreshToken") val refreshToken: String? = null,
    @Json(name = "expiresInSeconds") val expiresInSeconds: Long = 3600L,
    @Json(name = "driver") val driver: DriverProfileDto
)

@JsonClass(generateAdapter = true)
data class RefreshTokenRequestDto(
    @Json(name = "refreshToken") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class PasswordRecoveryRequestDto(
    @Json(name = "identifier") val identifier: String
)

@JsonClass(generateAdapter = true)
data class PasswordRecoveryResponseDto(
    @Json(name = "accepted") val accepted: Boolean = false,
    @Json(name = "message") val message: String? = null,
    @Json(name = "recoveryChannel") val recoveryChannel: String? = null
)

// --- Resgate da chave de licença (chave gerada no painel) -------------------

@JsonClass(generateAdapter = true)
data class LicenseCheckRequestDto(
    @Json(name = "licenseKey") val licenseKey: String,
    @Json(name = "hwid") val hwid: String,
    @Json(name = "deviceCode") val deviceCode: String? = null
)

@JsonClass(generateAdapter = true)
data class LicenseDriverInfoDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "username") val username: String = "",
    @Json(name = "fullName") val fullName: String = ""
)

@JsonClass(generateAdapter = true)
data class LicenseDeviceOwnerDto(
    @Json(name = "username") val username: String? = null,
    @Json(name = "fullName") val fullName: String? = null
)

@JsonClass(generateAdapter = true)
data class LicenseCheckResponseDto(
    @Json(name = "valid") val valid: Boolean = false,
    @Json(name = "keyPrefix") val keyPrefix: String = "",
    @Json(name = "plan") val plan: String = "",
    @Json(name = "expiryTs") val expiryTs: Long? = null,
    @Json(name = "seats") val seats: Int = 1,
    @Json(name = "boundDevices") val boundDevices: Int = 0,
    @Json(name = "boundToThisDevice") val boundToThisDevice: Boolean = false,
    @Json(name = "needsRegistration") val needsRegistration: Boolean = true,
    @Json(name = "deviceConflict") val deviceConflict: Boolean = false,
    @Json(name = "deviceOwner") val deviceOwner: LicenseDeviceOwnerDto? = null,
    @Json(name = "driver") val driver: LicenseDriverInfoDto? = null,
    @Json(name = "robotEnabled") val robotEnabled: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class RegisterRequestDto(
    @Json(name = "licenseKey") val licenseKey: String,
    @Json(name = "hwid") val hwid: String,
    @Json(name = "deviceCode") val deviceCode: String? = null,
    @Json(name = "username") val username: String,
    @Json(name = "password") val password: String,
    @Json(name = "fullName") val fullName: String,
    @Json(name = "email") val email: String,
    @Json(name = "phone") val phone: String
)

@JsonClass(generateAdapter = true)
data class ResetAccessRequestDto(
    @Json(name = "licenseKey") val licenseKey: String,
    @Json(name = "hwid") val hwid: String
)

@JsonClass(generateAdapter = true)
data class ResetAccessResponseDto(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "keyPrefix") val keyPrefix: String? = null,
    @Json(name = "driverUsername") val driverUsername: String? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorDto(
    @Json(name = "code") val code: String? = null,
    @Json(name = "message") val message: String? = null
)

@JsonClass(generateAdapter = true)
data class JourneySyncDto(
    @Json(name = "localId") val localId: Long,
    @Json(name = "status") val status: String,
    @Json(name = "startOdometerKm") val startOdometerKm: Double,
    @Json(name = "endOdometerKm") val endOdometerKm: Double?,
    @Json(name = "startedAtMillis") val startedAtMillis: Long,
    @Json(name = "endedAtMillis") val endedAtMillis: Long?,
    @Json(name = "distanceKm") val distanceKm: Double,
    @Json(name = "totalPausedMillis") val totalPausedMillis: Long? = null,
    @Json(name = "gpsDistanceKm") val gpsDistanceKm: Double? = null,
    @Json(name = "distanceSource") val distanceSource: String? = null,
    @Json(name = "fixedDailyCostBrl") val fixedDailyCostBrl: Double? = null
)

@JsonClass(generateAdapter = true)
data class FuelingSyncDto(
    @Json(name = "localId") val localId: Long,
    @Json(name = "liters") val liters: Double,
    @Json(name = "totalPaid") val totalPaid: Double,
    @Json(name = "pricePerLiter") val pricePerLiter: Double,
    @Json(name = "odometerKm") val odometerKm: Double?,
    @Json(name = "timestampMillis") val timestampMillis: Long,
    @Json(name = "isElectricCharge") val isElectricCharge: Boolean? = null,
    @Json(name = "fuelType") val fuelType: String? = null,
    @Json(name = "stationName") val stationName: String? = null,
    @Json(name = "journeyLocalId") val journeyLocalId: Long? = null
)

@JsonClass(generateAdapter = true)
data class RideSyncDto(
    @Json(name = "localId") val localId: Long,
    @Json(name = "journeyLocalId") val journeyLocalId: Long? = null,
    @Json(name = "platform") val platform: String,
    @Json(name = "grossAmount") val grossAmount: Double,
    @Json(name = "platformFeeAmount") val platformFeeAmount: Double,
    @Json(name = "netPlatformAmount") val netPlatformAmount: Double,
    @Json(name = "distanceKm") val distanceKm: Double,
    @Json(name = "durationMinutes") val durationMinutes: Int,
    @Json(name = "pickupDistanceKm") val pickupDistanceKm: Double = 0.0,
    @Json(name = "originText") val originText: String = "",
    @Json(name = "destinationText") val destinationText: String = "",
    @Json(name = "originNeighborhood") val originNeighborhood: String = "",
    @Json(name = "destinationNeighborhood") val destinationNeighborhood: String = "",
    @Json(name = "destinationRisk") val destinationRisk: String = "",
    @Json(name = "qualityRating") val qualityRating: String = "",
    @Json(name = "autoAccepted") val autoAccepted: Boolean = false,
    @Json(name = "estimatedCostBrl") val estimatedCostBrl: Double = 0.0,
    @Json(name = "estimatedNetProfitBrl") val estimatedNetProfitBrl: Double = 0.0,
    @Json(name = "notes") val notes: String = "",
    @Json(name = "captureSource") val captureSource: String = "",
    @Json(name = "rideState") val rideState: String = "",
    @Json(name = "timestampMillis") val timestampMillis: Long
)

@JsonClass(generateAdapter = true)
data class BackupUploadDto(
    @Json(name = "schemaVersion") val schemaVersion: Int = 1,
    @Json(name = "reason") val reason: String = "auto",
    @Json(name = "clientUpdatedAt") val clientUpdatedAt: Long = System.currentTimeMillis(),
    @Json(name = "snapshot") val snapshot: Any
)

@JsonClass(generateAdapter = true)
data class BackupResponseDto(
    @Json(name = "schemaVersion") val schemaVersion: Int = 1,
    @Json(name = "reason") val reason: String? = null,
    @Json(name = "snapshot") val snapshot: Any? = null,
    @Json(name = "updatedAt") val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class BackupAckDto(
    @Json(name = "ok") val ok: Boolean = true,
    @Json(name = "updatedAt") val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class ShiftCloseDto(
    @Json(name = "journeyLocalId") val journeyLocalId: Long? = null,
    @Json(name = "summary") val summary: Any? = null,
    @Json(name = "snapshot") val snapshot: Any? = null
)

@JsonClass(generateAdapter = true)
data class MuralPostDto(
    @Json(name = "id") val id: String,
    @Json(name = "authorName") val authorName: String,
    @Json(name = "authorRole") val authorRole: String,
    @Json(name = "title") val title: String,
    @Json(name = "content") val content: String,
    @Json(name = "priority") val priority: String = "NORMAL",
    @Json(name = "publishedAtMillis") val publishedAtMillis: Long
)

@JsonClass(generateAdapter = true)
data class NotificationDto(
    @Json(name = "id") val id: String,
    @Json(name = "title") val title: String,
    @Json(name = "body") val body: String,
    @Json(name = "category") val category: String = "SISTEMA",
    @Json(name = "createdAtMillis") val createdAtMillis: Long
)

@JsonClass(generateAdapter = true)
data class HealthCheckResponseDto(
    @Json(name = "status") val status: String? = null,
    @Json(name = "service") val service: String? = null,
    @Json(name = "timestamp") val timestamp: Long? = null
)

@JsonClass(generateAdapter = true)
data class AdminDriverAccountDto(
    @Json(name = "id") val id: String,
    @Json(name = "fullName") val fullName: String,
    @Json(name = "username") val username: String,
    @Json(name = "email") val email: String,
    @Json(name = "city") val city: String = "Ji-Paraná - RO",
    @Json(name = "subscriptionPlan") val subscriptionPlan: String = "Pro",
    @Json(name = "subscriptionStatus") val subscriptionStatus: String = "Ativo",
    @Json(name = "ridesCount") val ridesCount: Int = 0,
    @Json(name = "journeysCount") val journeysCount: Int = 0,
    @Json(name = "screenCaptureAuthorized") val screenCaptureAuthorized: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AdminOverviewResponseDto(
    @Json(name = "totalDrivers") val totalDrivers: Int = 0,
    @Json(name = "activeDrivers") val activeDrivers: Int = 0,
    @Json(name = "totalRidesSynced") val totalRidesSynced: Int = 0,
    @Json(name = "totalJourneysSynced") val totalJourneysSynced: Int = 0,
    @Json(name = "totalMuralPosts") val totalMuralPosts: Int = 0,
    @Json(name = "databaseMode") val databaseMode: String = "Servidor Local",
    @Json(name = "globalScreenCaptureEnabled") val globalScreenCaptureEnabled: Boolean = true,
    @Json(name = "drivers") val drivers: List<AdminDriverAccountDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdminCreateDriverRequestDto(
    @Json(name = "fullName") val fullName: String,
    @Json(name = "username") val username: String,
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String,
    @Json(name = "city") val city: String,
    @Json(name = "subscriptionPlan") val subscriptionPlan: String = "Pro"
)

@JsonClass(generateAdapter = true)
data class AdminPublishMuralRequestDto(
    @Json(name = "title") val title: String,
    @Json(name = "content") val content: String,
    @Json(name = "priority") val priority: String = "NORMAL"
)

@JsonClass(generateAdapter = true)
data class PlatformsResponseDto(
    @Json(name = "items") val items: List<PlatformLogoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PlatformLogoDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "package_name") val packageName: String = "",
    @Json(name = "keywords") val keywords: String? = null,
    @Json(name = "mode") val mode: String? = null,
    @Json(name = "min_fare_brl") val minFareBrl: Double? = null,
    @Json(name = "max_fare_brl") val maxFareBrl: Double? = null,
    @Json(name = "active") val active: Int = 1,
    @Json(name = "logo_b64") val logoBase64: String? = null
)

@JsonClass(generateAdapter = true)
data class AiOfferExtractRequestDto(
    @Json(name = "text") val text: String
)

@JsonClass(generateAdapter = true)
data class AiOfferExtractionDto(
    @Json(name = "valor") val valor: Double? = null,
    @Json(name = "pickup_km") val pickupKm: Double? = null,
    @Json(name = "trip_km") val tripKm: Double? = null,
    @Json(name = "minutos") val minutos: Int? = null,
    @Json(name = "origem") val origem: String = "",
    @Json(name = "destino") val destino: String = "",
    @Json(name = "bairro_destino") val bairroDestino: String = "",
    @Json(name = "injecao") val injecao: Boolean = false
)

@JsonClass(generateAdapter = true)
data class AiOfferExtractResponseDto(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "model") val model: String = "",
    @Json(name = "latencyMs") val latencyMs: Int = 0,
    @Json(name = "extraction") val extraction: AiOfferExtractionDto? = null
)

/** Print da oferta detectada (JPEG em base64) enviado ao painel ADM. */
@JsonClass(generateAdapter = true)
data class CaptureUploadRequestDto(
    @Json(name = "platformName") val platformName: String,
    @Json(name = "fareBrl") val fareBrl: Double = 0.0,
    @Json(name = "totalKm") val totalKm: Double = 0.0,
    @Json(name = "durationMinutes") val durationMinutes: Int = 0,
    @Json(name = "action") val action: String = "",
    @Json(name = "reason") val reason: String = "",
    @Json(name = "capturedAtMillis") val capturedAtMillis: Long = System.currentTimeMillis(),
    @Json(name = "width") val width: Int = 0,
    @Json(name = "height") val height: Int = 0,
    @Json(name = "imageJpegBase64") val imageJpegBase64: String
)

@JsonClass(generateAdapter = true)
data class PlatformCandidateUploadRequestDto(
    @Json(name = "packageName") val packageName: String,
    @Json(name = "appLabel") val appLabel: String,
    @Json(name = "rawText") val rawText: String = "",
    @Json(name = "fareBrl") val fareBrl: Double = 0.0,
    @Json(name = "totalKm") val totalKm: Double = 0.0,
    @Json(name = "durationMinutes") val durationMinutes: Int = 0,
    @Json(name = "capturedAtMillis") val capturedAtMillis: Long = System.currentTimeMillis(),
    @Json(name = "width") val width: Int = 0,
    @Json(name = "height") val height: Int = 0,
    @Json(name = "imageJpegBase64") val imageJpegBase64: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminUpdateCapturePolicyRequestDto(
    @Json(name = "driverId") val driverId: String? = null,
    @Json(name = "screenCaptureAuthorized") val screenCaptureAuthorized: Boolean
)

interface RodaNorteApiService {
    @GET("api/v1/health")
    suspend fun healthCheck(): Response<HealthCheckResponseDto>

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequestDto): Response<LoginResponseDto>

    @POST("api/v1/auth/refresh")
    suspend fun refreshSession(@Body request: RefreshTokenRequestDto): Response<LoginResponseDto>

    @POST("api/v1/auth/logout")
    suspend fun logout(): Response<Unit>

    /** Heartbeat (~1 min): retorna flags de bloqueio (kill-switch) e token rotacionado. */
    @POST("api/v1/report")
    suspend fun report(@Body request: ReportRequestDto): Response<ReportResponseDto>

    /** Última release OTA publicada no painel (para auto-atualização). */
    @GET("api/v1/app/latest")
    suspend fun getLatestRelease(): Response<AppReleaseDto>

    @GET("api/v1/app/latest-dev")
    suspend fun getLatestDevRelease(): Response<AppReleaseDto>

    @POST("api/v1/auth/password-recovery")
    suspend fun requestPasswordRecovery(
        @Body request: PasswordRecoveryRequestDto
    ): Response<PasswordRecoveryResponseDto>

    /** Valida a chave RA-... e devolve se o aparelho já está vinculado. */
    @POST("api/v1/auth/license-check")
    suspend fun checkLicense(
        @Body request: LicenseCheckRequestDto
    ): Response<LicenseCheckResponseDto>

    /** Cria a conta do motorista (usuário + senha) a partir da chave. */
    @POST("api/v1/auth/register")
    suspend fun registerWithLicense(
        @Body request: RegisterRequestDto
    ): Response<LoginResponseDto>

    /** Reset pelo próprio usuário: libera o aparelho e revoga as sessões. */
    @POST("api/v1/auth/reset-access")
    suspend fun resetAccess(
        @Body request: ResetAccessRequestDto
    ): Response<ResetAccessResponseDto>

    @GET("api/v1/driver/me")
    suspend fun getDriverProfile(): Response<DriverProfileDto>

    @POST("api/v1/journeys/sync")
    suspend fun syncJourney(@Body journey: JourneySyncDto): Response<Unit>

    @POST("api/v1/fuelings/sync")
    suspend fun syncFueling(@Body fueling: FuelingSyncDto): Response<Unit>

    @POST("api/v1/rides/sync")
    suspend fun syncRide(@Body ride: RideSyncDto): Response<Unit>

    /** Snapshot completo da conta para restauração após reinstalação. */
    @GET("api/v1/backup")
    suspend fun getAccountBackup(): Response<BackupResponseDto>

    @PUT("api/v1/backup")
    suspend fun putAccountBackup(@Body request: BackupUploadDto): Response<BackupAckDto>

    /** Pacote fechado do turno; não substitui o snapshot completo. */
    @POST("api/v1/shifts/close")
    suspend fun closeShift(@Body request: ShiftCloseDto): Response<BackupAckDto>

    @GET("api/v1/mural")
    suspend fun getMuralPosts(): Response<List<MuralPostDto>>

    @GET("api/v1/notifications")
    suspend fun getNotifications(): Response<List<NotificationDto>>

    @GET("api/v1/admin/overview")
    suspend fun getAdminOverview(): Response<AdminOverviewResponseDto>

    /** Logos das plataformas cadastradas no painel. */
    @GET("api/v1/platforms")
    suspend fun getPlatformLogos(): Response<PlatformsResponseDto>

    /** Envia o print da oferta detectada para o painel ADM. */
    @POST("api/v1/captures")
    suspend fun uploadCapture(@Body request: CaptureUploadRequestDto): Response<Unit>

    /** Envia uma plataforma ainda não cadastrada (card detectado) para o ADM. */
    @POST("api/v1/platform-candidates")
    suspend fun uploadPlatformCandidate(
        @Body request: PlatformCandidateUploadRequestDto
    ): Response<Unit>

    /** Extracao assistida por IA (NVIDIA NIM via painel). Nao decide aceite. */
    @POST("api/v1/ai/offer-extract")
    suspend fun extractOfferWithAi(
        @Body request: AiOfferExtractRequestDto
    ): Response<AiOfferExtractResponseDto>

    @POST("api/v1/admin/drivers")
    suspend fun createDriverAccount(
        @Body request: AdminCreateDriverRequestDto
    ): Response<AdminDriverAccountDto>

    @POST("api/v1/admin/mural")
    suspend fun publishMuralPost(
        @Body request: AdminPublishMuralRequestDto
    ): Response<MuralPostDto>

    @POST("api/v1/admin/capture-policy")
    suspend fun updateAdminCapturePolicy(
        @Body request: AdminUpdateCapturePolicyRequestDto
    ): Response<Unit>
}
