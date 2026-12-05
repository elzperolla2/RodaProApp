package com.example.domain.rides

import com.example.data.local.RidePlatform

enum class PlatformBotMode(val label: String) {
    AUTO("Auto"),
    MANUAL("Manual")
}

data class PlatformSpec(
    val id: String,
    val name: String,
    val platform: RidePlatform,
    val packageName: String,
    val keywords: List<String>,
    val defaultMode: PlatformBotMode,
    val minFareBrl: Double = 0.0,
    val maxFareBrl: Double = 0.0,
    val active: Boolean = true
) {
    fun ownsPackage(pkg: String?): Boolean {
        if (!active || pkg.isNullOrBlank()) return false
        val lowerPkg = pkg.trim().lowercase()
        val lowerTarget = packageName.trim().lowercase()
        if (lowerTarget.isNotBlank()) {
            if (lowerPkg == lowerTarget || lowerPkg.startsWith("$lowerTarget.")) {
                return true
            }
        }
        return keywords.any { kw ->
            val clean = kw.trim().lowercase()
            clean.length >= 3 && lowerPkg.contains(clean)
        }
    }
}

object PlatformCatalog {
    val defaultSpecs: List<PlatformSpec> = listOf(
        PlatformSpec(
            id = "uber",
            name = "Uber",
            platform = RidePlatform.UBER,
            packageName = "com.ubercab.driver",
            keywords = listOf("uber", "ubercab"),
            defaultMode = PlatformBotMode.MANUAL
        ),
        PlatformSpec(
            id = "99",
            name = "99 Motorista",
            platform = RidePlatform.NINE_NINE,
            packageName = "com.taxis99",
            keywords = listOf("taxis99", "didi", "didiglobal", "99pop", "99app"),
            defaultMode = PlatformBotMode.MANUAL
        ),
        PlatformSpec(
            id = "indrive",
            name = "inDrive",
            platform = RidePlatform.INDRIVE,
            packageName = "sinet.startup.inDriver",
            keywords = listOf("indrive", "indriver"),
            defaultMode = PlatformBotMode.MANUAL
        ),
        PlatformSpec(
            id = "lamove",
            name = "La Move",
            platform = RidePlatform.LAMOVE,
            packageName = "br.com.lamover.taxi.drivermachine",
            keywords = listOf("la move", "lamove", "lamover"),
            defaultMode = PlatformBotMode.MANUAL
        ),
        PlatformSpec(
            id = "rapidocar",
            name = "RápidoCar",
            platform = RidePlatform.RAPIDOC,
            packageName = "br.com.devbase.rapidocar.prestador",
            keywords = listOf("rapidocar", "rapido car", "rapidoc"),
            defaultMode = PlatformBotMode.AUTO
        ),
        PlatformSpec(
            id = "urban66",
            name = "Urban66",
            platform = RidePlatform.URBAN66,
            packageName = "br.com.urban66.taxi.drivermachine",
            keywords = listOf("urban66", "urban 66"),
            defaultMode = PlatformBotMode.MANUAL
        )
    )

    /**
     * Plataformas cadastradas no painel. O app sincroniza esta lista em
     * [setRemoteSpecs]; assim o ADM pode cadastrar um app novo sem atualizar o APK.
     */
    @Volatile
    private var remoteSpecs: List<PlatformSpec> = emptyList()

    val allSpecs: List<PlatformSpec>
        get() = (defaultSpecs + remoteSpecs).distinctBy { it.id }

    fun setRemoteSpecs(specs: List<PlatformSpec>) {
        remoteSpecs = specs.filter { it.active && it.packageName.isNotBlank() }
    }

    fun forPackage(pkg: String?): PlatformSpec? {
        if (pkg.isNullOrBlank()) return null
        return allSpecs.firstOrNull { it.ownsPackage(pkg) }
    }

    /**
     * Resolve pelo nome do app quando o package mudou de versao para versao.
     * Evita "plataforma nao aparece" quando o APK da plataforma muda o id.
     */
    fun forAppLabel(label: String?): PlatformSpec? {
        if (label.isNullOrBlank()) return null
        val normalized = TextNormalizer.normalize(label)
        if (normalized.isBlank()) return null
        return allSpecs.firstOrNull { spec ->
            val name = TextNormalizer.normalize(spec.name)
            name.isNotBlank() && normalized.contains(name)
        } ?: allSpecs.firstOrNull { spec ->
            spec.keywords.any { kw ->
                val clean = TextNormalizer.normalize(kw)
                clean.length >= 4 && normalized.contains(clean)
            }
        }
    }

    fun forId(id: String?): PlatformSpec? {
        if (id.isNullOrBlank()) return null
        val norm = id.trim().lowercase()
        return allSpecs.firstOrNull { it.id == norm }
    }

    fun forPlatform(platform: RidePlatform): PlatformSpec? =
        allSpecs.firstOrNull { it.platform == platform }

    fun effectiveMode(
        spec: PlatformSpec,
        overrides: Map<String, PlatformBotMode>
    ): PlatformBotMode = overrides[spec.id] ?: spec.defaultMode

    fun parseOverrides(raw: String?): Map<String, PlatformBotMode> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, PlatformBotMode>()
        raw.split(",").forEach { entry ->
            val parts = entry.split(":").map { it.trim() }
            if (parts.size == 2) {
                val id = parts[0].lowercase()
                val mode = runCatching { PlatformBotMode.valueOf(parts[1].uppercase()) }.getOrNull()
                if (id.isNotBlank() && mode != null) {
                    result[id] = mode
                }
            }
        }
        return result
    }

    fun serializeOverrides(overrides: Map<String, PlatformBotMode>): String =
        overrides.entries.joinToString(",") { "${it.key}:${it.value.name}" }
}
