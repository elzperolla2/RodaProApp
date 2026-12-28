package com.example

import com.example.data.local.RidePlatform
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationEngine
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotPlatformFilter
import com.example.domain.rides.RobotProfiles
import com.example.domain.rides.SemaphoreGrade
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Múltiplos perfis de robô: OR entre perfis, vínculo por plataforma,
 * precedência sobre a regra global, distância máxima da viagem, CRUD
 * puro, migração idêntica dos perfis atuais e round-trip do JSON/backup.
 */
class RobotProfilesTest {

    private val engine = RideEvaluationEngine()

    private fun profile(
        id: String,
        name: String,
        enabled: Boolean = true,
        platformIds: Set<String> = emptySet(),
        maxTripKm: Double? = null,
        minPerKmBrl: Double = 2.0,
        minFareBrl: Double = 5.0
    ): RobotConfig = RobotConfig(
        id = id,
        name = name,
        enabled = enabled,
        minPerKmBrl = minPerKmBrl,
        minPerHourBrl = 10.0,
        minProfitBrl = 1.0,
        minFareBrl = minFareBrl,
        maxPickupKm = 5.0,
        maxPickupMinutes = 20,
        minPassengerRating = 0.0,
        platformIds = platformIds,
        maxTripKm = maxTripKm
    )

    // R$ 36,00 em 10 km totais (1 embarque + 9 viagem): R$ 3,60/km.
    private fun offer(
        platform: RidePlatform = RidePlatform.UBER,
        platformId: String? = null,
        tripKm: Double = 9.0,
        fareBrl: Double = 36.0
    ): ParsedRideOffer = ParsedRideOffer(
        platform = platform,
        fareBrl = fareBrl,
        pickupDistanceKm = 1.0,
        tripDistanceKm = tripKm,
        durationMinutes = 30,
        originText = "Rua A",
        destinationText = "Rua B",
        platformId = platformId
    )

    private fun evaluate(
        robots: List<RobotConfig>,
        offer: ParsedRideOffer = offer(),
        platformFilters: Map<String, RobotPlatformFilter> = emptyMap()
    ) = engine.evaluateOffer(
        offer = offer,
        config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = robots,
            platformRobotFilters = platformFilters
        ),
        fuelCostPerKmBrl = 0.60,
        maintenanceCostPerKmBrl = 0.10,
        dailyFixedCostPerRideBrl = 0.0,
        neighborhoodRules = emptyList()
    )

    @Test
    fun `basta um perfil aprovar OR e o motivo nomeia quem aprovou`() {
        val strict = profile("a", "Perfil exigente", minPerKmBrl = 9.0)
        val permissive = profile("b", "Perfil da noite")
        val result = evaluate(listOf(strict, permissive))
        assertTrue(result.autoAcceptReason, result.autoAcceptApproved)
        assertEquals("b", result.robotId)
        assertTrue(result.autoAcceptReason.contains("[Perfil da noite] Aprovada"))
    }

    @Test
    fun `perfil de outra plataforma nao entra nem polui o motivo`() {
        val uberStrict = profile(
            "a", "Só Uber exigente",
            platformIds = setOf("uber"), minPerKmBrl = 9.0
        )
        val ninetyNine = profile("b", "Só 99", platformIds = setOf("99"))

        val uberOffer = evaluate(
            listOf(uberStrict, ninetyNine),
            offer(platformId = "uber")
        )
        assertFalse(uberOffer.autoAcceptApproved)
        assertTrue(uberOffer.autoAcceptReason.contains("[Só Uber exigente]"))
        assertFalse(uberOffer.autoAcceptReason, uberOffer.autoAcceptReason.contains("Só 99"))

        val ninetyNineOffer = evaluate(
            listOf(uberStrict, ninetyNine),
            offer(platform = RidePlatform.NINE_NINE, platformId = "99")
        )
        assertTrue(ninetyNineOffer.autoAcceptReason, ninetyNineOffer.autoAcceptApproved)
        assertEquals("b", ninetyNineOffer.robotId)
    }

    @Test
    fun `sem carimbo o motor usa o id canonico do enum`() {
        val ninetyNine = profile("b", "Só 99", platformIds = setOf("99"))
        val result99 = evaluate(
            listOf(ninetyNine),
            offer(platform = RidePlatform.NINE_NINE, platformId = null)
        )
        assertTrue(result99.autoAcceptReason, result99.autoAcceptApproved)

        val rapido = profile("c", "Só RápidoCar", platformIds = setOf("rapidocar"))
        val resultRapido = evaluate(
            listOf(rapido),
            offer(platform = RidePlatform.RAPIDOC, platformId = null)
        )
        assertTrue(resultRapido.autoAcceptReason, resultRapido.autoAcceptApproved)

        // Apelido gravado também resolve para o canônico.
        val alias = profile("d", "Apelido", platformIds = setOf("nine_nine"))
        assertTrue(
            evaluate(listOf(alias), offer(platform = RidePlatform.NINE_NINE))
                .autoAcceptApproved
        )
    }

    @Test
    fun `nenhum perfil elegivel recusa sem nomear perfil de outra plataforma`() {
        val only99 = profile("b", "Só 99", platformIds = setOf("99"))
        val result = evaluate(listOf(only99), offer(platformId = "uber"))
        assertFalse(result.autoAcceptApproved)
        assertFalse(result.autoAcceptReason, result.autoAcceptReason.contains("Só 99"))
        assertTrue(result.autoAcceptReason.contains("Uber"))
    }

    @Test
    fun `vinculo explicito ignora regra global e generico continua sujeito`() {
        val strictGlobal = mapOf(
            "uber" to RobotPlatformFilter(
                enabled = true,
                maxPickupKm = 5.0,
                maxPickupMinutes = 20,
                minPerKmBrl = 9.0,
                minProfitBrl = 1.0,
                minGrade = SemaphoreGrade.EXTRAORDINARIA
            )
        )
        val bound = profile("a", "Uber meu jeito", platformIds = setOf("uber"))
        val boundResult = evaluate(
            listOf(bound),
            offer(platformId = "uber"),
            platformFilters = strictGlobal
        )
        assertTrue(boundResult.autoAcceptReason, boundResult.autoAcceptApproved)

        val generic = profile("g", "Genérico")
        val genericResult = evaluate(
            listOf(generic),
            offer(platformId = "uber"),
            platformFilters = strictGlobal
        )
        assertFalse(genericResult.autoAcceptApproved)
        assertTrue(genericResult.autoAcceptReason.contains("[Genérico]"))

        // Ignorar a regra global não ignora as regras do próprio perfil.
        val boundStrictFare = bound.copy(minFareBrl = 100.0)
        val ownRules = evaluate(
            listOf(boundStrictFare),
            offer(platformId = "uber"),
            platformFilters = strictGlobal
        )
        assertFalse(ownRules.autoAcceptApproved)
        assertTrue(ownRules.autoAcceptReason.contains("abaixo do mínimo"))
    }

    @Test
    fun `distancia maxima da viagem igual passa acima recusa nomeando perfil`() {
        val capped = profile("a", "Curtas da manhã", maxTripKm = 9.0)
        assertTrue(evaluate(listOf(capped)).autoAcceptApproved)

        val above = evaluate(listOf(capped.copy(maxTripKm = 8.9)))
        assertFalse(above.autoAcceptApproved)
        assertTrue(above.autoAcceptReason, above.autoAcceptReason.contains("[Curtas da manhã]"))
        assertTrue(above.autoAcceptReason, above.autoAcceptReason.contains("viagem de 9,0 km"))
        assertTrue(above.autoAcceptReason, above.autoAcceptReason.contains("máximo"))
        assertTrue(above.autoAcceptReason, above.autoAcceptReason.contains("8,9 km"))

        // O teto é da viagem, não do total: embarque não entra na conta.
        val tripOnly = evaluate(
            listOf(profile("a", "Curtas", maxTripKm = 9.5)),
            offer(tripKm = 9.0)
        )
        assertTrue(tripOnly.autoAcceptReason, tripOnly.autoAcceptApproved)
    }

    @Test
    fun `teto de viagem ausente ou invalido nao limita`() {
        val longOffer = offer(tripKm = 40.0, fareBrl = 160.0)
        assertTrue(evaluate(listOf(profile("a", "Sem teto")), longOffer).autoAcceptApproved)
        assertTrue(
            evaluate(listOf(profile("a", "Zero", maxTripKm = 0.0)), longOffer)
                .autoAcceptApproved
        )
        assertTrue(
            evaluate(listOf(profile("a", "Negativo", maxTripKm = -5.0)), longOffer)
                .autoAcceptApproved
        )
        assertTrue(
            evaluate(listOf(profile("a", "NaN", maxTripKm = Double.NaN)), longOffer)
                .autoAcceptApproved
        )
    }

    @Test
    fun `migracao dos perfis atuais e identica sem colapsar o segundo`() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val type = Types.newParameterizedType(List::class.java, RobotConfig::class.java)
        val adapter = moshi.adapter<List<RobotConfig>>(type)
        // JSON gravado antes dos múltiplos perfis: sem platformIds/maxTripKm.
        val oldJson = """
            [{"id":"robot_short","name":"Robô 1 - Corridas Curtas","enabled":true,
              "minPerKmBrl":2.2,"minPerHourBrl":40.0,"minProfitBrl":5.0,
              "minFareBrl":10.0,"maxPickupKm":3.5,"maxPickupMinutes":10,
              "minPassengerRating":4.5,"blockBadNeighborhood":true,
              "blockUnknownNeighborhood":false,"requireCompleteOfferData":true,
              "requireExactCardRead":true,"useCustomFilters":false,
              "customMinPerKmBrl":2.5,"customMinPerHourBrl":45.0,
              "customMinProfitBrl":8.0,"customMaxPickupKm":2.0,
              "customMaxPickupMinutes":8,"minAcceptGrade":null},
             {"id":"robot_long","name":"Robô 2 - Corridas Longas","enabled":false,
              "minPerKmBrl":1.8,"minPerHourBrl":35.0,"minProfitBrl":3.0,
              "minFareBrl":5.0,"maxPickupKm":4.0,"maxPickupMinutes":12,
              "minPassengerRating":4.5,"blockBadNeighborhood":true,
              "blockUnknownNeighborhood":false,"requireCompleteOfferData":true,
              "requireExactCardRead":true,"useCustomFilters":false,
              "customMinPerKmBrl":2.0,"customMinPerHourBrl":40.0,
              "customMinProfitBrl":8.0,"customMaxPickupKm":3.0,
              "customMaxPickupMinutes":10,"minAcceptGrade":null}]
        """.trimIndent()
        val migrated = RobotProfiles.sanitize(adapter.fromJson(oldJson)!!)
        assertEquals(2, migrated.size)
        assertEquals("robot_short", migrated[0].id)
        assertEquals("Robô 1 - Corridas Curtas", migrated[0].name)
        assertTrue(migrated[0].enabled)
        assertEquals("robot_long", migrated[1].id)
        assertEquals("Robô 2 - Corridas Longas", migrated[1].name)
        assertFalse(migrated[1].enabled)
        migrated.forEach { robot ->
            assertTrue(robot.platformIds.isEmpty())
            assertNull(robot.maxTripKm)
        }
        // Genérico sem teto avalia qualquer plataforma, como antes.
        val result = evaluate(migrated, offer(platformId = "indrive"))
        assertTrue(result.autoAcceptReason, result.autoAcceptApproved)
        assertEquals("robot_short", result.robotId)
    }

    @Test
    fun `round trip json preserva vinculo e teto e backup antigo continua legivel`() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val type = Types.newParameterizedType(List::class.java, RobotConfig::class.java)
        val adapter = moshi.adapter<List<RobotConfig>>(type)
        val robots = listOf(
            profile("a", "Uber curtas", platformIds = setOf("uber", "99"), maxTripKm = 12.5),
            profile("b", "Genérico")
        )
        val restored = adapter.fromJson(adapter.toJson(robots))!!
        assertEquals(setOf("uber", "99"), restored[0].platformIds)
        assertEquals(12.5, restored[0].maxTripKm!!, 0.001)
        assertTrue(restored[1].platformIds.isEmpty())
        assertNull(restored[1].maxTripKm)
    }

    @Test
    fun `criar nasce desligado generico sem teto com nome e id unicos`() {
        val (list1, created1) = RobotProfiles.create(emptyList()) { "id-1" }
        assertEquals(1, list1.size)
        assertFalse(created1!!.enabled)
        assertTrue(created1.platformIds.isEmpty())
        assertNull(created1.maxTripKm)
        assertEquals("Novo robô", created1.name)

        var next = 1
        val (list2, created2) = RobotProfiles.create(list1) { "id-${++next}" }
        assertEquals(2, list2.size)
        assertEquals("Novo robô 2", created2!!.name)
        assertEquals(2, list2.map { it.id }.toSet().size)

        // Gerador que repete id existente não cria duplicado.
        val ids = ArrayDeque(listOf("id-1", "id-2", "id-3"))
        val (_, created3) = RobotProfiles.create(list2) { ids.removeFirst() }
        assertEquals("id-3", created3!!.id)
    }

    @Test
    fun `teto de dez perfis bloqueia criar e duplicar`() {
        val ten = (1..10).map { profile("id-$it", "Perfil $it", enabled = false) }
        assertFalse(RobotProfiles.canAdd(ten))
        val (afterCreate, created) = RobotProfiles.create(ten)
        assertNull(created)
        assertEquals(ten, afterCreate)
        val (afterDuplicate, copy) = RobotProfiles.duplicate(ten, "id-1")
        assertNull(copy)
        assertEquals(ten, afterDuplicate)
    }

    @Test
    fun `duplicar nasce desligado com mesmas regras depois da origem`() {
        val source = profile(
            "a", "Uber curtas",
            platformIds = setOf("uber"), maxTripKm = 10.0
        )
        val other = profile("b", "Outro")
        val (list, copy) = RobotProfiles.duplicate(listOf(source, other), "a") { "copy-1" }
        assertEquals(listOf("a", "copy-1", "b"), list.map { it.id })
        assertFalse(copy!!.enabled)
        assertEquals("Uber curtas (cópia)", copy.name)
        assertEquals(setOf("uber"), copy.platformIds)
        assertEquals(10.0, copy.maxTripKm!!, 0.001)
        assertEquals(source.minPerKmBrl, copy.minPerKmBrl, 0.001)
    }

    @Test
    fun `editar preserva id e ordem e normaliza vinculo e teto`() {
        val robots = listOf(profile("a", "Um"), profile("b", "Dois"))
        val edited = RobotProfiles.update(robots, "b") {
            it.copy(
                id = "tentou-trocar",
                name = "  Dois da noite  ",
                platformIds = setOf(" Uber ", "nine_nine", "uber", ""),
                maxTripKm = -3.0
            )
        }
        assertEquals(listOf("a", "b"), edited.map { it.id })
        assertEquals("Dois da noite", edited[1].name)
        assertEquals(setOf("uber", "99"), edited[1].platformIds)
        assertNull(edited[1].maxTripKm)

        val blankName = RobotProfiles.update(edited, "b") { it.copy(name = "   ") }
        assertEquals("Dois da noite", blankName[1].name)
    }

    @Test
    fun `excluir remove so o perfil escolhido`() {
        val robots = listOf(profile("a", "Um"), profile("b", "Dois"))
        assertEquals(listOf("b"), RobotProfiles.remove(robots, "a").map { it.id })
        assertEquals(robots, RobotProfiles.remove(robots, "inexistente"))
    }

    @Test
    fun `saneamento deduplica id garante nome e faixas sem descartar perfis`() {
        val dirty = listOf(
            profile("a", "  Um  ").copy(minPerKmBrl = 999.0, maxPickupKm = 0.0),
            profile("a", "").copy(platformIds = setOf("UBER", "uber")),
            profile("", "Três").copy(maxTripKm = Double.POSITIVE_INFINITY)
        )
        var generated = 0
        val clean = RobotProfiles.sanitize(dirty) { "gerado-${++generated}" }
        assertEquals(3, clean.size)
        assertEquals(3, clean.map { it.id }.toSet().size)
        assertEquals("a", clean[0].id)
        assertEquals("Um", clean[0].name)
        assertEquals(20.0, clean[0].minPerKmBrl, 0.001)
        assertEquals(0.1, clean[0].maxPickupKm, 0.001)
        assertTrue(clean[1].name.isNotBlank())
        assertEquals(setOf("uber"), clean[1].platformIds)
        assertNull(clean[2].maxTripKm)

        // Acima do teto de criação a leitura preserva (não perde perfil).
        val twelve = (1..12).map { profile("id-$it", "Perfil $it", enabled = false) }
        assertEquals(12, RobotProfiles.sanitize(twelve).size)
    }
}
