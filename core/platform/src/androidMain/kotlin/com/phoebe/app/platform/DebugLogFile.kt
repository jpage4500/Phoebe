package com.phoebe.app.platform

import android.os.Build
import android.os.Process
import com.phoebe.app.AndroidContextHolder
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.io.StringWriter
import java.io.Writer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Copies [PhoebeLog] output into a file on the device, so a problem that happened away from a
 * computer (in the car, say) can still be diagnosed afterwards. logcat on most phones keeps only
 * a few minutes of app output.
 *
 * Only runs while logging is on: always in debug builds, and in release builds when Settings >
 * About > Debug logging is switched on. Two files take turns, [CurrentFileName] and
 * [PreviousFileName], each capped at [MaxFileBytes], so at most about 3 MB is kept.
 *
 * Files live in the app's external files folder, readable without root:
 * `adb pull /sdcard/Android/data/<package>/files/logs/`
 *
 * Lines are queued and written on a background thread, so logging never blocks on disk.
 */
object DebugLogFile {
    const val MaxFileBytes = 1_500_000L
    const val CurrentFileName = "phoebe.log"
    const val PreviousFileName = "phoebe.1.log"
    private const val DirectoryName = "logs"
    private const val QueueCapacity = 4_000
    private const val MaxMessageChars = 4_000

    private class Entry(
        val timeMs: Long,
        val thread: String,
        val tag: String,
        val message: String,
    )

    private val queue = LinkedBlockingQueue<Entry>(QueueCapacity)
    private val dropped = AtomicInteger()
    private val writerStarted = AtomicBoolean()
    private val crashHandlerInstalled = AtomicBoolean()
    private val lock = Any()

    // Touched only while holding [lock].
    private var writer: Writer? = null
    private var currentFile: File? = null
    private var currentBytes = 0L
    private var sessionHeaderWritten = false
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    /** The folder holding the log files, or null before the app context exists. */
    fun directory(): File? {
        val context = AndroidContextHolder.applicationOrNull ?: return null
        val base = runCatching { context.getExternalFilesDir(null) }.getOrNull() ?: context.filesDir
        return File(base, DirectoryName)
    }

    private fun loggingOn(): Boolean = isDebugBuild() || DebugLogging.enabled.value

    /** Queues one line. Callers have already checked that logging is on. */
    fun append(tag: String, message: String) {
        val entry = Entry(
            timeMs = System.currentTimeMillis(),
            thread = Thread.currentThread().name,
            tag = tag,
            message = if (message.length > MaxMessageChars) message.take(MaxMessageChars) + "…" else message,
        )
        if (!queue.offer(entry)) dropped.incrementAndGet()
        ensureWriterThread()
    }

    /**
     * Writes uncaught exceptions to the file before the process dies, then hands them on to the
     * handler that was there before (the system's, or Sentry's). Call once from Application.onCreate.
     */
    fun installCrashHandler() {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                if (loggingOn()) {
                    val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                    synchronized(lock) {
                        drainLocked()
                        writeLocked(
                            Entry(System.currentTimeMillis(), thread.name, "Crash", "uncaught exception\n$trace"),
                        )
                        writer?.flush()
                    }
                }
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun ensureWriterThread() {
        if (!writerStarted.compareAndSet(false, true)) return
        Thread(::writerLoop, "phoebe-log-file").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    private fun writerLoop() {
        while (true) {
            val first = try {
                queue.take()
            } catch (_: InterruptedException) {
                return
            }
            runCatching {
                synchronized(lock) {
                    writeLocked(first)
                    drainLocked()
                    // Flush once the burst is written, so little is lost if the process is killed.
                    writer?.flush()
                }
            }
        }
    }

    private fun drainLocked() {
        while (true) {
            val next = queue.poll() ?: break
            writeLocked(next)
        }
        val lost = dropped.getAndSet(0)
        if (lost > 0) {
            writeLocked(Entry(System.currentTimeMillis(), "phoebe-log-file", "DebugLogFile", "dropped $lost lines (queue full)"))
        }
    }

    private fun writeLocked(entry: Entry) {
        val out = openWriterLocked() ?: return
        val line = buildString(entry.message.length + entry.tag.length + 40) {
            append(timeFormat.format(Date(entry.timeMs)))
            append(" [").append(entry.thread).append("] ")
            append(entry.tag).append(": ").append(entry.message).append('\n')
        }
        out.write(line)
        // Close enough for a size cap: messages are almost all ASCII.
        currentBytes += line.length
        if (currentBytes >= MaxFileBytes) rotateLocked()
    }

    private fun openWriterLocked(): Writer? {
        writer?.let { return it }
        val dir = directory() ?: return null
        if (!dir.isDirectory && !dir.mkdirs()) return null
        val file = File(dir, CurrentFileName)
        if (file.length() >= MaxFileBytes) rotateFiles(dir)
        currentFile = file
        currentBytes = file.length()
        val opened = OutputStreamWriter(FileOutputStream(file, true), Charsets.UTF_8).buffered(16 * 1024)
        writer = opened
        if (!sessionHeaderWritten) {
            sessionHeaderWritten = true
            val header = "\n==== process start pid=${Process.myPid()} " +
                "version=${PhoebeBuildInfo.versionName} code=${PhoebeBuildInfo.versionCode} " +
                "debugBuild=${isDebugBuild()} device=${Build.MANUFACTURER} ${Build.MODEL} " +
                "android=${Build.VERSION.RELEASE} (sdk ${Build.VERSION.SDK_INT}) ====\n"
            opened.write(header)
            currentBytes += header.length
        }
        return opened
    }

    private fun rotateLocked() {
        runCatching { writer?.close() }
        writer = null
        val dir = currentFile?.parentFile ?: return
        rotateFiles(dir)
        currentBytes = 0L
    }

    private fun rotateFiles(dir: File) {
        val previous = File(dir, PreviousFileName)
        previous.delete()
        File(dir, CurrentFileName).renameTo(previous)
    }
}
