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

class MainActivity : Activity() {
    private lateinit var endpoint: EditText
    private lateinit var userId: EditText
    private lateinit var amount: EditText
    private lateinit var delay: EditText
    private lateinit var status: TextView
    private lateinit var log: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 24, 24, 24) }
        fun label(value: String) { root.addView(TextView(this).apply { text = value; textSize = 14f }) }
        fun input(hintText: String, value: String): EditText = EditText(this).also {
            it.hint = hintText
            it.setText(value)
            root.addView(it, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        root.addView(TextView(this).apply {
            text = "RIO RISE • DELAY TOOL"; textSize = 22f; setTypeface(null, Typeface.BOLD)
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
        buttons.addView(Button(this).apply { text = "START"; setOnClickListener { startTest() } },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(Button(this).apply { text = "STOP"; setOnClickListener { stopTest() } },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(buttons)
        root.addView(Button(this).apply {
            text = "BẬT CỬA SỔ NỔI"
            setOnClickListener {
                saveSettings()
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    startService(Intent(this@MainActivity, OverlayService::class.java))
                    appendLog("Đã bật cửa sổ nổi.")
                } else {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
                }
            }
        })
        root.addView(Button(this).apply {
            text = "GỬI 8 REQUEST CÙNG LÚC"
            setOnClickListener {
                saveSettings()
                val n = amount.text.toString().toIntOrNull()
                if (n == null || !TestController.sendBatch(endpoint.text.toString(), userId.text.toString(), n) { appendLog(it) }) {
                    appendLog("Lỗi: kiểm tra URL, user ID và amount.")
                }
                updateStatus()
            }
        })
        status = TextView(this).apply { textSize = 16f }
        root.addView(status)
        label("Nhật ký")
        log = TextView(this).apply { textSize = 12f; setTextIsSelectable(true) }
        root.addView(ScrollView(this).apply { addView(log) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        updateStatus()
    }

    private fun saveSettings() {
        getSharedPreferences("delay_tool", MODE_PRIVATE).edit()
            .putString("endpoint", endpoint.text.toString().trim())
            .putString("userId", userId.text.toString().trim())
            .putInt("amount", amount.text.toString().toIntOrNull() ?: 0)
            .putLong("delay", delay.text.toString().toLongOrNull() ?: 0L).apply()
    }

    private fun startTest() {
        saveSettings()
        val prefs = getSharedPreferences("delay_tool", MODE_PRIVATE)
        val ok = TestController.start(
            prefs.getString("endpoint", "") ?: "",
            prefs.getString("userId", "") ?: "",
            prefs.getInt("amount", 0),
            prefs.getLong("delay", 0L)
        ) { appendLog(it) }
        if (!ok) appendLog("Lỗi: kiểm tra URL, user ID, amount và delay (tối thiểu 100 ms).")
        updateStatus()
    }

    private fun stopTest() {
        TestController.stop()
        appendLog("Đã dừng kiểm thử.")
        updateStatus()
    }

    private fun updateStatus() {
        status.text = "Trạng thái: " + if (TestController.running) "Đang chạy" else "Đã dừng" +
            " • Requests: " + TestController.requestCount
    }

    private fun appendLog(message: String) {
        runOnUiThread {
            log.append(message + "\n")
            updateStatus()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}