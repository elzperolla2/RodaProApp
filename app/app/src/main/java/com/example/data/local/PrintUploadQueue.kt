package com.example.data.local

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Fila PERSISTENTE de prints para o painel (prioridade P1).
 *
 * Regra de ouro do RodaNorte: detecção, avaliação e card são P0 e nunca
 * esperam rede. O print é capturado no fluxo prioritário (é parte do
 * registro da oferta), mas o UPLOAD sai dele: o JPEG é gravado em disco e
 * enviando por uma thread única de baixa prioridade, com retentativa e
 * backoff. Se o app fechar no meio, os arquivos continuam lá e o envio
 * retoma no próximo arranque/kick.
 *
 * - Sem internet: não tenta; espera o próximo kick (rede voltou, nova
 *   oferta, ciclo de 5 min, service connect).
 * - Sob carga: enquanto o P0 está processando uma oferta (`markP0Busy`),
 *   a drenagem espera educadamente antes de enviar.
 * - Concorrência: exatamente UMA thread "rn-print-upload" com prioridade
 *   MÍNIMA — uploads nunca competem entre si nem com o leitor.
 * - Disco: no máximo `maxJobs` pendentes; os mais antigos são descartados.
 */
@Serializable
data class PrintJob(
    val id: String,
    val capturedAtMillis: Long,
    val platformName: String,
    val fareBrl: Double,
    val totalKm: Double,
    val durationMinutes: Int,
    val action: String,
    val reason: String,
    val width: Int,
    val height: Int,
    val candidatePackage: String? = null,
    val candidateAppLabel: String? = null,
    val candidateRawText: String? = null,
    val attempts: Int = 0
)

class PrintUploadQueue(
    private val queueDir: File,
    private val networkOnline: () -> Boolean,
    private val uploader: suspend (PrintJob, String) -> Boolean,
    private val sleepFn: (Long) -> Unit = { Thread.sleep(it) },
    private val nowFn: () -> Long = System::currentTimeMillis,
    private val maxJobs: Int = 200,
    /** Testes desligam: dreno síncrono sem o executor interferindo. */
    private val autoKickOnEnqueue: Boolean = true,
    /** Diagnóstico: recebe avisos de descarte/falha sem acoplar a fila ao Log. */
    private val logger: (String) -> Unit = {}
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val drainScheduled = AtomicBoolean(false)
    /** Exclusão mútua: nunca dois drenos sobre os mesmos arquivos. */
    private val drainRunning = AtomicBoolean(false)

    /** Thread ÚNICA de baixa prioridade: P1 nunca compete com P0. */
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "rn-print-upload").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }

    /** Serviço marca aqui enquanto processa uma oferta (P0 primeiro). */
    @Volatile
    var p0BusyUntil: Long = 0L

    /**
     * Grava o print em disco e agenda a drenagem.
     *
     * @return false quando o disco recusou o trabalho (sem espaço/permissão).
     * O chamador P0 não deve falhar por isso, mas precisa saber para logar.
     */
    fun enqueue(job: PrintJob, jpegBase64: String): Boolean {
        val stored = runCatching {
            if (!queueDir.exists()) queueDir.mkdirs()
            val jpg = File(queueDir, jobFileName(job, "jpg"))
            val meta = File(queueDir, jobFileName(job, "json"))
            jpg.writeText(jpegBase64)
            meta.writeText(json.encodeToString(PrintJob.serializer(), job))
        }.isSuccess
        if (!stored) {
            logger("falha ao gravar print ${job.id} no disco; captura descartada")
        }
        if (autoKickOnEnqueue) kickDrain()
        return stored
    }

    /** P0 em atividade: a fila de prints espera antes de enviar. */
    fun markP0Busy(durationMs: Long = 2_500L) {
        p0BusyUntil = nowFn() + durationMs
    }

    fun kickDrain() {
        if (drainScheduled.getAndSet(true)) return
        runCatching {
            executor.execute {
                drainScheduled.set(false)
                drainNowBlocking()
            }
        }
    }

    /**
     * Drena a fila na thread chamada. É o corpo real do envio; kickDrain
     * apenas o agenda. Visível para testes.
     *
     * Regras:
     * - nunca dois drenos ao mesmo tempo (guarda atômica);
     * - TODO caminho de saída (sucesso, offline, desistiu após falhas)
     *   passa pela retenção de disco no `finally`.
     */
    fun drainNowBlocking() {
        if (!drainRunning.compareAndSet(false, true)) return
        try {
            drainInternal()
        } finally {
            runCatching { enforceRetention() }
            drainRunning.set(false)
        }
    }

    private fun drainInternal() {
        val jobs = listJobs()
        if (jobs.isEmpty()) return
        // Regra 7: P0 primeiro. O robô está lendo/avaliando uma oferta? A
        // drenagem NÃO espera ocupada (nada de polling): adia e sai. O
        // print fica em disco e o próximo kick (rede, nova oferta, ciclo de
        // 5 min) envia. A thread de upload nem acorda durante o P0.
        if (nowFn() < p0BusyUntil) return
        var consecutiveFailures = 0
        for ((meta, jpg, job) in jobs) {
            if (!networkOnline()) {
                // Sem internet não tenta: a decisão do robô nunca dependeu
                // de rede e o upload também não vai depender agora.
                return
            }
            val jpeg = runCatching { jpg.readText() }.getOrNull()
            if (jpeg.isNullOrBlank()) {
                // Print corrompido/sem corpo: descarta o par para não travar
                // a fila para sempre.
                runCatching { meta.delete(); jpg.delete() }
                logger("print ${job.id} sem corpo legível; descartado")
                continue
            }
            val ok = runBlocking {
                runCatching { uploader(job, jpeg) }.getOrDefault(false)
            }
            if (ok) {
                runCatching { meta.delete(); jpg.delete() }
                consecutiveFailures = 0
            } else {
                consecutiveFailures++
                val attempts = job.attempts + 1
                if (attempts >= MAX_JOB_ATTEMPTS) {
                    // Dead-letter: guarda só o metadado (sem JPEG) para
                    // diagnóstico e libera o disco. A corrida em si fica no
                    // banco local e não depende do print.
                    moveToDeadLetter(meta, jpg, job.copy(attempts = attempts))
                    logger("print ${job.id} falhou $attempts vezes; movido para dead-letter")
                    consecutiveFailures = 0
                    continue
                }
                runCatching {
                    meta.writeText(
                        json.encodeToString(PrintJob.serializer(), job.copy(attempts = attempts))
                    )
                }
                if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                    // Backoff longo: espera o próximo kick (rede, nova
                    // oferta ou ciclo de 5 min) em vez de martelar o túnel.
                    return
                }
                sleepFn(backoffMs(attempts))
            }
        }
    }

    fun pendingCount(): Int = runCatching { listJobs().size }.getOrDefault(0)

    private fun listJobs(): List<Triple<File, File, PrintJob>> {
        val metas = runCatching {
            queueDir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        }.getOrDefault(emptyArray())
        return metas
            .mapNotNull { meta ->
                val job = runCatching {
                    json.decodeFromString(PrintJob.serializer(), meta.readText())
                }.getOrNull()
                if (job == null) {
                    runCatching { meta.delete() }
                    return@mapNotNull null
                }
                val jpg = File(queueDir, meta.name.removeSuffix(".json") + ".jpg")
                Triple(meta, jpg, job)
            }
            .sortedBy { it.third.capturedAtMillis }
    }

    /** Disco não cresce sem limite: mantém no máximo `maxJobs` pendentes. */
    private fun enforceRetention() {
        val jobs = listJobs()
        if (jobs.size <= maxJobs) return
        val dropped = jobs.size - maxJobs
        jobs.take(dropped).forEach { (meta, jpg, _) ->
            runCatching { meta.delete(); jpg.delete() }
        }
        logger("retenção da fila de prints: $dropped job(s) antigo(s) descartado(s)")
        pruneDeadLetter()
    }

    private fun moveToDeadLetter(meta: File, jpg: File, job: PrintJob) {
        runCatching {
            val deadDir = File(queueDir, DEAD_LETTER_DIR)
            if (!deadDir.exists()) deadDir.mkdirs()
            File(deadDir, jobFileName(job, "json")).writeText(
                json.encodeToString(PrintJob.serializer(), job)
            )
            meta.delete()
            jpg.delete()
        }
        pruneDeadLetter()
    }

    /** Metadados de dead-letter são diagnóstico: mantém os mais recentes. */
    private fun pruneDeadLetter() {
        runCatching {
            val deadDir = File(queueDir, DEAD_LETTER_DIR)
            val files = deadDir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
            if (files.size <= MAX_DEAD_LETTER) return
            files.sortedBy { it.name }
                .take(files.size - MAX_DEAD_LETTER)
                .forEach { it.delete() }
        }
    }

    private fun jobFileName(job: PrintJob, ext: String): String =
        "${job.capturedAtMillis}-${job.id}.$ext"

    private fun backoffMs(attempts: Int): Long {
        val shift = (attempts - 1).coerceIn(0, 4)
        return (5_000L shl shift).coerceAtMost(60_000L)
    }

    companion object {
        const val MAX_CONSECUTIVE_FAILURES = 3
        /** Após este total de tentativas o job sai da fila ativa. */
        const val MAX_JOB_ATTEMPTS = 12
        const val DEAD_LETTER_DIR = "dead-letter"
        const val MAX_DEAD_LETTER = 100
    }
}
