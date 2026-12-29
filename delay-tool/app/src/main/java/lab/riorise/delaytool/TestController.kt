package lab.riorise.delaytool

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

object TestController {
    private val executor = Executors.newFixedThreadPool(8)
    private val runningFlag = AtomicBoolean(false)
    private val count = AtomicInteger(0)
    private var scheduler: ScheduledExecutorService? = null
    val running: Boolean get() = runningFlag.get()
    val requestCount: Int get() = count.get()

    @Synchronized
    fun start(baseUrl: String, userId: String, amount: Int, delayMs: Long, onLog: (String) -> Unit): Boolean {
        if (runningFlag.get()) return true
        val base = baseUrl.trim().trimEnd('/')
        val uid = userId.trim()
        if (base.isBlank() || uid.isBlank() || amount <= 0 || delayMs < 100) return false
        runningFlag.set(true)
        onLog("Bắt đầu kiểm thử: $base")
        scheduler = Executors.newSingleThreadScheduledExecutor()
        scheduler?.scheduleWithFixedDelay({
            if (!runningFlag.get()) return@scheduleWithFixedDelay
            val number = count.incrementAndGet()
            executor.execute { send(base, uid, amount, "delay-tool-$uid-$number", number, onLog) }
        }, 0, delayMs, TimeUnit.MILLISECONDS)
        return true
    }

    fun sendBatch(baseUrl: String, userId: String, amount: Int, onLog: (String) -> Unit): Boolean {
        val base = baseUrl.trim().trimEnd('/')
        val uid = userId.trim()
        if (base.isBlank() || uid.isBlank() || amount <= 0) return false
        val batch = UUID.randomUUID().toString()
        onLog("Gửi 8 request đồng thời; mỗi request có mã riêng.")
        repeat(8) { index ->
            val number = count.incrementAndGet()
            executor.execute { send(base, uid, amount, "batch-$batch-request-${index + 1}", number, onLog) }
        }
        return true
    }

    @Synchronized
    fun stop() {
        runningFlag.set(false)
        scheduler?.shutdownNow()
        scheduler = null
    }

    private fun send(base: String, uid: String, amount: Int, key: String, number: Int, onLog: (String) -> Unit) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL("$base/api/test/credit").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject().put("userId", uid).put("amount", amount)
                .put("idempotencyKey", key).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
            onLog("#$number HTTP $code $response")
        } catch (e: Exception) {
            onLog("#$number Lỗi: ${e.message}")
        } finally {
            connection?.disconnect()
        }
    }
}