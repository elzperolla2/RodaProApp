package com.example.core.time

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Helper centralizado e thread-safe de data/hora/fuso para todo o domínio financeiro.
 *
 * Por padrão preserva o fuso efetivo atual do aparelho (`TimeZone.getDefault()`),
 * sem travar ainda em `America/Porto_Velho` até decisão explícita do usuário.
 */
object RodaTime {

    val ptBr: Locale = Locale("pt", "BR")

    /**
     * Fuso horário ativo para virada de dia, início de mês, heatmaps e formatação.
     * Pode ser alterado centralmente (ex.: `TimeZone.getTimeZone("America/Porto_Velho")`)
     * sem espalhar `Calendar.getInstance()` pelo código.
     */
    @Volatile
    var activeTimeZone: TimeZone = TimeZone.getDefault()

    private val dateTimeFmt = ThreadLocal<SimpleDateFormat>()
    private val timeOnlyFmt = ThreadLocal<SimpleDateFormat>()
    private val timeWithSecondsFmt = ThreadLocal<SimpleDateFormat>()
    private val dateOnlyFmt = ThreadLocal<SimpleDateFormat>()
    private val dayMonthFmt = ThreadLocal<SimpleDateFormat>()
    private val fullDateFmt = ThreadLocal<SimpleDateFormat>()
    private val monthYearFmt = ThreadLocal<SimpleDateFormat>()
    private val isoDayKeyFmt = ThreadLocal<SimpleDateFormat>()

    private fun calendar(millis: Long): Calendar = Calendar.getInstance(activeTimeZone).apply {
        timeInMillis = millis
    }

    private fun threadLocalFormat(
        holder: ThreadLocal<SimpleDateFormat>,
        pattern: String
    ): SimpleDateFormat {
        val currentTz = activeTimeZone
        val existing = holder.get()
        if (existing != null && existing.timeZone.id == currentTz.id) {
            return existing
        }
        return SimpleDateFormat(pattern, ptBr).apply {
            timeZone = currentTz
            holder.set(this)
        }
    }

    fun startOfDayMillis(millis: Long): Long = calendar(millis).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun startOfMonthMillis(millis: Long, monthOffset: Int = 0): Long = calendar(millis).apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (monthOffset != 0) {
            add(Calendar.MONTH, monthOffset)
        }
    }.timeInMillis

    fun year(millis: Long): Int = calendar(millis).get(Calendar.YEAR)

    fun monthZeroBased(millis: Long): Int = calendar(millis).get(Calendar.MONTH)

    fun dayOfMonth(millis: Long): Int = calendar(millis).get(Calendar.DAY_OF_MONTH)

    fun daysInMonth(millis: Long, monthOffset: Int = 0): Int = calendar(millis).apply {
        set(Calendar.DAY_OF_MONTH, 1)
        if (monthOffset != 0) {
            add(Calendar.MONTH, monthOffset)
        }
    }.getActualMaximum(Calendar.DAY_OF_MONTH)

    fun firstDaySundayOffset(millis: Long, monthOffset: Int = 0): Int = calendar(millis).apply {
        set(Calendar.DAY_OF_MONTH, 1)
        if (monthOffset != 0) {
            add(Calendar.MONTH, monthOffset)
        }
    }.let { (it.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6) }

    fun hourOfDay(millis: Long): Int = calendar(millis).get(Calendar.HOUR_OF_DAY)

    /** Segunda-feira = 0 .. Domingo = 6. */
    fun dayOfWeekMondayZero(millis: Long): Int = when (calendar(millis).get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        else -> 6
    }

    /** Chave estável de dia incluindo ano ("yyyy-MM-dd") para evitar colisão entre anos. */
    fun dayKey(millis: Long): String =
        threadLocalFormat(isoDayKeyFmt, "yyyy-MM-dd").format(Date(millis))

    fun formatDayMonth(millis: Long): String =
        threadLocalFormat(dayMonthFmt, "dd/MM").format(Date(millis))

    fun formatDateTime(millis: Long): String =
        threadLocalFormat(dateTimeFmt, "dd/MM/yyyy • HH:mm").format(Date(millis))

    fun formatTimeOnly(millis: Long): String =
        threadLocalFormat(timeOnlyFmt, "HH:mm").format(Date(millis))

    fun formatTimeWithSeconds(millis: Long): String =
        threadLocalFormat(timeWithSecondsFmt, "HH:mm:ss").format(Date(millis))

    fun formatDateOnly(millis: Long): String =
        threadLocalFormat(dateOnlyFmt, "dd/MM/yyyy").format(Date(millis))

    fun formatFullDate(millis: Long): String =
        threadLocalFormat(fullDateFmt, "dd 'de' MMMM 'de' yyyy").format(Date(millis))

    fun formatMonthYear(millis: Long): String =
        threadLocalFormat(monthYearFmt, "MMMM yyyy")
            .format(Date(millis))
            .replaceFirstChar { it.titlecase(ptBr) }

    /**
     * Calcula o início de um período móvel (dias corridos anteriores ou início do dia atual).
     */
    fun rollingDaysStartMillis(days: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        val dayStart = startOfDayMillis(nowMillis)
        return if (days <= 1) {
            dayStart
        } else {
            calendar(dayStart).apply { add(Calendar.DAY_OF_YEAR, -(days - 1)) }.timeInMillis
        }
    }

    fun addDaysMillis(startMillis: Long, days: Int): Long =
        calendar(startMillis).apply { add(Calendar.DAY_OF_YEAR, days) }.timeInMillis

    fun addMonthsMillis(startMillis: Long, months: Int): Long =
        calendar(startMillis).apply { add(Calendar.MONTH, months) }.timeInMillis

    fun dayMillisAt(monthStartMillis: Long, dayOfMonth: Int): Long =
        calendar(monthStartMillis).apply {
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
