package ua.adminhelper.mobile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity
import android.view.ViewGroup
import android.Manifest
import android.content.pm.PackageManager

class MainActivity : Activity() {
    private val reqOverlay = 7101
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(0xFF0B0F15.toInt())
        }
        val title = TextView(this).apply {
            text = "ADMIN HELPER\n\nПлаваюча підказка поверх ігор"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(0xFFE6EDF3.toInt())
        }
        val info = TextView(this).apply {
            text = "Надайте дозвіл «Відображати поверх інших програм». Для стабільної роботи відкрийте налаштування батареї та виберіть «Без обмежень» / «Не оптимізувати». На Xiaomi, Huawei, Oppo, Vivo та деяких інших телефонах додатково дозвольте автозапуск Admin Helper у системних налаштуваннях."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFF9AA7B5.toInt())
            setPadding(0, 18, 0, 20)
        }
        val start = Button(this).apply { text = "Старт — запустити в фоні" }
        val stop = Button(this).apply { text = "Зупинити сервіс" }
        val battery = Button(this).apply { text = "Налаштування батареї" }
        box.addView(title)
        box.addView(info)
        box.addView(start, LinearLayout.LayoutParams(-1, -2))
        box.addView(stop, LinearLayout.LayoutParams(-1, -2))
        box.addView(battery, LinearLayout.LayoutParams(-1, -2))
        setContentView(box)

        start.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivityForResult(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")), reqOverlay)
            } else {
                startServiceNow()
            }
        }
        stop.setOnClickListener { stopService(Intent(this, OverlayService::class.java)) }
        battery.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7102)
        }
    }

    private fun startServiceNow() {
        val i = Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_START)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        finish()
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == reqOverlay && Settings.canDrawOverlays(this)) startServiceNow()
    }
}
