package ua.adminhelper.mobile

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.content.ContentValues
import android.content.ClipboardManager
import android.content.ClipData
import android.os.Environment
import android.provider.MediaStore
import android.webkit.ValueCallback
import android.webkit.WebViewClient
import java.io.File
import android.os.Build
import android.os.IBinder
import android.view.*
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class OverlayService : Service() {
    companion object {
        const val ACTION_START = "ua.adminhelper.mobile.START"
        const val ACTION_PAUSE = "ua.adminhelper.mobile.PAUSE"
        const val ACTION_RESUME = "ua.adminhelper.mobile.RESUME"
        const val ACTION_STOP = "ua.adminhelper.mobile.STOP"
        private const val CHANNEL = "admin_helper_overlay"
        private const val NOTIFICATION_ID = 410
    }

    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var panel: FrameLayout? = null
    private var web: WebView? = null
    private var paused = false
    private var expanded = false
    private var bubbleX = 20
    private var bubbleY = 220
    private var panelX = 0
    private var panelY = 90
    private val prefs by lazy { getSharedPreferences("overlay", MODE_PRIVATE) }
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var importReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        bubbleX = prefs.getInt("bubbleX", 20)
        bubbleY = prefs.getInt("bubbleY", 220)
        panelX = prefs.getInt("panelX", 0)
        panelY = prefs.getInt("panelY", 90)
        createChannel()
        importReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val raw = intent?.getStringExtra("json") ?: return
                val safe = org.json.JSONObject.quote(raw)
                web?.post { web?.evaluateJavascript("window.importJsonFromNative && window.importJsonFromNative($safe);", null) }
            }
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(importReceiver, IntentFilter(FilePickerActivity.ACTION_IMPORT_RESULT), RECEIVER_NOT_EXPORTED)
        else registerReceiver(importReceiver, IntentFilter(FilePickerActivity.ACTION_IMPORT_RESULT))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_START) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_PAUSE -> setPaused(true)
            ACTION_RESUME -> setPaused(false)
            ACTION_START -> { }
        }
        startForeground(NOTIFICATION_ID, makeNotification())
        if (bubble == null && !expanded) showBubble()
        return START_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val c = NotificationChannel(CHANNEL, "Admin Helper — плаваюча підказка", NotificationManager.IMPORTANCE_LOW)
            c.description = "Керування плаваючим вікном Admin Helper"
            getSystemService(NotificationManager::class.java).createNotificationChannel(c)
        }
    }

    private fun makeNotification(): Notification {
        val pauseAction = if (paused) ACTION_RESUME else ACTION_PAUSE
        val pauseLabel = if (paused) "Старт" else "Пауза"
        val pauseIntent = PendingIntent.getService(this, 1, Intent(this, OverlayService::class.java).setAction(pauseAction), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopIntent = PendingIntent.getService(this, 2, Intent(this, OverlayService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Admin Helper")
            .setContentText(if (paused) "Пауза — підказки заблоковано" else "Працює у фоновому режимі")
            .setOngoing(true)
            .addAction(0, pauseLabel, pauseIntent)
            .addAction(0, "Зупинити", stopIntent)
            .build()
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, makeNotification())
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun showBubble() {
        if (!SettingsCompat.canDraw(this)) { stopSelf(); return }
        val b = TextView(this).apply {
            text = "AH  ●"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(15, 11, 15, 11)
            background = BubbleDrawable()
            alpha = 0.82f
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.LEFT; x = bubbleX; y = bubbleY }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var dragged = false
        b.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX=e.rawX; downY=e.rawY; startX=p.x; startY=p.y; dragged=false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx=(e.rawX-downX).toInt(); val dy=(e.rawY-downY).toInt()
                    if (abs(dx)>5 || abs(dy)>5) dragged=true
                    p.x=(startX+dx).coerceAtLeast(0); p.y=(startY+dy).coerceAtLeast(0)
                    clampBubble(p); wm.updateViewLayout(b,p); true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) expandPanel() else {
                        val dm=resources.displayMetrics
                        p.x=if (p.x+ b.width/2 < dm.widthPixels/2) 0 else (dm.widthPixels-b.width).coerceAtLeast(0)
                        clampBubble(p); wm.updateViewLayout(b,p)
                        bubbleX=p.x; bubbleY=p.y; prefs.edit().putInt("bubbleX",bubbleX).putInt("bubbleY",bubbleY).apply()
                    }
                    true
                }
                else -> true
            }
        }
        bubble = b
        wm.addView(b,p)
        updateBubbleColor()
    }

    private fun clampBubble(p: WindowManager.LayoutParams) {
        val dm=resources.displayMetrics
        p.x=p.x.coerceIn(0,(dm.widthPixels-90).coerceAtLeast(0))
        p.y=p.y.coerceIn(0,(dm.heightPixels-100).coerceAtLeast(0))
    }

    private fun updateBubbleColor() {
        bubble?.text = if (paused) "AH  ●" else "AH  ●"
        val tint = if (paused) 0xFFFFD166.toInt() else 0xFF7CFFB2.toInt()
        bubble?.setTextColor(tint)
        bubble?.background = BubbleDrawable(if (paused) 0xFF3A3020.toInt() else 0xFF17352D.toInt(), tint)
    }

    private fun expandPanel() {
        if (expanded) return
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble=null
        val root=FrameLayout(this)
        root.setBackgroundColor(0xF20B0F15.toInt())
        val wv=WebView(this).apply {
            settings.javaScriptEnabled=true
            settings.domStorageEnabled=true
            settings.allowFileAccess=true
            webChromeClient=object : WebChromeClient() {
                override fun onShowFileChooser(view: WebView?, callback: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                    startActivity(Intent(this@OverlayService, FilePickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return true
                }
            }
            addJavascriptInterface(Bridge(), "AdminHelperBridge")
            webViewClient=object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    view?.evaluateJavascript("window.setPausedFromNative && window.setPausedFromNative(${paused});", null)
                }
            }
            loadUrl("file:///android_asset/index.html")
        }
        web=wv
        val webParams=FrameLayout.LayoutParams(-1,-1).apply { topMargin=dp(48) }
        root.addView(wv,webParams)
        val header=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER_VERTICAL
            setPadding(9,4,7,4)
            setBackgroundColor(0xFF202B3A.toInt())
            elevation=8f
        }
        val status=TextView(this).apply { text="● Admin Helper"; setTextColor(0xFF7CFFB2.toInt()); textSize=13f; setPadding(5,4,8,4) }
        val pause=TextView(this).apply { tag="pause"; text=if(paused) "Старт" else "Пауза"; setTextColor(Color.WHITE); gravity=Gravity.CENTER; setPadding(10,8,10,8) }
        val theme=TextView(this).apply { text="◐"; setTextColor(Color.WHITE); textSize=18f; gravity=Gravity.CENTER; setPadding(12,6,12,6) }
        val collapse=TextView(this).apply { text="—"; setTextColor(Color.WHITE); textSize=22f; gravity=Gravity.CENTER; setPadding(12,4,12,4) }
        header.addView(status,LinearLayout.LayoutParams(0,-2,1f)); header.addView(pause); header.addView(theme); header.addView(collapse)
        root.addView(header,FrameLayout.LayoutParams(-1,48,Gravity.TOP))
        // Web content is positioned below the native draggable title bar by its FrameLayout margin.
        val lp=WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels*0.94f).toInt().coerceAtMost(dp(430)),
            (resources.displayMetrics.heightPixels*0.72f).toInt().coerceAtMost(dp(650)),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply { gravity=Gravity.TOP or Gravity.LEFT; x=panelX; y=panelY }
        // Native title bar drag.
        var sx=0f; var sy=0f; var ox=0; var oy=0
        header.setOnTouchListener { _,e ->
            when(e.action) {
                MotionEvent.ACTION_DOWN->{sx=e.rawX;sy=e.rawY;ox=lp.x;oy=lp.y;true}
                MotionEvent.ACTION_MOVE->{lp.x=(ox+(e.rawX-sx).toInt()).coerceAtLeast(0);lp.y=(oy+(e.rawY-sy).toInt()).coerceAtLeast(0);wm.updateViewLayout(root,lp);true}
                MotionEvent.ACTION_UP->{panelX=lp.x;panelY=lp.y;prefs.edit().putInt("panelX",panelX).putInt("panelY",panelY).apply();true}
                else->true
            }
        }
        pause.setOnClickListener { setPaused(!paused); pause.text=if(paused) "Старт" else "Пауза"; wv.evaluateJavascript("window.setPausedFromNative && window.setPausedFromNative(${paused});",null) }
        theme.setOnClickListener { wv.evaluateJavascript("document.getElementById('themeBtn')?.click()",null) }
        collapse.setOnClickListener { collapsePanel() }
        panel=root; expanded=true; wm.addView(root,lp)
        root.isClickable = true
        root.setOnTouchListener { _,e -> if(e.action==MotionEvent.ACTION_OUTSIDE) { collapsePanel(); true } else false }
        updateNotification()
    }

    private fun collapsePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel=null; web?.destroy(); web=null; expanded=false
        showBubble()
    }

    private fun setPaused(v:Boolean) {
        paused=v; updateBubbleColor(); updateNotification()
        web?.post { web?.evaluateJavascript("window.setPausedFromNative && window.setPausedFromNative(${paused});",null) }
        panel?.findViewWithTag<TextView>("pause")?.text=if(paused) "Старт" else "Пауза"
    }

    private inner class Bridge {
        @JavascriptInterface fun onPauseChanged(value:Boolean) {
            mainHandler.post {
                paused=value
                updateNotification()
                updateBubbleColor()
                panel?.findViewWithTag<TextView>("pause")?.text=if(paused) "Старт" else "Пауза"
            }
        }
        @JavascriptInterface fun copyText(value:String) {
            mainHandler.post {
                try {
                    val clipboard=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Admin Helper", value))
                    Toast.makeText(this@OverlayService,"Скопійовано",Toast.LENGTH_SHORT).show()
                } catch (_:Exception) {
                    Toast.makeText(this@OverlayService,"Не вдалося скопіювати",Toast.LENGTH_SHORT).show()
                }
            }
        }
        @JavascriptInterface fun exportJson(json:String) {
            mainHandler.post {
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        val values=ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME,"admin-helper-data.json")
                            put(MediaStore.Downloads.MIME_TYPE,"application/json")
                            put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS)
                        }
                        val uri=contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values)
                            ?: throw IllegalStateException("Не вдалося створити файл")
                        contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    } else {
                        val dir=getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                        File(dir,"admin-helper-data.json").writeText(json,Charsets.UTF_8)
                    }
                    Toast.makeText(this@OverlayService,"JSON збережено у Downloads",Toast.LENGTH_LONG).show()
                } catch (e:Exception) {
                    Toast.makeText(this@OverlayService,"Помилка експорту: ${e.message}",Toast.LENGTH_LONG).show()
                }
            }
        }
        @JavascriptInterface fun openImportPicker() {
            startActivity(Intent(this@OverlayService,FilePickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
    override fun onDestroy() {
        bubble?.let { try { wm.removeView(it) } catch (_:Exception){} }; bubble=null
        panel?.let { try { wm.removeView(it) } catch (_:Exception){} }; panel=null
        web?.destroy(); web=null
        try { importReceiver?.let { unregisterReceiver(it) } } catch (_:Exception) {}
        importReceiver=null
        super.onDestroy()
    }
    override fun onBind(intent:Intent?):IBinder?=null

    private class BubbleDrawable(
        fill: Int = 0xE6202B3A.toInt(),
        stroke: Int = 0xFF7CFFB2.toInt()
    ) : android.graphics.drawable.GradientDrawable() {
        init { shape=OVAL; setColor(fill); setStroke(2,stroke) }
    }
}

private object SettingsCompat {
    fun canDraw(context: Context): Boolean = if (Build.VERSION.SDK_INT >= 23) android.provider.Settings.canDrawOverlays(context) else true
}
