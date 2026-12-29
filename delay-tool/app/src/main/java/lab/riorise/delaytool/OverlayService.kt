package lab.riorise.delaytool

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class OverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var panel: LinearLayout? = null
    private var status: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            status?.text = "Trạng thái: " + if (TestController.running) "ĐANG CHẠY" else "ĐÃ DỪNG"
            counter?.text = "Requests: " + TestController.requestCount
            handler.postDelayed(this, 500)
        }
    }
    private var counter: TextView? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        status = TextView(this).apply {
            text = "Trạng thái: ĐÃ DỪNG"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 13f
        }
        counter = TextView(this).apply {
            text = "Requests: 0"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 12f
        }
        val start = Button(this).apply {
            text = "START"
            setOnClickListener { startSavedTest() }
        }
        val stop = Button(this).apply {
            text = "STOP"
            setOnClickListener { stopTest() }
        }
        val close = Button(this).apply {
            text = "ĐÓNG"
            setOnClickListener { stopSelf() }
        }
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 8, 12, 8)
            setBackgroundColor(0xEE20242A.toInt())
            addView(TextView(this@OverlayService).apply {
                text = "RIO RISE TEST"
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 14f
            })
            addView(status)
            addView(counter)
            addView(start)
            addView(stop)
            addView(close)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 24; y = 120 }
        windowManager?.addView(panel, params)
        handler.post(refresh)
    }

    private fun startSavedTest() {
        val prefs = getSharedPreferences("delay_tool", MODE_PRIVATE)
        val base = prefs.getString("endpoint", "http://10.0.2.2:3000") ?: ""
        val uid = prefs.getString("userId", "test-user-1") ?: ""
        val amount = prefs.getInt("amount", 100)
        val delayMs = prefs.getLong("delay", 1000L)
        val ok = TestController.start(base, uid, amount, delayMs) { }
        if (!ok) status?.text = "Không thể chạy: kiểm tra cấu hình"
    }

    private fun stopTest() {
        TestController.stop()
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        panel?.let { windowManager?.removeView(it) }
        panel = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}