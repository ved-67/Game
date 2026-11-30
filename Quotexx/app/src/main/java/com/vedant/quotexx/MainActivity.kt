package com.vedant.quotexx

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.text.DecimalFormat
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

data class Candle(val open: Double, val high: Double, val low: Double, val close: Double)
data class Position(val side: String, val stake: Double, val entry: Double, val expiry: Long)

class MainActivity : Activity() {
    private val bg = Color.rgb(14, 18, 27)
    private val panel = Color.rgb(23, 29, 41)
    private val panel2 = Color.rgb(31, 39, 53)
    private val muted = Color.rgb(143, 155, 176)
    private val green = Color.rgb(0, 190, 135)
    private val red = Color.rgb(239, 76, 91)
    private val white = Color.rgb(238, 242, 248)
    private val handler = Handler(Looper.getMainLooper())
    private val symbols = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT")
    private val names = mapOf("BTCUSDT" to "Bitcoin", "ETHUSDT" to "Ethereum", "SOLUSDT" to "Solana", "BNBUSDT" to "BNB", "XRPUSDT" to "XRP")
    private var symbolIndex = 0
    private var price = 0.0
    private var previousPrice = 0.0
    private var balance = 10000.0
    private var payout = 0.82
    private var candles = mutableListOf<Candle>()
    private var positions = mutableListOf<Position>()
    private val completed = mutableListOf<String>()
    private var priceLabel: TextView? = null
    private var changeLabel: TextView? = null
    private var connectionLabel: TextView? = null
    private var balanceLabel: TextView? = null
    private var assetLabel: TextView? = null
    private var chart: CandleChart? = null
    private var stakeInput: EditText? = null
    private var expirySpinner: Spinner? = null
    private var historyBox: LinearLayout? = null
    private var selectedExpiry = 30L
    private val fmt = DecimalFormat("#,##0.00")
    private val positionTicker = object : Runnable {
        override fun run() { renderPositions(); handler.postDelayed(this, 1000) }
    }
    private val tick = object : Runnable {
        override fun run() {
            fetchTicker()
            handler.postDelayed(this, 2500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        buildScreen()
        fetchCandles()
        handler.post(tick)
        handler.post(positionTicker)
    }

    private fun text(value: String, size: Float, color: Int = white, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        setBackgroundColor(panel)
    }

    private fun add(parent: LinearLayout, child: View, height: Int = -2, weight: Float = 0f) {
        parent.addView(child, LinearLayout.LayoutParams(-1, height, weight))
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(16))
        }

        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        val brand = text("Quotexx", 22f, white, true)
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val practice = text("PRACTICE", 11f, green, true).apply {
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setBackgroundColor(Color.rgb(20, 58, 53))
        }
        top.addView(practice)
        add(content, top)
        add(content, text("Virtual balance", 11f, muted), dp(22))
        balanceLabel = text("$10,000.00", 23f, white, true)
        add(content, balanceLabel!!, dp(34))

        val assetCard = card().apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val assetInfo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        assetLabel = text("BTC/USDT  ·  Bitcoin", 15f, white, true)
        assetInfo.addView(assetLabel)
        assetInfo.addView(text("CRYPTO  ·  BINANCE", 10f, muted))
        assetCard.addView(assetInfo, LinearLayout.LayoutParams(0, -2, 1f))
        val choose = button("⌄", panel2, white) { chooseAsset() }
        assetCard.addView(choose, LinearLayout.LayoutParams(dp(42), dp(38)))
        add(content, assetCard, dp(68))
        add(content, space(10), dp(10))

        val priceRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val priceCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        priceLabel = text("Connecting…", 25f, white, true)
        changeLabel = text("—", 12f, muted)
        priceCol.addView(priceLabel)
        priceCol.addView(changeLabel)
        priceRow.addView(priceCol, LinearLayout.LayoutParams(0, -2, 1f))
        connectionLabel = text("● Connecting", 11f, muted)
        priceRow.addView(connectionLabel)
        add(content, priceRow, dp(62))
        add(content, space(8), dp(8))

        chart = CandleChart(this).apply { setBackgroundColor(Color.rgb(17, 23, 34)) }
        add(content, chart!!, dp(260))
        add(content, space(8), dp(8))
        val timeframes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf("1m", "5m", "15m", "30m", "1h", "4h").forEach { label ->
            val b = text(label, 12f, if (label == "1m") green else muted, label == "1m")
            b.gravity = Gravity.CENTER
            timeframes.addView(b, LinearLayout.LayoutParams(0, dp(36), 1f))
            b.setOnClickListener {
                timeframes.childrenColors(label)
                fetchCandles()
            }
        }
        add(content, timeframes, dp(36))
        add(content, space(12), dp(12))

        val controls = card()
        val controlTitle = text("New position", 15f, white, true)
        controls.addView(controlTitle)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val stakeCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        stakeCol.addView(text("Investment", 11f, muted))
        stakeInput = EditText(this).apply {
            setText("100")
            setTextColor(white)
            textSize = 17f
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setPadding(dp(8), 0, dp(8), 0)
            setBackgroundColor(panel2)
        }
        stakeCol.addView(stakeInput, LinearLayout.LayoutParams(-1, dp(44)))
        row.addView(stakeCol, LinearLayout.LayoutParams(0, -2, 1f))
        val expiryCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        expiryCol.addView(text("Expiry", 11f, muted))
        expirySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("5 seconds", "15 seconds", "30 seconds", "1 minute", "5 minutes"))
            setSelection(2)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    selectedExpiry = listOf(5L, 15L, 30L, 60L, 300L)[position]
                }
            }
        }
        expiryCol.addView(expirySpinner, LinearLayout.LayoutParams(-1, dp(44)))
        row.addView(expiryCol, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(row)
        add(content, controls)
        add(content, space(10), dp(10))

        val payoutRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        payoutRow.addView(text("Payout", 12f, muted), LinearLayout.LayoutParams(0, -2, 1f))
        payoutRow.addView(text("+82%", 14f, green, true))
        add(content, payoutRow, dp(28))

        val tradeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val down = button("↓   DOWN", red, Color.WHITE) { placeTrade("DOWN") }
        val up = button("↑   UP", green, Color.WHITE) { placeTrade("UP") }
        tradeRow.addView(down, LinearLayout.LayoutParams(0, dp(54), 1f).apply { marginEnd = dp(6) })
        tradeRow.addView(up, LinearLayout.LayoutParams(0, dp(54), 1f).apply { marginStart = dp(6) })
        add(content, tradeRow)
        add(content, space(18), dp(18))

        add(content, text("Open positions", 16f, white, true), dp(28))
        historyBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        add(content, historyBox!!)
        add(content, space(14), dp(14))
        add(content, text("Recent activity", 16f, white, true), dp(28))

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(panel)
            gravity = Gravity.CENTER
        }
        listOf("⌂\nTrade", "◷\nHistory", "◉\nMarkets", "●\nProfile").forEachIndexed { index, label ->
            val item = text(label, 11f, if (index == 0) green else muted, index == 0)
            item.gravity = Gravity.CENTER
            nav.addView(item, LinearLayout.LayoutParams(0, dp(56), 1f))
            item.setOnClickListener {
                if (index == 1) Toast.makeText(this, "Completed positions are shown below.", Toast.LENGTH_SHORT).show()
                if (index == 2) chooseAsset()
                if (index == 3) Toast.makeText(this, "Practice account", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(nav)
        setContentView(root)
    }

    private fun LinearLayout.childrenColors(selected: String) {
        for (i in 0 until childCount) {
            val child = getChildAt(i) as? TextView ?: continue
            child.setTextColor(if (child.text == selected) green else muted)
        }
    }

    private fun button(label: String, color: Int, fg: Int, action: () -> Unit): TextView =
        text(label, 14f, fg, true).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(color)
            setOnClickListener { action() }
        }

    private fun space(dp: Int) = View(this)
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun chooseAsset() {
        val namesList = symbols.map { "${it.take(3)}/${it.drop(3)}  ·  ${names[it]}" }
        AlertDialog.Builder(this)
            .setTitle("Select market")
            .setItems(namesList.toTypedArray()) { _, which ->
                symbolIndex = which
                assetLabel?.text = "${symbols[which].take(3)}/${symbols[which].drop(3)}  ·  ${names[symbols[which]]}"
                price = 0.0
                candles.clear()
                chart?.setCandles(candles)
                fetchCandles()
                fetchTicker()
            }.show()
    }

    private fun fetchTicker() {
        val symbol = symbols[symbolIndex]
        thread {
            try {
                val conn = URL("https://api.binance.com/api/v3/ticker/price?symbol=$symbol").openConnection() as HttpURLConnection
                conn.connectTimeout = 7000
                conn.readTimeout = 7000
                conn.setRequestProperty("Accept", "application/json")
                val json = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val latest = org.json.JSONObject(json).getDouble("price")
                runOnUiThread {
                    previousPrice = if (price == 0.0) latest else price
                    price = latest
                    priceLabel?.text = formatPrice(latest)
                    val diff = if (previousPrice == 0.0) 0.0 else ((latest - previousPrice) / previousPrice) * 100.0
                    changeLabel?.text = String.format(Locale.US, "%+.3f%%   ·   Live market", diff)
                    changeLabel?.setTextColor(if (diff >= 0) green else red)
                    connectionLabel?.text = "● Live"
                    connectionLabel?.setTextColor(green)
                    chart?.updateLastPrice(latest)
                    settlePositions()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    connectionLabel?.text = "● Reconnecting"
                    connectionLabel?.setTextColor(red)
                }
            }
        }
    }

    private fun fetchCandles() {
        val symbol = symbols[symbolIndex]
        thread {
            try {
                val conn = URL("https://api.binance.com/api/v3/klines?symbol=$symbol&interval=1m&limit=70").openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
                conn.disconnect()
                val result = mutableListOf<Candle>()
                for (i in 0 until arr.length()) {
                    val k = arr.getJSONArray(i)
                    result.add(Candle(k.getString(1).toDouble(), k.getString(2).toDouble(), k.getString(3).toDouble(), k.getString(4).toDouble()))
                }
                runOnUiThread {
                    candles = result
                    chart?.setCandles(candles)
                }
            } catch (_: Exception) {
                runOnUiThread { connectionLabel?.text = "● Chart unavailable" }
            }
        }
    }

    private fun placeTrade(side: String) {
        if (price <= 0.0) {
            Toast.makeText(this, "Waiting for live market price.", Toast.LENGTH_SHORT).show()
            return
        }
        val stake = stakeInput?.text?.toString()?.toDoubleOrNull() ?: 0.0
        if (stake <= 0.0 || stake > balance) {
            Toast.makeText(this, "Enter a valid investment within your virtual balance.", Toast.LENGTH_SHORT).show()
            return
        }
        balance -= stake
        balanceLabel?.text = "$" + fmt.format(balance)
        positions.add(Position(side, stake, price, System.currentTimeMillis() + selectedExpiry * 1000))
        renderPositions()
        Toast.makeText(this, "$side position opened", Toast.LENGTH_SHORT).show()
    }

    private fun settlePositions() {
        val now = System.currentTimeMillis()
        val finished = positions.filter { it.expiry <= now }
        if (finished.isEmpty()) return
        finished.forEach { p ->
            val win = if (p.side == "UP") price > p.entry else price < p.entry
            val returned = if (win) p.stake * (1.0 + payout) else 0.0
            balance += returned
            val outcome = if (win) "WIN" else "LOSS"
            val color = if (win) green else red
            historyBox?.addView(text("${p.side}  ·  $outcome     ${formatPrice(p.entry)} → ${formatPrice(price)}     ${if (win) "+" else "-"}$${fmt.format(if (win) p.stake * payout else p.stake)}", 12f, color).apply {
                setPadding(0, dp(8), 0, dp(8))
            }, 0)
        }
        positions.removeAll(finished.toSet())
        balanceLabel?.text = "$" + fmt.format(balance)
        renderPositions()
    }

    private fun renderPositions() {
        historyBox?.removeAllViews()
        if (positions.isEmpty()) {
            historyBox?.addView(text("No open positions", 12f, muted).apply { setPadding(0, dp(8), 0, dp(8)) })
        } else positions.forEach { p ->
            val remaining = max(0L, (p.expiry - System.currentTimeMillis()) / 1000)
            historyBox?.addView(text("${p.side}  ·  ${fmt.format(p.stake)}     Entry ${formatPrice(p.entry)}     ${remaining}s", 12f, if (p.side == "UP") green else red).apply {
                setPadding(0, dp(8), 0, dp(8))
            })
        }
        if (completed.isNotEmpty()) {
            historyBox?.addView(text("RECENT", 10f, muted, true).apply { setPadding(0, dp(10), 0, dp(4)) })
            completed.take(10).forEach { line ->
                historyBox?.addView(text(line, 11f, white).apply { setPadding(0, dp(6), 0, dp(6)) })
            }
        }
    }

    private fun formatPrice(value: Double): String = if (value >= 1000) DecimalFormat("#,##0.00").format(value) else DecimalFormat("0.00000").format(value)

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    inner class CandleChart(context: android.content.Context) : View(context) {
        private val grid = android.graphics.Paint( android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 51, 67); strokeWidth = dp(1).toFloat() }
        private val wick = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = dp(1).toFloat() }
        private val body = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        private val label = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = dp(9).toFloat() }
        private var data: List<Candle> = emptyList()

        fun setCandles(items: List<Candle>) { data = items.toList(); invalidate() }
        fun updateLastPrice(value: Double) {
            if (data.isNotEmpty()) {
                val last = data.last()
                data = data.dropLast(1) + Candle(last.open, max(last.high, value), min(last.low, value), value)
                invalidate()
            }
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val left = dp(8).toFloat()
            val right = w - dp(52)
            val top = dp(12).toFloat()
            val bottom = h - dp(18)
            for (i in 0..4) {
                val y = top + (bottom - top) * i / 4f
                canvas.drawLine(left, y, right, y, grid)
            }
            for (i in 0..5) {
                val x = left + (right - left) * i / 5f
                canvas.drawLine(x, top, x, bottom, grid)
            }
            if (data.isEmpty()) {
                label.textSize = dp(12).toFloat()
                canvas.drawText("Loading market candles…", left + dp(12), h / 2f, label)
                return
            }
            val minP = data.minOf { it.low }
            val maxP = data.maxOf { it.high }
            val range = max(0.0000001, maxP - minP)
            fun y(v: Double) = (bottom - ((v - minP) / range).toFloat() * (bottom - top))
            val step = (right - left) / data.size
            val candleWidth = max(dp(2).toFloat(), step * 0.62f)
            data.forEachIndexed { i, c ->
                val x = left + i * step + step / 2f
                val color = if (c.close >= c.open) green else red
                wick.color = color
                body.color = color
                canvas.drawLine(x, y(c.high), x, y(c.low), wick)
                val y1 = y(max(c.open, c.close))
                val y2 = y(min(c.open, c.close))
                canvas.drawRect(x - candleWidth / 2f, y1, x + candleWidth / 2f, max(y1 + dp(2), y2), body)
            }
            label.textSize = dp(9).toFloat()
            for (i in 0..4) {
                val v = maxP - range * i / 4.0
                canvas.drawText(formatPrice(v), right + dp(4), top + (bottom - top) * i / 4f + dp(3), label)
            }
        }
    }
}
