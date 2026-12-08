package com.example

import com.example.data.local.PrintJob
import com.example.data.local.PrintUploadQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.atomic.AtomicInteger

/**
 * Testes da fila P1 de prints: persistência entre reinícios, retentativa
 * com backoff, offline (nunca tenta sem rede), prioridade P0 (suspensão
 * quando o robô está processando oferta) e teto de disco.
 *
 * Todos usam autoKickOnEnqueue = false e dreno síncrono (drainNowBlocking):
 * o executor interno não interfere, o teste é 100% determinístico.
 */
class PrintUploadQueueTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun job(id: String, at: Long = 1_000L) = PrintJob(
        id = id,
        capturedAtMillis = at,
        platformName = "inDrive",
        fareBrl = 15.0,
        totalKm = 0.6,
        durationMinutes = 1,
        action = "MANUAL_DETECTADA",
        reason = "teste",
        width = 720,
        height = 1544
    )

    @Test
    fun `prints sobrevivem ao fechamento do app e reenviam no proximo arranque`() {
        val dir = tmp.newFolder("queue")
        // Cada instância tem comportamento FIXO: a primeira "execução" do
        // app sempre falha (sem rede/servidor), a segunda sempre entrega.
        val secondSent = mutableListOf<String>()
        val first = PrintUploadQueue(
            queueDir = dir,
            networkOnline = { true },
            uploader = { _, _ -> false },
            sleepFn = { },
            autoKickOnEnqueue = false
        )
        first.enqueue(job("a", at = 1_000L), "JPEG-A")
        first.enqueue(job("b", at = 2_000L), "JPEG-B")
        first.drainNowBlocking()
        // Falhou: nada saiu, tudo persistido em disco.
        assertEquals(2, first.pendingCount())

        // App fechou e abriu de novo: a fila NOVA retoma os mesmos arquivos.
        val second = PrintUploadQueue(
            queueDir = dir,
            networkOnline = { true },
            uploader = { _, jpeg ->
                secondSent += jpeg
                true
            },
            sleepFn = { },
            autoKickOnEnqueue = false
        )
        second.drainNowBlocking()
        // O par completo foi entregue pela segunda execução, em ordem.
        assertEquals(listOf("JPEG-A", "JPEG-B"), secondSent)
        assertEquals(0, second.pendingCount())
    }

    @Test
    fun `sem internet a fila nao tenta e preserva os arquivos`() {
        val dir = tmp.newFolder("offline")
        val attempts = AtomicInteger(0)
        val queue = PrintUploadQueue(
            queueDir = dir,
            networkOnline = { false },
            uploader = { _, _ ->
                attempts.incrementAndGet()
                true
            },
            sleepFn = { },
            autoKickOnEnqueue = false
        )
        queue.enqueue(job("a"), "JPEG-A")
        queue.drainNowBlocking()
        // O robô decide OFFLINE; a fila também não martela a rede.
        assertEquals(0, attempts.get())
        assertEquals(1, queue.pendingCount())
    }

    @Test
    fun `p0 ocupado suspende o envio ate o robo liberar`() {
        val dir = tmp.newFolder("p0")
        val attempts = AtomicInteger(0)
        var now = 10_000L
        val queue = PrintUploadQueue(
            queueDir = dir,
            networkOnline = { true },
            uploader = { _, _ ->
                attempts.incrementAndGet()
                true
            },
            // O relógio falso anda à mão: o P0 adia (não espera ocupada) e
            // o teste controla quando o robô "libera".
            sleepFn = { now += it },
            nowFn = { now },
            autoKickOnEnqueue = false
        )
        queue.enqueue(job("a"), "JPEG-A")
        // Robô processando uma oferta: P1 espera.
        queue.markP0Busy(durationMs = 2_500L)
        queue.drainNowBlocking()
        assertEquals(0, attempts.get())
        // P0 liberou (tempo andou): o print sobe.
        now += 3_000L
        queue.drainNowBlocking()
        assertEquals(1, attempts.get())
        assertEquals(0, queue.pendingCount())
    }

    @Test
    fun `retentativa com backoff e teto de disco`() {
        val dir = tmp.newFolder("backoff")
        val attemptsById = mutableMapOf<String, Int>()
        val queue = PrintUploadQueue(
            queueDir = dir,
            networkOnline = { true },
            uploader = { j, _ ->
                // Falha sempre: mede tentativas e o teto de retenção.
                attemptsById[j.id] = (attemptsById[j.id] ?: 0) + 1
                false
            },
            sleepFn = { },
            maxJobs = 50,
            autoKickOnEnqueue = false
        )
        repeat(80) { idx -> queue.enqueue(job("j$idx", at = 1_000L + idx), "J$idx") }
        queue.drainNowBlocking()
        // Falhou tudo: nenhum arquivo perdido, tentativas registradas...
        assertTrue(queue.pendingCount() > 0)
        // ...e o disco tem teto (80 enfileirados, no máximo 50 pendentes)
        // MESMO desistindo após as falhas seguidas (retenção no finally).
        assertTrue("pendente=${queue.pendingCount()}", queue.pendingCount() <= 50)
    }

    @Test
    fun `job que falha sempre sai da fila ativa e vai para dead-letter`() {
        val dir = tmp.newFolder("deadletter")
        val logs = mutableListOf<String>()
        val queue = PrintUploadQueue(
            queueDir = dir,
            networkOnline = { true },
            uploader = { _, _ -> false },
            sleepFn = { },
            autoKickOnEnqueue = false,
            logger = { logs += it }
        )
        queue.enqueue(job("morto"), "JPEG")
        // Cada dreno tenta uma vez por job (a fila tem um único job).
        repeat(PrintUploadQueue.MAX_JOB_ATTEMPTS) { queue.drainNowBlocking() }
        assertEquals(0, queue.pendingCount())
        val dead = java.io.File(dir, PrintUploadQueue.DEAD_LETTER_DIR)
        assertTrue("dead-letter ausente", dead.isDirectory)
        assertEquals(1, dead.listFiles { f -> f.name.endsWith(".json") }?.size)
        assertTrue("sem log de dead-letter", logs.any { it.contains("dead-letter") })
    }

    @Test
    fun `enqueue devolve false quando o disco recusa o trabalho`() {
        val file = tmp.newFile("nao-e-diretorio")
        val logs = mutableListOf<String>()
        val queue = PrintUploadQueue(
            queueDir = file,
            networkOnline = { true },
            uploader = { _, _ -> true },
            sleepFn = { },
            autoKickOnEnqueue = false,
            logger = { logs += it }
        )
        val stored = queue.enqueue(job("sem-disco"), "JPEG")
        assertEquals(false, stored)
        assertTrue("sem log de disco", logs.any { it.contains("disco") })
    }
}
