package com.justtrack.app.domain

import com.justtrack.app.data.local.SideJobEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/** A job with the money that came in and went out for it. */
data class SideJob(
    val job: SideJobEntity,
    val paidMinor: Long,
    val costMinor: Long,
    val payments: List<TransactionDetailRow>,
    val costs: List<TransactionDetailRow>,
) {
    enum class Stage { WORKING, WAITING, PAID }

    val leftMinor: Long get() = (job.amountMinor - paidMinor - job.about.tdsMinor).coerceAtLeast(0L)
    val profitMinor: Long get() = paidMinor - costMinor

    /** Being paid in full finishes a job, whatever else is ticked. */
    val stage: Stage get() = when {
        leftMinor == 0L -> Stage.PAID
        job.doneEpochDay != null -> Stage.WAITING
        else -> Stage.WORKING
    }

    fun daysLate(today: Long): Long = if (isLate(today)) today - (job.dueEpochDay ?: today) else 0L

    /** What an hour of it earned, once there's half an hour on the clock. Work in hand counts at the agreed amount. */
    fun hourlyMinor(nowMillis: Long): Long? {
        val minutes = job.about.minutesAt(nowMillis).takeIf { it >= 30L } ?: return null
        return (maxOf(job.amountMinor, paidMinor) - costMinor) * 60L / minutes / 100L * 100L
    }

    /** Days from handing over to the last payment. */
    val daysToPay: Long? get() = job.doneEpochDay?.takeIf { stage == Stage.PAID }?.let { done -> payments.maxOfOrNull { it.dateEpochDay }?.let { (it - done).coerceAtLeast(0L) } }

    fun isLate(today: Long): Boolean = leftMinor > 0L && job.dueEpochDay != null && job.dueEpochDay < today
}

object SideJobs {
    data class Earned(val label: String, val paidMinor: Long, val costMinor: Long) {
        val profitMinor: Long get() = paidMinor - costMinor
    }

    /** Only entries in the job's own currency count, since the rest can't be added up. */
    fun build(jobs: List<SideJobEntity>, rows: List<TransactionDetailRow>): List<SideJob> {
        val byJob = rows.filter { it.jobId != null }.groupBy { it.jobId }
        return jobs.map { job ->
            val mine = byJob[job.id].orEmpty().filter { it.currency.equals(job.currency, ignoreCase = true) }
            val payments = mine.filter { it.type == TransactionType.INCOME }
            val costs = mine.filter { it.type == TransactionType.EXPENSE }
            SideJob(job, payments.sumOf { it.amountMinor }, costs.sumOf { it.mySpendMinor }, payments, costs)
        }
    }

    /** Most profitable client first. */
    fun byClient(jobs: List<SideJob>): List<Earned> =
        jobs.groupBy { it.job.client.trim().lowercase() }.values
            .map { mine -> Earned(mine.first().job.client.trim(), mine.sumOf { it.paidMinor }, mine.sumOf { it.costMinor }) }
            .filter { it.paidMinor != 0L || it.costMinor != 0L }
            .sortedByDescending { it.profitMinor }

    /** Over every job with time on the clock, or null when there's none. */
    fun hourlyMinor(jobs: List<SideJob>, nowMillis: Long): Long? {
        val timed = jobs.filter { it.hourlyMinor(nowMillis) != null }
        val minutes = timed.sumOf { it.job.about.minutesAt(nowMillis) }.takeIf { it > 0L } ?: return null
        return timed.sumOf { maxOf(it.job.amountMinor, it.paidMinor) - it.costMinor } * 60L / minutes / 100L * 100L
    }

    /** Earned after costs in each month of [year], January first. */
    fun byMonth(jobs: List<SideJob>, year: Int): List<Long> {
        val out = LongArray(12)
        jobs.forEach { job ->
            job.payments.forEach { r -> dateOfEpochDay(r.dateEpochDay).takeIf { it.year == year }?.let { out[it.month.ordinal] += r.amountMinor } }
            job.costs.forEach { r -> dateOfEpochDay(r.dateEpochDay).takeIf { it.year == year }?.let { out[it.month.ordinal] -= r.mySpendMinor } }
        }
        return out.toList()
    }

    /** Latest first, by the day the money moved. */
    fun byYear(jobs: List<SideJob>): List<Earned> {
        val rows = jobs.flatMap { it.payments + it.costs }
        return rows.groupBy { dateOfEpochDay(it.dateEpochDay).year }.entries.sortedByDescending { it.key }.map { (year, mine) ->
            Earned(
                year.toString(),
                mine.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor },
                mine.filter { it.type == TransactionType.EXPENSE }.sumOf { it.mySpendMinor },
            )
        }
    }
}
