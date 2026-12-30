package com.example.data.repository

import androidx.room.withTransaction
import android.content.Context
import com.example.core.map.RideMapCacheManager
import com.example.core.network.AiOfferExtractRequestDto
import com.example.core.network.AiOfferExtractionDto
import com.example.core.network.BackupResponseDto
import com.example.core.network.BackupUploadDto
import com.example.core.network.ShiftCloseDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.example.core.network.CaptureUploadRequestDto
import com.example.core.network.FuelingSyncDto
import com.example.core.network.HttpsClientFactory
import com.example.core.network.JourneySyncDto
import com.example.core.network.NetworkMonitor
import com.example.core.network.PlatformLogoCache
import com.example.core.network.PlatformCandidateUploadRequestDto
import com.example.core.network.RideSyncDto
import com.example.core.security.SecureSessionStore
import com.example.data.local.CaptureSource
import com.example.data.local.DaySessionStore
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseDao
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingDao
import com.example.data.local.FuelingEntity
import com.example.data.local.GpsTrackDao
import com.example.data.local.JourneyDao
import com.example.data.local.JourneyDistanceSource
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.MaintenanceCategory
import com.example.data.local.MaintenanceDao
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.MaintenanceLogEntity
import com.example.data.local.MuralDao
import com.example.data.local.MuralPostEntity
import com.example.core.location.GoogleFirstGeocoder
import com.example.data.local.MapZoneDao
import com.example.data.local.MapZoneEntity
import com.example.data.local.NeighborhoodRuleDao
import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.NotificationDao
import com.example.data.local.NotificationEntity
import com.example.data.local.OverlayRobotConfigStore
import com.example.data.local.RideDao
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.data.local.RodaNorteDatabase
import com.example.data.local.SyncStatus
import com.example.data.local.VehicleProfileDao
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.financial.FinancialEngine
import com.example.domain.financial.MonthlyGoalAndProjectionEngine
import com.example.domain.financial.VehicleIndicators
import com.example.domain.journey.JourneyStateMachine
import com.example.domain.journey.JourneyTransitionResult
import com.example.domain.journey.OdometerInput
import com.example.domain.maintenance.MaintenanceEngine
import com.example.domain.rides.EvaluationCriterion
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.PlatformSpec
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationEngine
import com.example.domain.rides.RideEvaluationResult
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.RideTextAndRouteParser
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SmartRideAdvisor
import com.example.domain.rides.TextNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed class OperationFeedback {
    data class Success(val message: String) : OperationFeedback()
    data class Error(val message: String) : OperationFeedback()
}

data class DetectedOfferOutcome(
    val rideId: Long,
    val offer: ParsedRideOffer,
    val evaluation: RideEvaluationResult,
    val savedState: RideRecordState,
    val config: RideEvaluationConfig
)

/**
 * Snapshot versionado da conta. Enquanto o turno está aberto, leva também as
 * ofertas TOCADAS: elas fazem parte do histórico da sessão e precisam voltar
 * numa reinstalação. Só saem do pacote quando o turno é encerrado.
 */
data class AccountSnapshot(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val journeys: List<JourneyEntity> = emptyList(),
    val rides: List<RideEntity> = emptyList(),
    val fuelings: List<FuelingEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val vehicleProfile: VehicleProfileEntity? = null,
    val neighborhoods: List<NeighborhoodRuleEntity> = emptyList(),
    val maintenanceItems: List<MaintenanceItemEntity> = emptyList(),
    val maintenanceLogs: List<MaintenanceLogEntity> = emptyList(),
    val config: RideEvaluationConfig? = null
)

/**
 * Fase C: conta que só configurou robô/cartão/metas (sem corridas nem
 * veículo) também tem o que preservar — a configuração conta como conteúdo
 * de backup. Snapshot totalmente vazio continua sem subir.
 */
internal fun AccountSnapshot.hasBackupContent(): Boolean =
    journeys.isNotEmpty() ||
        rides.isNotEmpty() ||
        fuelings.isNotEmpty() ||
        expenses.isNotEmpty() ||
        maintenanceItems.isNotEmpty() ||
        maintenanceLogs.isNotEmpty() ||
        neighborhoods.isNotEmpty() ||
        vehicleProfile != null ||
        config != null

// P2 (sync, mural, prints de candidato, backup) roda com concorrência
// limitada: nunca disputa as threads de IO com o caminho crítico.
@kotlin.OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val backgroundScope = kotlinx.coroutines.CoroutineScope(
    kotlinx.coroutines.SupervisorJob() +
        kotlinx.coroutines.Dispatchers.IO.limitedParallelism(2)
)

class DriverOperationsRepository(
    private val journeyDao: JourneyDao,
    private val gpsTrackDao: GpsTrackDao,
    private val fuelingDao: FuelingDao,
    private val rideDao: RideDao,
    private val neighborhoodRuleDao: NeighborhoodRuleDao,
    private val vehicleProfileDao: VehicleProfileDao,
    private val maintenanceDao: MaintenanceDao,
    private val notificationDao: NotificationDao,
    private val muralDao: MuralDao,
    private val expenseDao: ExpenseDao,
    private val database: RodaNorteDatabase,
    private val overlayRobotConfigStore: OverlayRobotConfigStore,
    private val sessionStore: SecureSessionStore,
    private val networkMonitor: NetworkMonitor,
    private val httpsClientFactory: HttpsClientFactory,
    private val daySessionStore: DaySessionStore? = null,
    val journeyStateMachine: JourneyStateMachine = JourneyStateMachine(),
    val financialEngine: FinancialEngine = FinancialEngine(),
    val monthlyGoalEngine: MonthlyGoalAndProjectionEngine = MonthlyGoalAndProjectionEngine(),
    val maintenanceEngine: MaintenanceEngine = MaintenanceEngine(),
    val rideEvaluationEngine: RideEvaluationEngine = RideEvaluationEngine(),
    val rideTextParser: RideTextAndRouteParser = RideTextAndRouteParser(),
    private val appContext: Context? = null,
    private val mapZoneDao: MapZoneDao? = null
) {
    /**
     * Custos do veículo mudam raramente. Guardar por 60s evita 2 consultas ao
     * Room + o cálculo de indicadores a cada oferta — diferença grande em
     * aparelhos fracos. Um novo abastecimento/perfil entra no próximo minuto.
     */
    private data class CachedCostInputs(
        val driverId: String,
        val atMillis: Long,
        val fallbackFuelPriceBrl: Double,
        val hoursWorkedPerDay: Int,
        val plannedWorkDaysPerMonth: Int,
        val indicators: VehicleIndicators,
        val fixedCostPerHourBrl: Double,
        val rules: List<NeighborhoodRuleEntity>
    )

    @Volatile
    private var cachedCostInputs: CachedCostInputs? = null

    /**
     * Serializa as gravações do perfil do veículo (Fases D+E): update
     * parcial campo a campo, gravação completa e espelho dos dias
     * trabalhados nunca se atropelam nem ressuscitam valor velho.
     */
    private val vehicleProfileWriteMutex = Mutex()

    fun observeCurrentOpenJourney(driverId: String): Flow<JourneyEntity?> =
        journeyDao.observeCurrentOpenJourney(driverId)

    fun observeJourneys(driverId: String): Flow<List<JourneyEntity>> =
        journeyDao.observeJourneys(driverId)

    fun observeFuelings(driverId: String): Flow<List<FuelingEntity>> =
        fuelingDao.observeFuelings(driverId)

    fun observeLatestFueling(driverId: String): Flow<FuelingEntity?> =
        fuelingDao.observeLatestFueling(driverId)

    fun observeRides(driverId: String): Flow<List<RideEntity>> =
        rideDao.observeRides(driverId)

    fun observeTodayRegisteredRides(driverId: String): Flow<List<RideEntity>> =
        rideDao.observeTodayRegisteredRides(driverId, financialEngine.startOfTodayMillis())

    /**
     * Inicio da visao do "dia" atual. Fechar o turno avanca essa marca: a lista
     * do dia fica vazia para comecar um novo dia, sem apagar o historico.
     *
     * Quando ainda nao existe marca salva (instalacao nova ou app atualizado),
     * usa o fim da ultima jornada encerrada como referencia para o motorista que
     * acabou de fechar o turno nao continuar vendo o dia anterior.
     */
    fun observeDayViewStartMillis(driverId: String): Flow<Long> {
        val stored = daySessionStore?.dayViewStartMillisFlow ?: flowOf(0L)
        return combine(stored, journeyDao.observeJourneys(driverId)) { saved, journeys ->
            if (saved > 0L) {
                saved
            } else {
                journeys
                    .filter { it.status == JourneyStatus.FINISHED.name }
                    .mapNotNull { it.endedAtMillis }
                    .maxOrNull()
                    ?: 0L
            }
        }
    }

    fun observeNeighborhoodRules(): Flow<List<NeighborhoodRuleEntity>> =
        neighborhoodRuleDao.observeRules()

    fun observeMapZones(): Flow<List<MapZoneEntity>> =
        mapZoneDao?.observeZones() ?: flowOf(emptyList())

    suspend fun getEnabledMapZonesOnce(): List<MapZoneEntity> =
        mapZoneDao?.getEnabledZonesOnce().orEmpty()

    suspend fun upsertMapZone(zone: MapZoneEntity): Long =
        mapZoneDao?.upsertZone(zone.copy(updatedAtMillis = System.currentTimeMillis())) ?: 0L

    suspend fun toggleMapZoneEnabled(zoneId: Long, enabled: Boolean) {
        mapZoneDao?.setZoneEnabled(zoneId, enabled, System.currentTimeMillis())
    }

    suspend fun deleteMapZone(zoneId: Long) {
        mapZoneDao?.deleteZoneById(zoneId)
    }

    fun observeOverlayRobotConfig(): Flow<RideEvaluationConfig> =
        overlayRobotConfigStore.configFlow

    suspend fun loadRobotLog(): List<com.example.domain.rides.RobotCaptureEvent> =
        overlayRobotConfigStore.loadRobotLog()

    suspend fun saveRobotLog(events: List<com.example.domain.rides.RobotCaptureEvent>) =
        overlayRobotConfigStore.saveRobotLog(events)

    fun observeVehicleProfile(driverId: String): Flow<VehicleProfileEntity?> =
        vehicleProfileDao.observeVehicleProfile(driverId)

    fun observeMaintenanceItems(driverId: String): Flow<List<MaintenanceItemEntity>> =
        maintenanceDao.observeItems(driverId)

    fun observeMaintenanceLogs(driverId: String): Flow<List<MaintenanceLogEntity>> =
        maintenanceDao.observeLogs(driverId)

    fun observeNotifications(driverId: String): Flow<List<NotificationEntity>> =
        notificationDao.observeNotifications(driverId)

    fun observeUnreadNotificationsCount(driverId: String): Flow<Int> =
        notificationDao.observeUnreadCount(driverId)

    fun observeMuralPosts(): Flow<List<MuralPostEntity>> =
        muralDao.observePosts()

    fun observeExpenses(driverId: String): Flow<List<ExpenseEntity>> =
        expenseDao.observeExpenses(driverId)

    fun observeTodayExpenses(driverId: String): Flow<List<ExpenseEntity>> =
        expenseDao.observeTodayExpenses(driverId, financialEngine.startOfTodayMillis())

    suspend fun getOverlayRobotConfig(): RideEvaluationConfig =
        overlayRobotConfigStore.getCurrent()

    private suspend fun markBackupPending(reason: String) {
        daySessionStore?.setPendingBackup(reason)
    }

    /**
     * Backup rápido após uma corrida registrada. Roda em background e não
     * bloqueia a UI/overlay; se falhar, a pendência continua para o ciclo de
     * 5 minutos.
     */
    private fun scheduleBackup(driverId: String, reason: String) {
        backgroundScope.launch {
            val result = uploadAccountSnapshot(driverId, reason)
            if (result is OperationFeedback.Success) {
                daySessionStore?.clearPendingBackup()
            }
        }
    }

    suspend fun updateOverlayRobotConfig(
        transform: (RideEvaluationConfig) -> RideEvaluationConfig
    ): OperationFeedback = runCatching {
        overlayRobotConfigStore.update(transform)
        markBackupPending("settings")
        OperationFeedback.Success("Configurações do semáforo e robô salvas.")
    }.getOrElse {
        OperationFeedback.Error("Não foi possível salvar a configuração: ${it.message ?: "erro de gravação"}.")
    }

    /**
     * Dias trabalhados no mês — fonte única (Fases D+E).
     *
     * A fonte canônica é [RideEvaluationConfig.plannedWorkDaysPerMonth]
     * (DataStore `planned_work_days`); a coluna Room `workDaysPerMonth` é
     * espelho legado gravado na mesma operação, sob o mesmo mutex das
     * outras gravações do veículo, para nunca divergir por escrita
     * concorrente. [transform] permite gravar junto o que depende dos dias
     * (metas mensal/diária) numa única atualização da configuração; o campo
     * de dias é forçado para [plannedWorkDays] depois da transformação.
     *
     * Sem perfil de veículo ainda, não cria linha vazia só para o espelho:
     * o valor canônico fica no DataStore e entra no perfil quando ele for
     * criado. Sem [driverId] (sessão ainda carregando), grava só a fonte
     * canônica.
     */
    suspend fun updatePlannedWorkDays(
        driverId: String?,
        plannedWorkDays: Int,
        transform: (RideEvaluationConfig) -> RideEvaluationConfig = { it }
    ): OperationFeedback = vehicleProfileWriteMutex.withLock {
        val clampedDays = plannedWorkDays.coerceIn(1, 31)
        val configResult = updateOverlayRobotConfig { current ->
            transform(current).copy(plannedWorkDaysPerMonth = clampedDays)
        }
        if (configResult is OperationFeedback.Error) {
            return@withLock configResult
        }
        runCatching {
            if (driverId != null) {
                val profile = vehicleProfileDao.getVehicleProfileOnce(driverId)
                if (profile != null && profile.workDaysPerMonth != clampedDays) {
                    vehicleProfileDao.upsertVehicleProfile(
                        profile.copy(
                            workDaysPerMonth = clampedDays,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
            }
            OperationFeedback.Success("Dias trabalhados no mês atualizados.")
        }.getOrElse {
            OperationFeedback.Error(
                "Não foi possível salvar os dias trabalhados: ${it.message ?: "erro de gravação"}."
            )
        }
    }

    suspend fun startJourney(
        driverId: String,
        initialOdometerKm: Double,
        dailyFixedCostBrl: Double
    ): OperationFeedback {
        val current = journeyDao.getCurrentOpenJourney(driverId)
        return when (val result = journeyStateMachine.startJourney(
            current = current,
            driverId = driverId,
            initialOdometerKm = initialOdometerKm,
            dailyFixedCostBrl = dailyFixedCostBrl
        )) {
            is JourneyTransitionResult.InvalidTransition -> OperationFeedback.Error(result.reason)
            is JourneyTransitionResult.Success -> {
                val id = journeyDao.insertJourney(result.journey)
                syncVehicleOdometer(driverId, initialOdometerKm)
                val saved = result.journey.copy(id = id)
                markBackupPending("journey_start")
                trySyncJourney(saved)
                OperationFeedback.Success("Jornada iniciada com odômetro em ${"%.1f".format(initialOdometerKm)} km.")
            }
        }
    }

    suspend fun pauseJourney(driverId: String): OperationFeedback {
        val current = journeyDao.getCurrentOpenJourney(driverId)
        return when (val result = journeyStateMachine.pauseJourney(current)) {
            is JourneyTransitionResult.InvalidTransition -> OperationFeedback.Error(result.reason)
            is JourneyTransitionResult.Success -> {
                journeyDao.updateJourney(result.journey)
                markBackupPending("journey_pause")
                trySyncJourney(result.journey)
                OperationFeedback.Success("Jornada pausada. GPS em espera até retomar.")
            }
        }
    }

    suspend fun resumeJourney(driverId: String): OperationFeedback {
        val current = journeyDao.getCurrentOpenJourney(driverId)
        return when (val result = journeyStateMachine.resumeJourney(current)) {
            is JourneyTransitionResult.InvalidTransition -> OperationFeedback.Error(result.reason)
            is JourneyTransitionResult.Success -> {
                journeyDao.updateJourney(result.journey)
                markBackupPending("journey_resume")
                trySyncJourney(result.journey)
                OperationFeedback.Success("Jornada retomada com sucesso.")
            }
        }
    }

    suspend fun finishJourney(driverId: String, finalOdometerKm: Double): OperationFeedback =
        finishJourneyWithMode(
            driverId = driverId,
            useGpsDistance = false,
            manualFinalOdometerKm = finalOdometerKm
        )

    suspend fun finishJourneyWithMode(
        driverId: String,
        useGpsDistance: Boolean,
        manualFinalOdometerKm: Double?
    ): OperationFeedback {
        val current = journeyDao.getCurrentOpenJourney(driverId)
        return when (
            val result = journeyStateMachine.finishJourneyWithMode(
                current = current,
                useGpsDistance = useGpsDistance,
                manualFinalOdometerKm = manualFinalOdometerKm
            )
        ) {
            is JourneyTransitionResult.InvalidTransition -> OperationFeedback.Error(result.reason)
            is JourneyTransitionResult.Success -> {
                journeyDao.updateJourney(result.journey)
                result.journey.endOdometerKm?.let { syncVehicleOdometer(driverId, it) }
                trySyncJourney(result.journey)
                // Fecha o "dia" na visao do app: a lista de corridas/ofertas zera
                // para o proximo turno, mas nada e apagado do banco.
                daySessionStore?.setDayViewStartMillis(
                    result.journey.endedAtMillis ?: System.currentTimeMillis()
                )
                // Fecha o dia tentando enviar tudo ao servidor; se estiver
                // offline os registros ficam pendentes e sincronizam depois.
                daySessionStore?.setPendingShiftClose(result.journey.id)
                daySessionStore?.setPendingBackup("shift_close")
                daySessionStore?.setPendingTouchedCleanup()
                backgroundScope.launch {
                    runCatching { syncMuralAndNotifications(driverId) }
                }
                val sourceLabel = if (useGpsDistance) "via GPS" else "por odômetro manual"
                OperationFeedback.Success(
                    "Jornada encerrada ($sourceLabel). Distância: ${"%.1f".format(result.journey.distanceKm)} km."
                )
            }
        }
    }

    suspend fun updateJourneyManualOdometer(
        driverId: String,
        currentOdometerKm: Double
    ): OperationFeedback {
        val current = journeyDao.getCurrentOpenJourney(driverId)
            ?: return OperationFeedback.Error("Nenhuma jornada aberta para atualizar o km manual.")
        if (currentOdometerKm < current.startOdometerKm) {
            return OperationFeedback.Error(
                "O odômetro atual deve ser maior ou igual ao inicial (${"%.1f".format(current.startOdometerKm)} km)."
            )
        }
        val manualDelta = (currentOdometerKm - current.startOdometerKm).coerceAtLeast(0.0)
        OdometerInput.validateShiftDistanceKm(manualDelta)?.let { reason ->
            return OperationFeedback.Error(reason)
        }
        journeyDao.updateJourney(
            current.copy(
                distanceKm = manualDelta,
                distanceSource = JourneyDistanceSource.ODOMETRO.name,
                syncStatus = SyncStatus.PENDING_SYNC.name
            )
        )
        syncVehicleOdometer(driverId, currentOdometerKm)
        return OperationFeedback.Success(
            "Km manual atualizado: +${"%.1f".format(manualDelta)} km (odômetro ${"%.1f".format(currentOdometerKm)} km)."
        )
    }

    /**
     * Corrige os odometros de um turno ja encerrado (ex.: dia aberto com km
     * errado). Nao apaga nada: recalcula a distancia do turno e mantem o
     * historico intacto.
     */
    suspend fun correctJourneyOdometer(
        driverId: String,
        journeyId: Long,
        startOdometerKm: Double,
        endOdometerKm: Double
    ): OperationFeedback {
        val journey = journeyDao.getJourneyById(journeyId)
            ?: return OperationFeedback.Error("Jornada não encontrada.")
        if (journey.driverId != driverId) {
            return OperationFeedback.Error("Jornada não pertence a este motorista.")
        }
        return when (
            val result = journeyStateMachine.correctFinishedJourney(
                current = journey,
                startOdometerKm = startOdometerKm,
                endOdometerKm = endOdometerKm
            )
        ) {
            is JourneyTransitionResult.InvalidTransition -> OperationFeedback.Error(result.reason)
            is JourneyTransitionResult.Success -> {
                journeyDao.updateJourney(result.journey)
                trySyncJourney(result.journey)
                OperationFeedback.Success(
                    "Turno corrigido. Distância: ${"%.1f".format(result.journey.distanceKm)} km."
                )
            }
        }
    }

    suspend fun registerExpense(
        driverId: String,
        category: ExpenseCategory,
        amountBrl: Double,
        description: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): OperationFeedback {
        if (amountBrl <= 0.0) {
            return OperationFeedback.Error("Informe um valor de gasto maior que zero.")
        }
        val openJourney = journeyDao.getCurrentOpenJourney(driverId)
        val cleanDesc = description.trim().ifBlank { category.displayName }
        expenseDao.insertExpense(
            ExpenseEntity(
                driverId = driverId,
                journeyId = openJourney?.id,
                category = category.name,
                description = cleanDesc,
                amountBrl = amountBrl,
                timestampMillis = timestampMillis,
                syncStatus = SyncStatus.PENDING_SYNC.name
            )
        )
        markBackupPending("expense")
        return OperationFeedback.Success(
            "Gasto salvo: ${category.displayName} (-R$ ${"%.2f".format(amountBrl).replace('.', ',')})."
        )
    }

    suspend fun deleteExpense(expenseId: Long): OperationFeedback {
        expenseDao.deleteExpenseById(expenseId)
        markBackupPending("expense_delete")
        return OperationFeedback.Success("Gasto removido do histórico.")
    }

    suspend fun deleteFueling(fuelingId: Long): OperationFeedback {
        fuelingDao.deleteFuelingById(fuelingId)
        markBackupPending("fueling_delete")
        return OperationFeedback.Success("Abastecimento removido do histórico.")
    }

    suspend fun registerFueling(
        driverId: String,
        liters: Double,
        totalPaid: Double,
        odometerKm: Double?,
        fuelType: String,
        stationName: String,
        timestampMillis: Long = System.currentTimeMillis(),
        isElectricCharge: Boolean = false
    ): OperationFeedback {
        if (liters <= 0.0) {
            return OperationFeedback.Error(
                if (isElectricCharge) "Informe a energia recarregada (kWh) maior que zero."
                else "Informe uma litragem maior que zero."
            )
        }
        if (totalPaid <= 0.0) return OperationFeedback.Error("Informe um valor pago maior que zero.")
        if (odometerKm != null && odometerKm < 0.0) {
            return OperationFeedback.Error("A quilometragem do odômetro não pode ser negativa.")
        }

        val currentJourney = journeyDao.getCurrentOpenJourney(driverId)
        val pricePerUnit = totalPaid / liters
        val entity = FuelingEntity(
            driverId = driverId,
            journeyId = currentJourney?.id,
            liters = liters,
            totalPaid = totalPaid,
            pricePerLiter = pricePerUnit,
            odometerKm = odometerKm,
            fuelType = fuelType.ifBlank { if (isElectricCharge) "Recarga AC (EV)" else "Gasolina Comum" },
            stationName = stationName.trim(),
            timestampMillis = timestampMillis,
            syncStatus = SyncStatus.PENDING_SYNC.name,
            isElectricCharge = isElectricCharge
        )
        val id = fuelingDao.insertFueling(entity)
        if (odometerKm != null) {
            syncVehicleOdometer(driverId, odometerKm)
        }
        markBackupPending("fueling")
        trySyncFueling(entity.copy(id = id))
        return OperationFeedback.Success(
            if (isElectricCharge) "Recarga elétrica (kWh) registrada com sucesso."
            else "Abastecimento registrado com sucesso."
        )
    }

    private suspend fun syncVehicleOdometer(driverId: String, odometerKm: Double) {
        if (odometerKm <= 0.0) return
        vehicleProfileWriteMutex.withLock {
            val existing = vehicleProfileDao.getVehicleProfileOnce(driverId)
            if (existing == null) {
                vehicleProfileDao.upsertVehicleProfile(
                    VehicleProfileEntity(
                        driverId = driverId,
                        currentOdometerKm = odometerKm,
                        // Dias da fonte canônica, nunca o padrão 26 da entidade.
                        workDaysPerMonth = overlayRobotConfigStore.getCurrent()
                            .plannedWorkDaysPerMonth.coerceIn(1, 31),
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            } else if (odometerKm > existing.currentOdometerKm) {
                vehicleProfileDao.upsertVehicleProfile(
                    existing.copy(
                        currentOdometerKm = odometerKm,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun registerRide(
        driverId: String,
        platform: RidePlatform,
        grossAmount: Double,
        platformFeeAmount: Double,
        distanceKm: Double,
        durationMinutes: Int,
        captureSource: CaptureSource,
        notes: String,
        fuelings: List<FuelingEntity>,
        vehicleProfile: VehicleProfileEntity?,
        pickupDistanceKm: Double = 0.0,
        originText: String = "",
        destinationText: String = ""
    ): OperationFeedback {
        if (grossAmount <= 0.0) return OperationFeedback.Error("Informe o valor da corrida.")
        if (platformFeeAmount < 0.0 || platformFeeAmount > grossAmount) {
            return OperationFeedback.Error("A taxa da plataforma deve estar entre R$ 0,00 e o valor bruto.")
        }
        if (distanceKm < 0.0) return OperationFeedback.Error("A distância não pode ser negativa.")
        if (durationMinutes < 0) return OperationFeedback.Error("O tempo não pode ser negativo.")

        val netPlatformAmount = grossAmount - platformFeeAmount
        val config = overlayRobotConfigStore.getCurrent()
        val rules = neighborhoodRuleDao.getRulesOnce()
        val indicators = financialEngine.calculateVehicleIndicators(
            fuelings = fuelings,
            vehicleProfile = vehicleProfile,
            fallbackFuelPricePerL = config.referenceFuelPriceBrl
        )

        val evaluation = rideEvaluationEngine.evaluateOffer(
            offer = ParsedRideOffer(
                platform = platform,
                fareBrl = netPlatformAmount,
                pickupDistanceKm = pickupDistanceKm.coerceAtLeast(0.0),
                tripDistanceKm = distanceKm.coerceAtLeast(0.0),
                durationMinutes = durationMinutes.coerceAtLeast(1),
                originText = originText,
                destinationText = destinationText
            ),
            // Aqui o valor já é o repasse líquido da plataforma; aplicar a
            // taxa de novo descontaria a mesma despesa duas vezes.
            config = config.copy(platformFeePercent = 0.0),
            fuelCostPerKmBrl = indicators.fuelCostPerKmBrl ?: 0.0,
            maintenanceCostPerKmBrl = indicators.maintenanceCostPerKmBrl +
                indicators.tireCostPerKmBrl +
                indicators.depreciationPerKmBrl,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = rules,
            fixedCostPerHourBrl = financialEngine.fixedCostPerHour(vehicleProfile, config)
        )

        val openJourney = journeyDao.getCurrentOpenJourney(driverId)

        val ride = RideEntity(
            driverId = driverId,
            journeyId = openJourney?.id,
            platform = platform.name,
            grossAmount = grossAmount,
            platformFeeAmount = platformFeeAmount,
            netPlatformAmount = netPlatformAmount,
            distanceKm = distanceKm,
            durationMinutes = durationMinutes,
            captureSource = captureSource.name,
            estimatedCostBrl = evaluation.estimatedCostBrl,
            estimatedNetProfitBrl = evaluation.estimatedNetProfitBrl,
            timestampMillis = System.currentTimeMillis(),
            notes = notes.trim(),
            syncStatus = SyncStatus.PENDING_SYNC.name,
            rideState = RideRecordState.REGISTRADA.name,
            pickupDistanceKm = pickupDistanceKm.coerceAtLeast(0.0),
            originText = originText.trim(),
            destinationText = destinationText.trim(),
            originNeighborhood = evaluation.originNeighborhood.name,
            destinationNeighborhood = evaluation.destinationNeighborhood.name,
            destinationRisk = evaluation.destinationNeighborhood.risk.name,
            qualityRating = evaluation.semaphoreGrade.name,
            autoAcceptedByRobot = false
        )
        val id = rideDao.insertRide(ride)
        appContext?.let { ctx ->
            val originSnap = ride.originText
            val destSnap = ride.destinationText.ifBlank { ride.destinationNeighborhood }
            val gradeArgb = gradeToMapColorArgb(evaluation.semaphoreGrade)
            backgroundScope.launch {
                val city = runCatching { sessionStore.getEncryptedVaultSession()?.driver?.city.orEmpty() }
                    .getOrDefault("")
                RideMapCacheManager.enqueueSnapshotGeneration(
                    context = ctx,
                    rideId = id,
                    originText = originSnap,
                    destinationText = destSnap,
                    cityHint = city,
                    gradeColorArgb = gradeArgb
                )
            }
        }
        markBackupPending("ride")
        trySyncRide(ride.copy(id = id))
        scheduleBackup(driverId, "ride")
        return OperationFeedback.Success("Corrida registrada no histórico.")
    }

    /**
     * Reavalia uma oferta SEM gravar nada: usada pelo enriquecimento por rota
     * (inDrive e afins). O card já foi exibido; quando a distância estimada
     * chega em segundo plano, o card é reexibido com a nota completa.
     */
    suspend fun evaluateOfferForCard(
        driverId: String,
        offer: ParsedRideOffer,
        mapZoneBlockReason: String? = null
    ): com.example.domain.rides.RideEvaluationResult {
        val config = overlayRobotConfigStore.getCurrent()
        val rules = neighborhoodRuleDao.getRulesOnce()
        val fuelings = fuelingDao.getFuelingsOnce(driverId)
        val vehicleProfile = vehicleProfileDao.getVehicleProfileOnce(driverId)
        val indicators = financialEngine.calculateVehicleIndicators(
            fuelings = fuelings,
            vehicleProfile = vehicleProfile,
            fallbackFuelPricePerL = config.referenceFuelPriceBrl
        )
        return rideEvaluationEngine.evaluateOffer(
            offer = offer,
            config = config,
            fuelCostPerKmBrl = indicators.fuelCostPerKmBrl ?: 0.0,
            maintenanceCostPerKmBrl = indicators.maintenanceCostPerKmBrl +
                indicators.tireCostPerKmBrl +
                indicators.depreciationPerKmBrl,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = rules,
            fixedCostPerHourBrl = financialEngine.fixedCostPerHour(vehicleProfile, config),
            mapZoneBlockReason = mapZoneBlockReason
        )
    }

    /** Registra a viagem estimada por rota na corrida já salva (tocada). */
    suspend fun applyEstimatedTripDistance(
        rideId: Long,
        tripKm: Double,
        providerNote: String
    ): OperationFeedback {
        val existing = rideDao.getRideById(rideId)
            ?: return OperationFeedback.Error("Corrida não encontrada para estimativa.")
        rideDao.updateRideTripDistance(
            rideId = rideId,
            tripKm = tripKm.coerceAtLeast(0.0),
            notes = existing.notes.take(200) + " • $providerNote"
        )
        return OperationFeedback.Success("Viagem estimada por rota aplicada.")
    }

    /**
     * Atualiza distância, tempo, custos, lucro líquido, nota e o snapshot escuro do mapa
     * para uma corrida após o cálculo Google-First + OSRM em segundo plano.
     */
    suspend fun applyFullRouteEnrichment(
        driverId: String,
        rideId: Long,
        updatedOffer: ParsedRideOffer,
        evaluation: com.example.domain.rides.RideEvaluationResult,
        providerNote: String
    ): OperationFeedback {
        val existing = rideDao.getRideById(rideId)
            ?: return OperationFeedback.Error("Corrida não encontrada para enriquecimento.")
        val baseNote = existing.notes.substringBefore(" • viagem estimada").take(200)
        rideDao.updateEnrichedRideMetrics(
            rideId = rideId,
            tripKm = updatedOffer.tripDistanceKm.coerceAtLeast(0.0),
            durationMinutes = evaluation.totalMinutes,
            estimatedCostBrl = evaluation.estimatedCostBrl,
            estimatedNetProfitBrl = evaluation.estimatedNetProfitBrl,
            qualityRating = evaluation.semaphoreGrade.name,
            notes = "$baseNote • $providerNote"
        )
        appContext?.let { ctx ->
            val gradeArgb = gradeToMapColorArgb(evaluation.semaphoreGrade)
            backgroundScope.launch {
                val city = runCatching { sessionStore.getEncryptedVaultSession()?.driver?.city.orEmpty() }
                    .getOrDefault("")
                RideMapCacheManager.enqueueSnapshotGeneration(
                    context = ctx,
                    rideId = rideId,
                    originText = updatedOffer.originText,
                    destinationText = updatedOffer.destinationText,
                    cityHint = city,
                    gradeColorArgb = gradeArgb,
                    forceRefresh = true
                )
            }
        }
        return OperationFeedback.Success("Rota e métricas enriquecidas em segundo plano.")
    }

    private fun addressesOverlapForCoalescing(a: String, b: String): Boolean {
        val ca = TextNormalizer.normalize(GoogleFirstGeocoder.cleanRawAddress(a))
        val cb = TextNormalizer.normalize(GoogleFirstGeocoder.cleanRawAddress(b))
        if (ca.isBlank() || cb.isBlank()) return ca == cb
        if (ca.contains(cb) || cb.contains(ca)) return true
        val tokensA = ca.split(Regex("[^a-z0-9]+")).filter { it.length >= 4 }.toSet()
        val tokensB = cb.split(Regex("[^a-z0-9]+")).filter { it.length >= 4 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return ca == cb
        val common = tokensA.intersect(tokensB).size
        return common >= minOf(2, minOf(tokensA.size, tokensB.size))
    }

    suspend fun processDetectedOffer(
        driverId: String,
        offer: ParsedRideOffer,
        promoteImmediatelyIfRobotAccepts: Boolean = true,
        /** Config já em memória (serviço); evita reler o DataStore por oferta. */
        configOverride: RideEvaluationConfig? = null,
        existingRideId: Long? = null,
        mapZoneBlockReason: String? = null
    ): DetectedOfferOutcome {
        val config = configOverride ?: overlayRobotConfigStore.getCurrent()
        val now = System.currentTimeMillis()
        val cached = cachedCostInputs
        val costInputs = if (
            cached != null &&
            cached.driverId == driverId &&
            now - cached.atMillis < COST_INPUTS_TTL_MS &&
            cached.fallbackFuelPriceBrl == config.referenceFuelPriceBrl &&
            cached.hoursWorkedPerDay == config.hoursWorkedPerDay &&
            cached.plannedWorkDaysPerMonth == config.plannedWorkDaysPerMonth
        ) {
            cached
        } else {
            val fuelings = fuelingDao.getFuelingsOnce(driverId)
            val vehicleProfile = vehicleProfileDao.getVehicleProfileOnce(driverId)
            CachedCostInputs(
                driverId = driverId,
                atMillis = now,
                fallbackFuelPriceBrl = config.referenceFuelPriceBrl,
                hoursWorkedPerDay = config.hoursWorkedPerDay,
                plannedWorkDaysPerMonth = config.plannedWorkDaysPerMonth,
                indicators = financialEngine.calculateVehicleIndicators(
                    fuelings = fuelings,
                    vehicleProfile = vehicleProfile,
                    fallbackFuelPricePerL = config.referenceFuelPriceBrl
                ),
                fixedCostPerHourBrl = financialEngine.fixedCostPerHour(vehicleProfile, config),
                rules = neighborhoodRuleDao.getRulesOnce()
            ).also { cachedCostInputs = it }
        }

        // A referência dinâmica saiu do caminho crítico: o classificador usa
        // faixas absolutas e a lista de Corridas calcula o comparativo quando
        // abre. Isso elimina uma consulta de 200 corridas por oferta.
        val evaluation = rideEvaluationEngine.evaluateOffer(
            offer = offer,
            config = config,
            fuelCostPerKmBrl = costInputs.indicators.fuelCostPerKmBrl ?: 0.0,
            maintenanceCostPerKmBrl = costInputs.indicators.maintenanceCostPerKmBrl +
                costInputs.indicators.tireCostPerKmBrl +
                costInputs.indicators.depreciationPerKmBrl,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = costInputs.rules,
            fixedCostPerHourBrl = costInputs.fixedCostPerHourBrl,
            mapZoneBlockReason = mapZoneBlockReason
        )

        val shouldAutoRegister = promoteImmediatelyIfRobotAccepts &&
            evaluation.autoAcceptApproved &&
            config.registrationMode == OverlayRegistrationMode.AUTO_REGISTER

        val savedState = if (shouldAutoRegister) {
            RideRecordState.REGISTRADA
        } else {
            RideRecordState.TOCADA
        }

        val coalesceTarget: RideEntity? = if (savedState == RideRecordState.TOCADA) {
            val direct = existingRideId?.takeIf { it > 0L }
                ?.let { rideDao.getRideById(it) }
                ?.takeIf { it.rideState == RideRecordState.TOCADA.name }
            direct ?: rideDao.getRecentRidesOnce(driverId, 10).firstOrNull { recent ->
                recent.rideState == RideRecordState.TOCADA.name &&
                    recent.platform == offer.platform.name &&
                    (now - recent.timestampMillis) in 0L..(4 * 60_000L) &&
                    kotlin.math.abs(recent.grossAmount - offer.fareBrl) < 0.01 &&
                    addressesOverlapForCoalescing(recent.originText, offer.originText) &&
                    addressesOverlapForCoalescing(recent.destinationText, offer.destinationText)
            }
        } else {
            null
        }

        if (coalesceTarget != null) {
            val mergedOrigin = if (offer.originText.length >= coalesceTarget.originText.length) {
                offer.originText
            } else {
                coalesceTarget.originText
            }
            val mergedDest = if (offer.destinationText.length >= coalesceTarget.destinationText.length) {
                offer.destinationText
            } else {
                coalesceTarget.destinationText
            }
            val mergedTripKm = if (offer.tripDistanceKm > 0.0) {
                offer.tripDistanceKm
            } else {
                coalesceTarget.distanceKm
            }
            val mergedDuration = if (offer.tripDistanceKm > 0.0) {
                evaluation.totalMinutes
            } else {
                maxOf(coalesceTarget.durationMinutes, evaluation.totalMinutes)
            }
            rideDao.updateDetectedOfferCoalesced(
                rideId = coalesceTarget.id,
                grossAmount = offer.fareBrl,
                netPlatformAmount = offer.fareBrl,
                pickupDistanceKm = offer.pickupDistanceKm.takeIf { it > 0.0 } ?: coalesceTarget.pickupDistanceKm,
                tripDistanceKm = mergedTripKm,
                durationMinutes = mergedDuration,
                originText = mergedOrigin,
                destinationText = mergedDest,
                originNeighborhood = evaluation.originNeighborhood.name,
                destinationNeighborhood = evaluation.destinationNeighborhood.name,
                estimatedCostBrl = evaluation.estimatedCostBrl,
                estimatedNetProfitBrl = evaluation.estimatedNetProfitBrl,
                qualityRating = evaluation.semaphoreGrade.name,
                timestampMillis = now,
                notes = evaluation.autoAcceptReason
            )
            appContext?.let { ctx ->
                val gradeArgb = gradeToMapColorArgb(evaluation.semaphoreGrade)
                backgroundScope.launch {
                    val city = runCatching { sessionStore.getEncryptedVaultSession()?.driver?.city.orEmpty() }
                        .getOrDefault("")
                    RideMapCacheManager.enqueueSnapshotGeneration(
                        context = ctx,
                        rideId = coalesceTarget.id,
                        originText = mergedOrigin,
                        destinationText = mergedDest.ifBlank { evaluation.destinationNeighborhood.name },
                        cityHint = city,
                        gradeColorArgb = gradeArgb,
                        forceRefresh = mergedOrigin != coalesceTarget.originText || mergedDest != coalesceTarget.destinationText
                    )
                }
            }
            return DetectedOfferOutcome(
                rideId = coalesceTarget.id,
                offer = offer.copy(
                    originText = mergedOrigin,
                    destinationText = mergedDest,
                    tripDistanceKm = mergedTripKm
                ),
                evaluation = evaluation,
                savedState = savedState,
                config = config
            )
        }

        val openJourney = journeyDao.getCurrentOpenJourney(driverId)
        val entity = RideEntity(
            driverId = driverId,
            journeyId = openJourney?.id,
            platform = offer.platform.name,
            grossAmount = offer.fareBrl,
            platformFeeAmount = 0.0,
            netPlatformAmount = offer.fareBrl,
            distanceKm = offer.tripDistanceKm,
            // Guarda o mesmo tempo usado na avaliação (estimado pela
            // distância), para o histórico mostrar o mesmo R$/h do card.
            durationMinutes = evaluation.totalMinutes,
            captureSource = CaptureSource.AUTO_CAPTURE.name,
            estimatedCostBrl = evaluation.estimatedCostBrl,
            estimatedNetProfitBrl = evaluation.estimatedNetProfitBrl,
            timestampMillis = now,
            notes = evaluation.autoAcceptReason,
            syncStatus = SyncStatus.PENDING_SYNC.name,
            rideState = savedState.name,
            pickupDistanceKm = offer.pickupDistanceKm,
            originText = offer.originText,
            destinationText = offer.destinationText,
            originNeighborhood = evaluation.originNeighborhood.name,
            destinationNeighborhood = evaluation.destinationNeighborhood.name,
            destinationRisk = evaluation.destinationNeighborhood.risk.name,
            qualityRating = evaluation.semaphoreGrade.name,
            autoAcceptedByRobot = shouldAutoRegister
        )
        val rideId = rideDao.insertRide(entity)
        if (savedState == RideRecordState.REGISTRADA) {
            markBackupPending("auto_ride")
        } else {
            // TOCADA também entra no próximo snapshot: se o app for
            // desinstalado com o turno aberto, ela precisa voltar.
            markBackupPending("touched_ride")
        }
        // Toda oferta detectada sobe para o painel e gera o "print" real do mapa
        // em segundo plano (baixa prioridade) para NUNCA atrasar o overlay.
        backgroundScope.launch { trySyncRide(entity.copy(id = rideId)) }
        appContext?.let { ctx ->
            val originSnap = entity.originText
            val destSnap = entity.destinationText.ifBlank { entity.destinationNeighborhood }
            val gradeArgb = gradeToMapColorArgb(evaluation.semaphoreGrade)
            backgroundScope.launch {
                val city = runCatching { sessionStore.getEncryptedVaultSession()?.driver?.city.orEmpty() }
                    .getOrDefault("")
                RideMapCacheManager.enqueueSnapshotGeneration(
                    context = ctx,
                    rideId = rideId,
                    originText = originSnap,
                    destinationText = destSnap,
                    cityHint = city,
                    gradeColorArgb = gradeArgb
                )
            }
        }
        return DetectedOfferOutcome(
            rideId = rideId,
            offer = offer,
            evaluation = evaluation,
            savedState = savedState,
            config = config
        )
    }

    private fun gradeToMapColorArgb(grade: SemaphoreGrade): Int = when (grade) {
        SemaphoreGrade.EXTRAORDINARIA, SemaphoreGrade.OTIMA -> android.graphics.Color.parseColor("#38BDF8")
        SemaphoreGrade.BOA -> android.graphics.Color.parseColor("#22C55E")
        SemaphoreGrade.MEDIA -> android.graphics.Color.parseColor("#F3CE5E")
        SemaphoreGrade.RUIM, SemaphoreGrade.CATASTROFE -> android.graphics.Color.parseColor("#EF4444")
    }

    suspend fun acceptTouchedRide(
        rideId: Long,
        autoAcceptedByRobot: Boolean = false
    ): OperationFeedback {
        val ride = rideDao.getRideById(rideId)
            ?: return OperationFeedback.Error("Corrida tocada não encontrada.")
        rideDao.promoteTouchedToRegistered(
            rideId = rideId,
            captureSource = CaptureSource.AUTO_CAPTURE.name,
            autoAccepted = autoAcceptedByRobot
        )
        markBackupPending("accepted_ride")
        scheduleBackup(ride.driverId, "accepted_ride")
        backgroundScope.launch {
            trySyncRide(
                ride.copy(
                    rideState = RideRecordState.REGISTRADA.name,
                    captureSource = CaptureSource.AUTO_CAPTURE.name,
                    autoAcceptedByRobot = autoAcceptedByRobot
                )
            )
        }
        return OperationFeedback.Success("Corrida aceita e movida para Registradas.")
    }

    suspend fun deleteRide(rideId: Long): OperationFeedback {
        // O motorista pode apagar qualquer registro local, inclusive ofertas
        // "tocadas" que entraram por engano (ex.: texto de conversa lido como
        // card). Corridas confirmadas continuam no painel para auditoria.
        val ride = rideDao.getRideById(rideId)
            ?: return OperationFeedback.Error("Corrida nao encontrada.")
        rideDao.deleteRideById(rideId)
        appContext?.let { RideMapCacheManager.deleteSnapshot(it, rideId) }
        markBackupPending("ride_delete")
        scheduleBackup(ride.driverId, "ride_delete")
        return OperationFeedback.Success("Corrida removida.")
    }

    suspend fun upsertNeighborhoodRule(
        id: Long = 0,
        name: String,
        risk: NeighborhoodRisk,
        notes: String = ""
    ): OperationFeedback {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return OperationFeedback.Error("Informe o nome do bairro.")
        }
        val normalized = TextNormalizer.normalize(cleanName)
        neighborhoodRuleDao.insertRule(
            NeighborhoodRuleEntity(
                id = id,
                name = cleanName,
                normalizedName = normalized,
                riskLevel = risk.name,
                notes = notes.trim(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        markBackupPending("neighborhood")
        return OperationFeedback.Success("Bairro \"$cleanName\" salvo como ${risk.label}.")
    }

    suspend fun deleteNeighborhoodRule(ruleId: Long): OperationFeedback {
        neighborhoodRuleDao.deleteRuleById(ruleId)
        markBackupPending("neighborhood_delete")
        return OperationFeedback.Success("Regra de bairro removida.")
    }

    suspend fun saveVehicleProfile(profile: VehicleProfileEntity): OperationFeedback =
        vehicleProfileWriteMutex.withLock {
            vehicleProfileDao.upsertVehicleProfile(
                profile.copy(updatedAtMillis = System.currentTimeMillis())
            )
            markBackupPending("vehicle")
            OperationFeedback.Success("Parâmetros do veículo atualizados.")
        }

    /**
     * Atualização parcial do veículo (Fases D+E): autosave campo a campo.
     *
     * Lê a linha atual, aplica [transform] sobre ela (`copy` de um campo só)
     * e grava de volta, tudo sob mutex — coluna vizinha nunca é zerada nem
     * sobrescrita por cópia velha. Para os custos agregados editáveis
     * (manutenção/km, pneus+desgaste/km, fixo mensal), a tela deve resolver
     * as colunas com `VehicleCostPreservation.resolve(perfilAtual, ...)`
     * dentro da transformação, preservando o detalhe legado (seguro, IPVA,
     * manutenção mensal, pneus/ano, depreciação, km mensal).
     *
     * Dias trabalhados não mudam por aqui: a fonte única é
     * [updatePlannedWorkDays]; o espelho `workDaysPerMonth` é mantido como
     * está. Sem perfil ainda, parte dos padrões da entidade com os dias da
     * configuração canônica (nunca reseta para 26 por padrão).
     */
    suspend fun updateVehicleProfilePartial(
        driverId: String,
        transform: (VehicleProfileEntity) -> VehicleProfileEntity
    ): OperationFeedback = vehicleProfileWriteMutex.withLock {
        runCatching {
            val current = vehicleProfileDao.getVehicleProfileOnce(driverId)
                ?: VehicleProfileEntity(
                    driverId = driverId,
                    workDaysPerMonth = overlayRobotConfigStore.getCurrent()
                        .plannedWorkDaysPerMonth.coerceIn(1, 31)
                )
            val next = transform(current).copy(
                driverId = driverId,
                workDaysPerMonth = current.workDaysPerMonth,
                updatedAtMillis = System.currentTimeMillis()
            )
            vehicleProfileDao.upsertVehicleProfile(next)
            markBackupPending("vehicle")
            OperationFeedback.Success("Parâmetros do veículo atualizados.")
        }.getOrElse {
            OperationFeedback.Error(
                "Não foi possível salvar o veículo: ${it.message ?: "erro de gravação"}."
            )
        }
    }

    suspend fun addMaintenanceItem(
        driverId: String,
        title: String,
        category: MaintenanceCategory,
        intervalKm: Double,
        lastServiceOdometerKm: Double,
        notes: String = ""
    ): OperationFeedback {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return OperationFeedback.Error("Informe o nome do item de manutenção.")
        if (intervalKm <= 0.0) return OperationFeedback.Error("Informe um intervalo em km maior que zero.")
        if (lastServiceOdometerKm < 0.0) return OperationFeedback.Error("Odômetro inválido.")

        maintenanceDao.insertItem(
            MaintenanceItemEntity(
                driverId = driverId,
                title = cleanTitle,
                category = category.name,
                intervalKm = intervalKm,
                lastServiceOdometerKm = lastServiceOdometerKm,
                lastServiceAtMillis = System.currentTimeMillis(),
                notes = notes.trim()
            )
        )
        return OperationFeedback.Success("Item \"$cleanTitle\" adicionado ao plano preventivo.")
    }

    suspend fun recordMaintenanceService(
        item: MaintenanceItemEntity,
        costBrl: Double,
        currentOdometerKm: Double,
        notes: String = ""
    ): OperationFeedback {
        if (currentOdometerKm < 0.0) return OperationFeedback.Error("Odômetro inválido.")
        if (costBrl < 0.0) return OperationFeedback.Error("O valor não pode ser negativo.")
        val now = System.currentTimeMillis()
        maintenanceDao.insertLog(
            MaintenanceLogEntity(
                driverId = item.driverId,
                maintenanceItemId = item.id,
                title = item.title,
                category = item.category,
                odometerKm = currentOdometerKm,
                costBrl = costBrl,
                timestampMillis = now,
                notes = notes.trim()
            )
        )
        maintenanceDao.updateItem(
            item.copy(
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceCostBrl = costBrl,
                lastServiceAtMillis = now,
                notes = notes.trim().ifBlank { item.notes }
            )
        )
        syncVehicleOdometer(item.driverId, currentOdometerKm)
        return OperationFeedback.Success("Serviço \"${item.title}\" registrado em ${"%.0f".format(currentOdometerKm)} km.")
    }

    suspend fun deleteMaintenanceItem(itemId: Long): OperationFeedback {
        maintenanceDao.deleteItemById(itemId)
        return OperationFeedback.Success("Item de manutenção removido.")
    }

    suspend fun loadSuggestedMaintenanceTemplates(
        driverId: String,
        propulsionType: VehiclePropulsionType,
        currentOdometerKm: Double
    ): OperationFeedback {
        val templates = maintenanceEngine.suggestedTemplates(
            driverId = driverId,
            currentOdometerKm = currentOdometerKm.coerceAtLeast(0.0),
            propulsionType = propulsionType
        )
        maintenanceDao.insertItems(templates)
        return OperationFeedback.Success("Plano preventivo (${propulsionType.displayName}) carregado!")
    }

    suspend fun markAllNotificationsRead(driverId: String) {
        notificationDao.markAllRead(driverId)
    }

    /**
     * Cadastra automaticamente os bairros vistos nos cards na lista de regras
     * (normalizando acentos/maiusculas). Ficam como "nao mapeado" ate o
     * motorista classificar (ex.: RUIM para o robo recusar).
     */
    private suspend fun rememberNeighborhoods(vararg names: String) {
        val existing = neighborhoodRuleDao.getRulesOnce()
            .map { it.normalizedName }
            .toHashSet()
        for (raw in names) {
            val name = raw.trim()
            if (name.isBlank()) continue
            // Filtro de sujeira: a extracao automatica enchia a lista com
            // pedacos de endereco ("RO)", "Destino R. Garibaldi", "Bairro
            // Centro") e a trava de bairro virava um catálogo de lixo.
            if (!isPlausibleNeighborhoodName(name)) continue
            val normalized = com.example.domain.rides.TextNormalizer.normalize(name)
            if (normalized.isBlank() || existing.contains(normalized)) continue
            neighborhoodRuleDao.insertRule(
                com.example.data.local.NeighborhoodRuleEntity(
                    name = name,
                    normalizedName = normalized,
                    riskLevel = com.example.domain.rides.NeighborhoodRisk.DESCONHECIDO.name
                )
            )
            existing.add(normalized)
        }
    }

    companion object {
        /** Custos do veículo revalidados no máximo a cada 60s. */
        private const val COST_INPUTS_TTL_MS = 60_000L

        /** Nomes que claramente não são bairros (fragmento de endereço). */
        val JUNK_NEIGHBORHOOD_REGEX = Regex(
            """^[^\p{L}]+$""" +
                """|[\(\)]""" +
                """|^(?:destino|embarque|bairro|cep|ro)\b""" +
                """|^(?:ji[\s-]?paran[aá]|ro|rond[oô]nia)$""" +
                """|^\d+[\s-]*$""" +
                """|[,;]""",
            RegexOption.IGNORE_CASE
        )

        fun isPlausibleNeighborhoodName(name: String): Boolean {
            val clean = name.trim()
            if (clean.length < 3 || clean.length > 40) return false
            if (!clean.any { it.isLetter() }) return false
            return !JUNK_NEIGHBORHOOD_REGEX.containsMatchIn(clean)
        }
    }

    /**
     * Limpeza única dos bairros-lixo que entraram antes do filtro
     * (fragmentos com parênteses, "Destino ...", siglas). Roda em segundo
     * plano no primeiro sync; não toca em bairro já classificado.
     */
    fun scheduleNeighborhoodJunkCleanupAsync() {
        backgroundScope.launch {
            runCatching { cleanupNeighborhoodJunk() }
        }
    }

    suspend fun cleanupNeighborhoodJunk(): Int {
        val rules = neighborhoodRuleDao.getRulesOnce()
        var removed = 0
        for (rule in rules) {
            // Bairro classificado pelo motorista nunca é apagado.
            if (rule.riskLevel != com.example.domain.rides.NeighborhoodRisk.DESCONHECIDO.name) continue
            if (!isPlausibleNeighborhoodName(rule.name)) {
                neighborhoodRuleDao.deleteRuleById(rule.id)
                removed++
            }
        }
        return removed
    }
    /** No-op: trava automática por bairro substituída por Zonas no Mapa. */
    fun rememberBairrosAsync(originText: String, destinationText: String) = Unit
    /** Recalcula o bairro das corridas antigas gravadas com a regra velha. */
    suspend fun repairRideNeighborhoods(driverId: String): Int {
        val rides = rideDao.getAllRidesOnce(driverId)
        var changed = 0
        for (ride in rides) {
            val origin = rideEvaluationEngine.extractBairro(ride.originText)
            val destination = rideEvaluationEngine.extractBairro(ride.destinationText)
            val originChanged = origin.isNotBlank() && origin != ride.originNeighborhood
            val destinationChanged = destination.isNotBlank() && destination != ride.destinationNeighborhood
            if (originChanged || destinationChanged) {
                rideDao.updateNeighborhoods(
                    ride.id,
                    if (originChanged) origin else ride.originNeighborhood,
                    if (destinationChanged) destination else ride.destinationNeighborhood
                )
                changed++
            }
        }
        return changed
    }
    /** Extracao assistida por IA (opcional/fallback). O painel guarda a chave NVIDIA. */
    suspend fun extractOfferWithAi(rawText: String): AiOfferExtractionDto? {
        val text = rawText.trim()
        if (text.length < 10) return null
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) return null
        if (!networkMonitor.hasActiveInternet()) return null
        return runCatching {
            val response = httpsClientFactory
                .createService(baseUrl)
                .extractOfferWithAi(AiOfferExtractRequestDto(text = text.take(4_000)))
            if (!response.isSuccessful) return@runCatching null
            response.body()?.takeIf { it.ok }?.extraction
        }.getOrNull()
    }

    /** Baixa as logos cadastradas no painel (usadas no overlay/historico). */
    suspend fun refreshPlatformLogos(): Boolean {
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) return false
        if (!networkMonitor.hasActiveInternet()) return false
        return runCatching {
            val response = httpsClientFactory.createService(baseUrl).getPlatformLogos()
            if (response.isSuccessful) {
                val items = response.body()?.items.orEmpty()
                PlatformLogoCache.apply(items)
                PlatformCatalog.setRemoteSpecs(
                    items.filter { it.active != 0 && it.packageName.isNotBlank() }.map { dto ->
                        PlatformSpec(
                            id = dto.id,
                            name = dto.name.ifBlank { dto.packageName },
                            platform = PlatformCatalog.inferPlatform(
                                id = dto.id,
                                packageName = dto.packageName,
                                name = dto.name
                            ),
                            packageName = dto.packageName,
                            keywords = dto.keywords.orEmpty()
                                .split('|', ',', ';')
                                .map { it.trim() }
                                .filter { it.length >= 3 },
                            defaultMode = if (dto.mode.equals("auto", ignoreCase = true)) {
                                PlatformBotMode.AUTO
                            } else {
                                PlatformBotMode.MANUAL
                            },
                            minFareBrl = dto.minFareBrl ?: 0.0,
                            maxFareBrl = dto.maxFareBrl ?: 0.0,
                            active = true
                        )
                    }
                )
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    /**
     * Envia o print (JPEG base64) da oferta detectada para o painel ADM.
     * Respeita a flag adminScreenCaptureAuthorized: se desativada, nenhum print é enviado.
     * Falhas nunca interrompem o leitor/semaforo.
     */
    suspend fun uploadScreenCapture(
        platformName: String,
        fareBrl: Double,
        totalKm: Double,
        durationMinutes: Int,
        action: String,
        reason: String,
        width: Int,
        height: Int,
        imageJpegBase64: String,
        capturedAtMillis: Long = System.currentTimeMillis()
    ): Boolean {
        // Verifica a flag de captura de prints vinda do painel ADM
        val config = overlayRobotConfigStore.getCurrent()
        if (!config.adminScreenCaptureAuthorized) return false

        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) return false
        if (!networkMonitor.hasActiveInternet()) return false
        return runCatching {
            val response = httpsClientFactory.createService(baseUrl).uploadCapture(
                CaptureUploadRequestDto(
                    platformName = platformName,
                    fareBrl = fareBrl,
                    totalKm = totalKm,
                    durationMinutes = durationMinutes,
                    action = action,
                    reason = reason,
                    capturedAtMillis = capturedAtMillis,
                    width = width,
                    height = height,
                    imageJpegBase64 = imageJpegBase64
                )
            )
            response.isSuccessful
        }.getOrDefault(false)
    }

    /**
     * Envia ao painel uma plataforma que ainda não está cadastrada. Pode ir
     * sem imagem (detecção rápida) ou com o print do card (registro visual).
     */
    suspend fun uploadPlatformCandidate(
        packageName: String,
        appLabel: String,
        rawText: String,
        fareBrl: Double,
        totalKm: Double,
        durationMinutes: Int,
        width: Int = 0,
        height: Int = 0,
        imageJpegBase64: String? = null,
        capturedAtMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) return false
        if (!networkMonitor.hasActiveInternet()) return false
        return runCatching {
            val response = httpsClientFactory.createService(baseUrl).uploadPlatformCandidate(
                PlatformCandidateUploadRequestDto(
                    packageName = packageName,
                    appLabel = appLabel,
                    rawText = rawText.take(4_000),
                    fareBrl = fareBrl,
                    totalKm = totalKm,
                    durationMinutes = durationMinutes,
                    capturedAtMillis = capturedAtMillis,
                    width = width,
                    height = height,
                    imageJpegBase64 = imageJpegBase64
                )
            )
            response.isSuccessful
        }.getOrDefault(false)
    }

    suspend fun syncMuralAndNotifications(driverId: String): OperationFeedback {
        if (!networkMonitor.hasActiveInternet()) {
            return OperationFeedback.Error("Sem conexão com a internet para sincronizar.")
        }
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return OperationFeedback.Error("Servidor HTTPS não configurado.")
        }
        return runCatching {
            val api = httpsClientFactory.createService(baseUrl)
            val push = flushPendingToServer(driverId = driverId, baseUrl = baseUrl)

            // Fase C: falha de mural/notificações (rede ou formato) nunca
            // bloqueia fechamento de turno nem backup pendente abaixo.
            var muralOk = false
            var notificationsOk = false
            runCatching {
            val muralResp = api.getMuralPosts()
            muralOk = muralResp.isSuccessful
            if (muralResp.isSuccessful) {
                val posts = muralResp.body().orEmpty().map {
                    MuralPostEntity(
                        id = it.id,
                        authorName = it.authorName,
                        authorRole = it.authorRole,
                        title = it.title,
                        content = it.content,
                        priority = it.priority,
                        publishedAtMillis = it.publishedAtMillis
                    )
                }
                if (posts.isNotEmpty()) muralDao.insertAll(posts)
            }
            }
            runCatching {
            val notifResp = api.getNotifications()
            notificationsOk = notifResp.isSuccessful
            if (notifResp.isSuccessful) {
                val items = notifResp.body().orEmpty().map {
                    NotificationEntity(
                        id = it.id,
                        driverId = driverId,
                        title = it.title,
                        body = it.body,
                        category = it.category,
                        isRead = false,
                        createdAtMillis = it.createdAtMillis
                    )
                }
                if (items.isNotEmpty()) {
                    notificationDao.insertAll(items)
                }
            }
            }
            val pendingShift = daySessionStore?.getPendingShiftClose() ?: 0L
            if (pendingShift > 0L) {
                val shift = closeShiftPackage(driverId, pendingShift)
                if (shift is OperationFeedback.Success) {
                    daySessionStore?.clearPendingShiftClose()
                }
            }
            val pendingBackup = daySessionStore?.getPendingBackup()
            if (!pendingBackup.isNullOrBlank()) {
                val backup = uploadAccountSnapshot(driverId, reason = pendingBackup)
                if (backup is OperationFeedback.Success) {
                    daySessionStore?.clearPendingBackup()
                }
            }
            // Limpeza somente quando o motorista encerrou um turno E o pacote
            // do turno + snapshot já foram confirmados. Nunca "do nada".
            val cleanupRequested = daySessionStore?.getPendingTouchedCleanup() == true
            val shiftStillPending = (daySessionStore?.getPendingShiftClose() ?: 0L) > 0L
            val backupStillPending = !daySessionStore?.getPendingBackup().isNullOrBlank()
            if (cleanupRequested && !shiftStillPending && !backupStillPending) {
                rideDao.deleteSyncedTouchedRides(driverId)
                daySessionStore?.clearPendingTouchedCleanup()
            }
            if (push.failed > 0) {
                OperationFeedback.Error(
                    "Sincronização parcial: ${push.synced} registro(s) enviados, " +
                        "${push.failed} pendente(s) continuam na fila para a próxima tentativa."
                )
            } else if (!muralOk || !notificationsOk) {
                OperationFeedback.Error(
                    "Pendências do turno enviadas, mas mural/notificações não atualizaram " +
                        "Tente novamente mais tarde."
                )
            } else if (push.synced > 0) {
                OperationFeedback.Success("Servidor sincronizado (${push.synced} registros pendentes enviados).")
            } else {
                OperationFeedback.Success("Dados sincronizados com o servidor RodaNorte.")
            }
        }.getOrElse {
            OperationFeedback.Error("Não foi possível atualizar do servidor agora. Verifique se o túnel HTTPS está ativo.")
        }
    }

    private val backupMoshi: Moshi by lazy {
        Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    }
    private val snapshotAdapter by lazy {
        backupMoshi.adapter(AccountSnapshot::class.java)
    }
    private val anyAdapter by lazy {
        backupMoshi.adapter(Any::class.java)
    }

    suspend fun buildAccountSnapshot(driverId: String): AccountSnapshot {
        val journeys = journeyDao.getAllJourneysOnce(driverId)
        // Ofertas tocadas só são limpas no encerramento do turno. Enquanto
        // houver turno aberto elas pertencem ao estado da conta e precisam
        // sobreviver a desinstalação/reinstalação.
        val shiftOpen = journeys.any {
            it.status == JourneyStatus.ACTIVE.name || it.status == JourneyStatus.PAUSED.name
        }
        val rides = rideDao.getAllRidesOnce(driverId).filter { ride ->
            ride.rideState == RideRecordState.REGISTRADA.name ||
                (shiftOpen && ride.rideState == RideRecordState.TOCADA.name)
        }
        return AccountSnapshot(
            journeys = journeys,
            rides = rides,
            fuelings = fuelingDao.getFuelingsOnce(driverId),
            expenses = expenseDao.getExpensesOnce(driverId),
            vehicleProfile = vehicleProfileDao.getVehicleProfileOnce(driverId),
            neighborhoods = neighborhoodRuleDao.getRulesOnce(),
            maintenanceItems = maintenanceDao.getItemsOnce(driverId),
            maintenanceLogs = maintenanceDao.getLogsOnce(driverId),
            config = overlayRobotConfigStore.getCurrent()
        )
    }

    /** Envia o snapshot completo; nunca remove nada local antes do 2xx. */
    suspend fun uploadAccountSnapshot(
        driverId: String,
        reason: String = "auto"
    ): OperationFeedback {
        if (!networkMonitor.hasActiveInternet()) {
            return OperationFeedback.Error("Sem internet: backup mantido localmente.")
        }
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return OperationFeedback.Error("Servidor HTTPS não configurado.")
        }
        return runCatching {
            val snapshot = buildAccountSnapshot(driverId)
            if (!snapshot.hasBackupContent()) {
                return@runCatching OperationFeedback.Error("Sem dados locais para backup.")
            }
            val json = snapshotAdapter.toJson(snapshot)
            val response = httpsClientFactory.createService(baseUrl).putAccountBackup(
                BackupUploadDto(
                    schemaVersion = snapshot.schemaVersion,
                    reason = reason,
                    clientUpdatedAt = snapshot.exportedAtMillis,
                    snapshot = json
                )
            )
            if (response.isSuccessful) {
                OperationFeedback.Success("Backup da conta enviado ao servidor.")
            } else if (response.code() == 409) {
                OperationFeedback.Error("O servidor já possui um backup mais novo.")
            } else {
                OperationFeedback.Error("Não foi possível enviar o backup (${response.code()}).")
            }
        }.getOrElse {
            OperationFeedback.Error("Falha ao enviar o backup: ${it.message ?: "erro de rede"}.")
        }
    }

    /**
     * Restaura o snapshot completo apenas quando o banco local está vazio
     * (reinstalação), para não mesclar IDs antigos e duplicar corridas.
     * Se já existe dado local, ainda tenta importar as TOCADAS do turno
     * aberto que estejam faltando.
     */
    suspend fun restoreAccountSnapshot(driverId: String): OperationFeedback {
        // Checa o banco inteiro, não só o motorista atual: evita sobrescrever
        // dados de outra conta que já usou este aparelho.
        if (rideDao.countAllRides() > 0 ||
            journeyDao.countAllJourneys() > 0 ||
            fuelingDao.countAllFuelings() > 0 ||
            expenseDao.countAllExpenses() > 0
        ) {
            // Banco já tem dados: não restaura tudo (evita duplicar), mas
            // recupera as TOCADAS do turno aberto que estejam faltando.
            return importMissingTouchedRides(driverId)
        }
        if (!networkMonitor.hasActiveInternet()) {
            return OperationFeedback.Error("Sem internet para restaurar a conta.")
        }
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return OperationFeedback.Error("Servidor HTTPS não configurado.")
        }
        return runCatching {
            val response = httpsClientFactory.createService(baseUrl).getAccountBackup()
            if (!response.isSuccessful) {
                return@runCatching if (response.code() == 404) {
                    OperationFeedback.Success("Conta nova: nenhum backup para restaurar.")
                } else {
                    OperationFeedback.Error("Não foi possível consultar o backup (${response.code()}).")
                }
            }
            val body = response.body() ?: return@runCatching OperationFeedback.Error("Backup vazio.")
            val json = body.snapshot?.let { anyAdapter.toJson(it) }
                ?: return@runCatching OperationFeedback.Error("Snapshot inválido.")
            val snapshot = snapshotAdapter.fromJson(json)
                ?: return@runCatching OperationFeedback.Error("Snapshot inválido.")

            database.withTransaction {
                snapshot.journeys.forEach { journey ->
                    journeyDao.insertJourney(journey.copy(driverId = driverId))
                }
                snapshot.rides.forEach { ride ->
                    rideDao.insertRide(ride.copy(driverId = driverId))
                }
                snapshot.fuelings.forEach { fueling ->
                    fuelingDao.insertFueling(fueling.copy(driverId = driverId))
                }
                snapshot.expenses.forEach { expense ->
                    expenseDao.insertExpense(expense.copy(driverId = driverId))
                }
                snapshot.vehicleProfile?.let { profile ->
                    vehicleProfileDao.upsertVehicleProfile(profile.copy(driverId = driverId))
                }
                snapshot.neighborhoods.forEach { rule ->
                    neighborhoodRuleDao.insertRule(rule)
                }
                snapshot.maintenanceItems.forEach { item ->
                    maintenanceDao.insertItem(item.copy(driverId = driverId))
                }
                snapshot.maintenanceLogs.forEach { log ->
                    maintenanceDao.insertLog(log.copy(driverId = driverId))
                }
            }
            snapshot.config?.let { restored ->
                // Segurança: restaurar preferências nunca pode religar o
                // auto-aceite sem uma ação explícita do motorista, nem
                // reverter a autorização de captura atual do painel.
                overlayRobotConfigStore.update { current ->
                    restored.copy(
                        autoAcceptEnabled = false,
                        adminScreenCaptureAuthorized = current.adminScreenCaptureAuthorized
                    )
                }
            }
            OperationFeedback.Success(
                "Conta restaurada: ${snapshot.rides.size} corridas, " +
                    "${snapshot.journeys.size} turnos e ${snapshot.fuelings.size} abastecimentos."
            )
        }.getOrElse {
            OperationFeedback.Error("Falha ao restaurar a conta: ${it.message ?: "erro de rede"}.")
        }
    }

    private fun rideImportKey(ride: RideEntity): String =
        "${ride.timestampMillis}|${ride.platform}|${Math.round(ride.grossAmount * 100)}"

    /**
     * Recupera do snapshot apenas as ofertas TOCADAS do turno aberto que não
     * existem localmente. Não apaga nem sobrescreve nada: usa id novo e
     * deduplica por horário + plataforma + valor. Cobre o caso de o app ter
     * sido reinstalado antes de o snapshot passar a incluir as tocadas.
     */
    private val touchedImportMutex = kotlinx.coroutines.sync.Mutex()

    suspend fun importMissingTouchedRides(driverId: String): OperationFeedback =
        touchedImportMutex.withLock { importMissingTouchedRidesInternal(driverId) }

    private suspend fun importMissingTouchedRidesInternal(driverId: String): OperationFeedback {
        val openJourney = journeyDao.getCurrentOpenJourney(driverId)
            ?: return OperationFeedback.Success("Sem turno aberto: nada a importar.")
        if (daySessionStore?.getTouchedImportJourney() == openJourney.id) {
            return OperationFeedback.Success("Ofertas tocadas deste turno já foram importadas.")
        }
        if (!networkMonitor.hasActiveInternet()) {
            return OperationFeedback.Error("Sem internet para recuperar ofertas tocadas.")
        }
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return OperationFeedback.Error("Servidor HTTPS não configurado.")
        }
        return runCatching {
            val response = httpsClientFactory.createService(baseUrl).getAccountBackup()
            if (!response.isSuccessful) {
                return@runCatching OperationFeedback.Success("Sem backup para importar.")
            }
            val body = response.body() ?: return@runCatching OperationFeedback.Error("Backup vazio.")
            val json = body.snapshot?.let { anyAdapter.toJson(it) }
                ?: return@runCatching OperationFeedback.Error("Snapshot inválido.")
            val snapshot = snapshotAdapter.fromJson(json)
                ?: return@runCatching OperationFeedback.Error("Snapshot inválido.")

            val known = rideDao.getAllRidesOnce(driverId)
                .map { rideImportKey(it) }
                .toHashSet()
            val imported = mutableListOf<RideEntity>()
            snapshot.rides.forEach { ride ->
                val isTouchedOfOpenShift =
                    ride.rideState == RideRecordState.TOCADA.name &&
                        ride.journeyId == openJourney.id
                if (!isTouchedOfOpenShift) return@forEach
                if (!known.add(rideImportKey(ride))) return@forEach
                imported += ride.copy(
                    id = 0,
                    driverId = driverId,
                    syncStatus = SyncStatus.SYNCED.name
                )
            }
            imported.forEach { rideDao.insertRide(it) }
            daySessionStore?.setTouchedImportJourney(openJourney.id)
            if (imported.isEmpty()) {
                OperationFeedback.Success("Histórico de ofertas tocadas já está completo.")
            } else {
                OperationFeedback.Success(
                    "${imported.size} ofertas tocadas recuperadas do painel."
                )
            }
        }.getOrElse {
            OperationFeedback.Error("Falha ao recuperar tocadas: ${it.message ?: "erro de rede"}.")
        }
    }

    /** Pacote imutável do turno; guarda os parâmetros financeiros usados. */
    suspend fun closeShiftPackage(
        driverId: String,
        journeyId: Long
    ): OperationFeedback {
        if (!networkMonitor.hasActiveInternet()) {
            return OperationFeedback.Error("Sem internet: pacote do turno ficará pendente.")
        }
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl)) {
            return OperationFeedback.Error("Servidor HTTPS não configurado.")
        }
        return runCatching {
            val snapshot = buildAccountSnapshot(driverId)
            val json = snapshotAdapter.toJson(snapshot)
            val journey = journeyDao.getJourneyById(journeyId)
            val rides = snapshot.rides.filter {
                it.journeyId == journeyId && it.rideState != RideRecordState.TOCADA.name
            }
            val summary = mapOf(
                "journeyId" to journeyId,
                "rides" to rides.size,
                "grossAmount" to rides.sumOf { it.grossAmount },
                "netAmount" to rides.sumOf { it.netPlatformAmount },
                "distanceKm" to rides.sumOf { it.distanceKm + it.pickupDistanceKm },
                "durationMinutes" to rides.sumOf { it.durationMinutes },
                "endedAtMillis" to (journey?.endedAtMillis ?: System.currentTimeMillis()),
                "financialConfig" to snapshot.config
            )
            val response = httpsClientFactory.createService(baseUrl).closeShift(
                ShiftCloseDto(
                    journeyLocalId = journeyId,
                    summary = summary,
                    snapshot = json
                )
            )
            if (response.isSuccessful) {
                OperationFeedback.Success("Pacote do turno salvo no servidor.")
            } else {
                OperationFeedback.Error("Falha ao salvar o turno (${response.code()}).")
            }
        }.getOrElse {
            OperationFeedback.Error("Falha ao salvar o turno: ${it.message ?: "erro de rede"}.")
        }
    }

    private data class PendingSyncOutcome(val synced: Int, val failed: Int)

    private suspend fun flushPendingToServer(driverId: String, baseUrl: String): PendingSyncOutcome {
        var synced = 0
        var failed = 0
        val api = httpsClientFactory.createService(baseUrl)

        journeyDao.getPendingSyncJourneys(driverId).forEach { journey ->
            val ok = runCatching {
                val resp = api.syncJourney(
                    JourneySyncDto(
                        localId = journey.id,
                        status = journey.status,
                        startOdometerKm = journey.startOdometerKm,
                        endOdometerKm = journey.endOdometerKm,
                        startedAtMillis = journey.startedAtMillis,
                        endedAtMillis = journey.endedAtMillis,
                        distanceKm = journey.distanceKm,
                        totalPausedMillis = journey.totalPausedMillis,
                        gpsDistanceKm = journey.gpsDistanceKm,
                        distanceSource = journey.distanceSource,
                        fixedDailyCostBrl = journey.fixedDailyCostBrl
                    )
                )
                if (resp.isSuccessful) {
                    journeyDao.updateJourney(journey.copy(syncStatus = SyncStatus.SYNCED.name))
                }
                resp.isSuccessful
            }.getOrDefault(false)
            if (ok) synced++ else failed++
        }

        fuelingDao.getPendingSyncFuelings(driverId).forEach { fueling ->
            val ok = runCatching {
                val resp = api.syncFueling(
                    FuelingSyncDto(
                        localId = fueling.id,
                        liters = fueling.liters,
                        totalPaid = fueling.totalPaid,
                        pricePerLiter = fueling.pricePerLiter,
                        odometerKm = fueling.odometerKm,
                        timestampMillis = fueling.timestampMillis,
                        isElectricCharge = fueling.isElectricCharge,
                        fuelType = fueling.fuelType,
                        stationName = fueling.stationName,
                        journeyLocalId = fueling.journeyId
                    )
                )
                if (resp.isSuccessful) {
                    fuelingDao.insertFueling(fueling.copy(syncStatus = SyncStatus.SYNCED.name))
                }
                resp.isSuccessful
            }.getOrDefault(false)
            if (ok) synced++ else failed++
        }

        rideDao.getPendingSyncRides(driverId).forEach { ride ->
            val ok = runCatching {
                val resp = api.syncRide(
                    RideSyncDto(
                        localId = ride.id,
                        journeyLocalId = ride.journeyId,
                        platform = ride.platform,
                        grossAmount = ride.grossAmount,
                        platformFeeAmount = ride.platformFeeAmount,
                        netPlatformAmount = ride.netPlatformAmount,
                        distanceKm = ride.distanceKm,
                        durationMinutes = ride.durationMinutes,
                        pickupDistanceKm = ride.pickupDistanceKm,
                        originText = ride.originText,
                        destinationText = ride.destinationText,
                        originNeighborhood = ride.originNeighborhood,
                        destinationNeighborhood = ride.destinationNeighborhood,
                        destinationRisk = ride.destinationRisk,
                        qualityRating = ride.qualityRating,
                        autoAccepted = ride.autoAcceptedByRobot,
                        estimatedCostBrl = ride.estimatedCostBrl,
                        estimatedNetProfitBrl = ride.estimatedNetProfitBrl,
                        notes = ride.notes,
                        captureSource = ride.captureSource,
                        rideState = ride.rideState,
                        timestampMillis = ride.timestampMillis
                    )
                )
                if (resp.isSuccessful) {
                    rideDao.insertRide(ride.copy(syncStatus = SyncStatus.SYNCED.name))
                }
                resp.isSuccessful
            }.getOrDefault(false)
            if (ok) synced++ else failed++
        }
        return PendingSyncOutcome(synced = synced, failed = failed)
    }

    private suspend fun trySyncJourney(journey: JourneyEntity) {
        if (journey.id <= 0L) return
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl) || !networkMonitor.hasActiveInternet()) {
            return
        }
        runCatching {
            val resp = httpsClientFactory.createService(baseUrl).syncJourney(
                JourneySyncDto(
                    localId = journey.id,
                    status = journey.status,
                    startOdometerKm = journey.startOdometerKm,
                    endOdometerKm = journey.endOdometerKm,
                    startedAtMillis = journey.startedAtMillis,
                    endedAtMillis = journey.endedAtMillis,
                    distanceKm = journey.distanceKm,
                    totalPausedMillis = journey.totalPausedMillis,
                    gpsDistanceKm = journey.gpsDistanceKm,
                    distanceSource = journey.distanceSource,
                    fixedDailyCostBrl = journey.fixedDailyCostBrl
                )
            )
            if (resp.isSuccessful) {
                journeyDao.updateJourney(journey.copy(syncStatus = SyncStatus.SYNCED.name))
            }
        }
    }

    private suspend fun trySyncFueling(fueling: FuelingEntity) {
        if (fueling.id <= 0L) return
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl) || !networkMonitor.hasActiveInternet()) {
            return
        }
        runCatching {
            val resp = httpsClientFactory.createService(baseUrl).syncFueling(
                FuelingSyncDto(
                    localId = fueling.id,
                    liters = fueling.liters,
                    totalPaid = fueling.totalPaid,
                    pricePerLiter = fueling.pricePerLiter,
                    odometerKm = fueling.odometerKm,
                    timestampMillis = fueling.timestampMillis,
                    isElectricCharge = fueling.isElectricCharge,
                    fuelType = fueling.fuelType,
                    stationName = fueling.stationName,
                    journeyLocalId = fueling.journeyId
                )
            )
            if (resp.isSuccessful) {
                fuelingDao.insertFueling(fueling.copy(syncStatus = SyncStatus.SYNCED.name))
            }
        }
    }

    private suspend fun trySyncRide(ride: RideEntity) {
        if (ride.id <= 0L) return
        val baseUrl = sessionStore.getConfiguredHttpsBaseUrl()
        if (baseUrl.isBlank() || !httpsClientFactory.isValidHttpsUrl(baseUrl) || !networkMonitor.hasActiveInternet()) {
            return
        }
        runCatching {
            val resp = httpsClientFactory.createService(baseUrl).syncRide(
                RideSyncDto(
                    localId = ride.id,
                    journeyLocalId = ride.journeyId,
                    platform = ride.platform,
                    grossAmount = ride.grossAmount,
                    platformFeeAmount = ride.platformFeeAmount,
                    netPlatformAmount = ride.netPlatformAmount,
                    distanceKm = ride.distanceKm,
                    durationMinutes = ride.durationMinutes,
                    pickupDistanceKm = ride.pickupDistanceKm,
                    originText = ride.originText,
                    destinationText = ride.destinationText,
                    originNeighborhood = ride.originNeighborhood,
                    destinationNeighborhood = ride.destinationNeighborhood,
                    destinationRisk = ride.destinationRisk,
                    qualityRating = ride.qualityRating,
                    autoAccepted = ride.autoAcceptedByRobot,
                    estimatedCostBrl = ride.estimatedCostBrl,
                    estimatedNetProfitBrl = ride.estimatedNetProfitBrl,
                    notes = ride.notes,
                    captureSource = ride.captureSource,
                    rideState = ride.rideState,
                    timestampMillis = ride.timestampMillis
                )
            )
            if (resp.isSuccessful) {
                rideDao.insertRide(ride.copy(syncStatus = SyncStatus.SYNCED.name))
            }
        }
    }
}
