package lab.riorise.delaytool

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Typeface
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID\nimport java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : Activity() {
    private val executor = Executors.newFixedThreadPool(8)
    private var scheduler: ScheduledExecutorService? = null
    private val running = AtomicBoolean(false)
    private val count = AtomicInteger(0)
    private lateinit var endpoint: EditText
    private lateinit var userId: EditText
    private lateinit var amount: EditText
    private lateinit var delay: EditText
    private lateinit var status: TextView
    private lateinit var log: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        fun label(value: String) {
            root.addView(TextView(this).apply { text = value; textSize = 14f })
        }
        fun input(hintText: String, value: String): EditText {
            return EditText(this).also {
                it.hint = hintText
                it.setText(value)
                root.addView(it, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
        }

        root.addView(TextView(this).apply {
            text = "RIO RISE • DELAY TOOL"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
        })
        label("API base URL (server thử nghiệm)")
        endpoint = input("http://10.0.2.2:3000", "http://10.0.2.2:3000")
        label("Test user ID")
        userId = input("test-user-1", "test-user-1")
        label("Số IC thử nghiệm mỗi request")
        amount = input("100", "100")
        label("Delay giữa các request (ms)")
        delay = input("1000", "1000")

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(Button(this).apply {
            text = "START"
            setOnClickListener { startTest() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(Button(this).apply {
            text = "STOP"
            setOnClickListener { stopTest() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(buttons)
        root.addView(Button(this).apply {
            text = "BẬT CỬA SỔ NỔI"
            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    startService(Intent(this@MainActivity, OverlayService::class.java))
                    appendLog("Đã yêu cầu hiển thị cửa sổ nổi.")
                } else {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName))
                    startActivity(intent)
                }
            }
        })
        root.addView(Button(this).apply {
            text = "GỬI 8 REQUEST CÙNG LÚC"
            setOnClickListener { testDuplicateRequests() }
        })

        status = TextView(this).apply { text = "Trạng thái: Đã dừng • Requests: 0"; textSize = 16f }
        root.addView(status)
        label("Nhật ký")
        log = TextView(this).apply { textSize = 12f; setTextIsSelectable(true) }
        root.addView(ScrollView(this).apply { addView(log) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun startTest() {
        if (!running.compareAndSet(false, true)) return
        val base = endpoint.text.toString().trim().trimEnd('/')
        val uid = userId.text.toString().trim()
        val credits = amount.text.toString().toIntOrNull()
        val interval = delay.text.toString().toLongOrNull()
        if (base.isBlank() || uid.isBlank() || credits == null || credits <= 0 ||
            interval == null || interval < 100) {
            running.set(false)
            appendLog("Lỗi: kiểm tra URL, user ID, amount và delay (tối thiểu 100 ms).")
            return
        }
        appendLog("Bắt đầu kiểm thử server độc lập: " + base)
        scheduler = Executors.newSingleThreadScheduledExecutor()
        scheduler?.scheduleWithFixedDelay({
            if (!running.get()) return@scheduleWithFixedDelay
            val requestNo = count.incrementAndGet()
            val key = "delay-tool-" + uid + "-" + requestNo
            executor.execute { sendCredit(base, uid, credits, key, requestNo) }
        }, 0, interval, TimeUnit.MILLISECONDS)
        updateStatus()
    }

    private fun testDuplicateRequests() {
        val base = endpoint.text.toString().trim().trimEnd('/')
        val uid = userId.text.toString().trim()
        val credits = amount.text.toString().toIntOrNull()
        if (base.isBlank() || uid.isBlank() || credits == null || credits <= 0) {
            appendLog("Lỗi: kiểm tra URL, user ID và amount.")
            return
        }
        val batchId = UUID.randomUUID().toString()
        appendLog("Gửi 8 request đồng thời với 8 mã giao dịch riêng. Cả 8 đều được cộng nếu server xử lý thành công.")
        repeat(8) { index ->
            val requestNo = count.incrementAndGet()
            val uniqueKey = "batch-" + batchId + "-request-" + (index + 1)
            executor.execute { sendCredit(base, uid, credits, uniqueKey, requestNo) }
        }
        updateStatus()
    }

    private fun sendCredit(base: String, uid: String, credits: Int, key: String, requestNo: Int) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(base + "/api/test/credit").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject().put("userId", uid).put("amount", credits)
                .put("idempotencyKey", key).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
            appendLog("#" + requestNo + " HTTP " + code + " " + response)
        } catch (e: Exception) {
            appendLog("#" + requestNo + " Lỗi: " + e.message)
        } finally {
            connection?.disconnect()
        }
    }

    private fun stopTest() {
        running.set(false)
        scheduler?.shutdownNow()
        scheduler = null
        appendLog("Đã dừng kiểm thử.")
        updateStatus()
    }

    private fun updateStatus() {
        runOnUiThread {
            status.text = "Trạng thái: " + (if (running.get()) "Đang chạy" else "Đã dừng") +
                " • Requests: " + count.get()
        }
    }

    private fun appendLog(message: String) {
        runOnUiThread {
            log.append(message + "\n")
            status.text = "Trạng thái: " + (if (running.get()) "Đang chạy" else "Đã dừng") +
                " • Requests: " + count.get()
        }
    }

    override fun onDestroy() {
        stopTest()
        executor.shutdownNow()
        super.onDestroy()
    }
}
