package org.snoretrace.app

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import org.snoretrace.app.domain.DAY_MS

class CleanupJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean =
        (application as SnoreTrace).manage({ jobFinished(params, false) }) {}

    override fun onStopJob(params: JobParameters) = false
}

fun SnoreTrace.scheduleCleanup() {
    val scheduler = getSystemService(JobScheduler::class.java)
    if (scheduler.getPendingJob(70) == null) {
        scheduler.schedule(JobInfo.Builder(70, ComponentName(this, CleanupJob::class.java))
            .setPeriodic(DAY_MS).build())
    }
}
