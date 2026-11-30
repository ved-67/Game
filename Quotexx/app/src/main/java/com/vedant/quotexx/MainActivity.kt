package com.vedant.quotexx

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

data class Candle(val open: Double, val high: Double, val low: Double, val close: Double)
data class Position(val side: String, val symbol: String, val stake: Double, val entry: Double, val expiry: Long)
data class TradeRecord(val side: String, val symbol: String, val stake: Double, val entry: Double, val exit: Double, val result: Double, val time: Long)
data class ShowcaseTransaction(val id: String, val type: String, val detail: String, val amount: Double, val time: Long)

class MainActivity : Activity() {
    private val bg = Color.rgb(27, 31, 46)
    private val panel = Color.rgb(39, 44, 62)
    private val panel2 = Color.rgb(48, 54, 74)
    private val line = Color.rgb(65, 72, 94)
    private val muted = Color.rgb(155, 163, 183)
    private val green = Color.rgb(0, 178, 111)
    private val red = Color.rgb(230, 75, 72)
    private val blue = Color.rgb(43, 145, 245)
    private val white = Color.rgb(244, 246, 250)
    private val handler = Handler(Looper.getMainLooper())
    private val symbols = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT", "DOGEUSDT", "ADAUSDT")
    private val names = mapOf("BTCUSDT" to "Bitcoin", "ETHUSDT" to "Ethereum", "SOLUSDT" to "Solana", "BNBUSDT" to "BNB", "XRPUSDT" to "XRP", "DOGEUSDT" to "Dogecoin", "ADAUSDT" to "Cardano")
    private val intervals = listOf("1m", "5m", "15m", "30m", "1h", "4h")
    private val durations = listOf("00:05", "00:15", "00:30", "01:00", "05:00")
    private val durationSeconds = listOf(5L, 15L, 30L, 60L, 300L)
    private val fmt = DecimalFormat("#,##0.00")
    private var symbolIndex = 0
    private var interval = "1m"
    private var price = 0.0
    private var previousPrice = 0.0
    private var isShowcaseAccount = true
    private var demoBalance = 10000.0
    private var showcaseBalance = 50106.0
    private var balance: Double
        get() = if (isShowcaseAccount) showcaseBalance else demoBalance
        set(value) { if (isShowcaseAccount) showcaseBalance = value else demoBalance = value }
    private var payout = 0.81
    private var stake = 1.0
    private var durationIndex = 2
    private var candles = mutableListOf<Candle>()
    private val positions = mutableListOf<Position>()
    private val completed = mutableListOf<TradeRecord>()
    private val transactions = mutableListOf<ShowcaseTransaction>()
    private val marketPrices = mutableMapOf<String, Double>()
    private val chartCaches = mutableMapOf<String, MutableList<Candle>>()
    private fun chartCacheKey(symbol: String = symbols[symbolIndex], tf: String = interval) = symbol + "_" + tf
    private val marketValueViews = mutableMapOf<String, TextView>()
    private var tickerLoading = false
    private var candlesLoading = false
    private var page = "TRADE"
    private var bannerVisible = true
    private var root: LinearLayout? = null
    private var contentFrame: FrameLayout? = null
    private var balanceText: TextView? = null
    private var priceText: TextView? = null
    private var marketStatus: TextView? = null
    private var chart: CandleChart? = null
    private var assetText: TextView? = null
    private var stakeText: TextView? = null
    private var positionList: LinearLayout? = null
    private var profileName = "Trader"
    private val tickerTask = object : Runnable {
        override fun run() {
            fetchTicker()
            handler.postDelayed(this, 2500L)
        }
    }
    private val clockTask = object : Runnable {
        override fun run() {
            refreshOpenPositions()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        val prefs = getSharedPreferences("quotexx_demo", MODE_PRIVATE)
        demoBalance = prefs.getFloat("demoBalance", 10000f).toDouble()
        showcaseBalance = prefs.getFloat("showcaseBalance", 50106f).toDouble()
        isShowcaseAccount = prefs.getBoolean("showcase", true)
        profileName = prefs.getString("nickname", "Trader") ?: "Trader"
        restoreHistory(prefs.getString("history", "[]") ?: "[]")
        restoreTransactions(prefs.getString("transactions", "[]") ?: "[]")
        restoreMarketCache(prefs)
        seedShowcaseIfNeeded(prefs)
        buildShell()
        renderPage()
        fetchTicker()
        fetchCandles()
        fetchMarketSnapshot()
        handler.post(tickerTask)
        handler.post(clockTask)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun label(value: String, size: Float = 14f, color: Int = white, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun horizontal(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun vertical(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun panelBox(pad: Int = 12): LinearLayout = vertical().apply {
        setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        background = rounded(panel, 12)
    }
    private fun rounded(color: Int, radius: Int = 10): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    private fun divider(): View = View(this).apply { setBackgroundColor(line) }
    private fun add(parent: LinearLayout, child: View, height: Int = -2, weight: Float = 0f) {
        parent.addView(child, LinearLayout.LayoutParams(-1, height, weight))
    }
    private fun space(height: Int): View = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }

    private fun buildShell() {
        root = vertical().apply { setBackgroundColor(bg) }
        val header = horizontal().apply {
            setPadding(dp(12), dp(8), dp(10), dp(8))
            background = rounded(panel, 0)
        }
        val demo = label(if (isShowcaseAccount) "◈  REAL" else "◆  DEMO", 12f, if (isShowcaseAccount) Color.rgb(255, 190, 75) else Color.rgb(255, 174, 58), true)
        demo.setPadding(dp(9), dp(9), dp(9), dp(9))
        demo.background = rounded(panel2, 9)
        demo.setOnClickListener { showAccountMenu() }
        header.addView(demo)
        val balanceWrap = horizontal().apply {
            setPadding(dp(9), 0, dp(6), 0)
            background = rounded(panel2, 9)
        }
        balanceText = label(formatMoney(balance), 15f, white, true)
        balanceWrap.addView(balanceText)
        balanceWrap.addView(label("  ▾", 18f, white, true))
        balanceWrap.setOnClickListener { showAccountMenu() }
        val lpBalance = LinearLayout.LayoutParams(0, dp(40), 1f)
        lpBalance.marginStart = dp(6)
        header.addView(balanceWrap, lpBalance)
        val bell = label("♧  2", 16f, white, true).apply {
            gravity = Gravity.CENTER
            background = rounded(panel2, 9)
        }
        header.addView(bell, LinearLayout.LayoutParams(dp(48), dp(40)).apply { marginStart = dp(5) })
        val deposit = label("Deposit", 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(green, 8)
            setOnClickListener { showVirtualFundsDialog() }
        }
        header.addView(deposit, LinearLayout.LayoutParams(dp(68), dp(40)).apply { marginStart = dp(5) })
        add(root!!, header, dp(56))

        val banner = horizontal().apply {
            setPadding(dp(14), dp(9), dp(10), dp(9))
            background = rounded(Color.rgb(11, 143, 86), 24)
            gravity = Gravity.CENTER_VERTICAL
        }
        val bannerText = label("REAL ACCOUNT  ·  VIRTUAL FUNDS", 11f, Color.WHITE, true)
        banner.addView(bannerText, LinearLayout.LayoutParams(0, -2, 1f))
        val close = label("×", 24f, Color.WHITE, false).apply { gravity = Gravity.CENTER }
        banner.addView(close, LinearLayout.LayoutParams(dp(28), dp(26)))
        close.setOnClickListener { banner.visibility = View.GONE }
        val bannerHolder = LinearLayout(this).apply {
            setPadding(dp(10), dp(4), dp(10), dp(6))
            addView(banner, LinearLayout.LayoutParams(-1, dp(38)))
        }
        add(root!!, bannerHolder, dp(48))

        contentFrame = FrameLayout(this)
        root!!.addView(contentFrame, LinearLayout.LayoutParams(-1, 0, 1f))
        add(root!!, buildBottomNav(), dp(58))
        setContentView(root)
    }

    private fun buildBottomNav(): LinearLayout {
        val nav = horizontal().apply {
            gravity = Gravity.CENTER
            setBackgroundColor(panel)
            setPadding(dp(3), dp(4), dp(3), dp(4))
        }
        val items = listOf("⌁\nTrade", "◷\nHistory", "◎\nMarket", "●\nProfile", "•••\nMore")
        val keys = listOf("TRADE", "HISTORY", "MARKET", "PROFILE", "MORE")
        items.forEachIndexed { i, title ->
            val item = label(title, 10f, if (page == keys[i]) white else muted, true)
            item.gravity = Gravity.CENTER
            nav.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
            item.setOnClickListener {
                page = keys[i]
                renderPage()
                refreshNav()
            }
        }
        return nav
    }

    private fun refreshNav() {
        val nav = root?.getChildAt(root!!.childCount - 1) as? LinearLayout ?: return
        val keys = listOf("TRADE", "HISTORY", "MARKET", "PROFILE", "MORE")
        for (i in 0 until nav.childCount) {
            (nav.getChildAt(i) as? TextView)?.setTextColor(if (page == keys[i]) white else muted)
        }
    }

    private fun renderPage() {
        val frame = contentFrame ?: return
        frame.removeAllViews()
        val body = when (page) {
            "TRADE" -> tradePage()
            "HISTORY" -> historyPage()
            "MARKET" -> marketPage()
            "PROFILE" -> profilePage()
            "MORE" -> morePage()
            "ANALYTICS" -> analyticsPage()
            "SIGNALS" -> simplePage("Signals", "No active signals", "Market signals will appear here when available.")
            "ACTIVITY" -> historyPage()
            "SETTINGS" -> settingsPage()
            "PAYMENTS" -> paymentsPage()
            else -> tradePage()
        }
        frame.addView(body, FrameLayout.LayoutParams(-1, -1))
        refreshNav()
    }

    private fun scrollPage(content: View): ScrollView = ScrollView(this).apply {
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_NEVER
        addView(content)
    }

    private fun tradePage(): View {
        val column = vertical().apply { setPadding(dp(10), dp(6), dp(10), dp(8)) }
        val asset = horizontal().apply {
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(panel, 10)
        }
        val flags = label("◉", 20f, blue, true)
        asset.addView(flags)
        val assetInfo = vertical().apply { setPadding(dp(8), 0, 0, 0) }
        assetText = label(assetName(), 15f, white, true)
        assetInfo.addView(assetText)
        assetInfo.addView(label("LIVE MARKET  ·  CRYPTO", 9f, muted, true))
        asset.addView(assetInfo, LinearLayout.LayoutParams(0, -2, 1f))
        val select = label("81%  ▾", 14f, Color.rgb(255, 177, 59), true).apply { gravity = Gravity.CENTER }
        asset.addView(select, LinearLayout.LayoutParams(dp(74), dp(42)))
        select.setOnClickListener { chooseAsset() }
        add(column, asset, dp(58))

        val priceRow = horizontal().apply { setPadding(dp(4), dp(6), dp(4), dp(4)) }
        val prices = vertical()
        priceText = label(if (price > 0) formatPrice(price) else "Connecting…", 22f, white, true)
        prices.addView(priceText)
        marketStatus = label(if (price > 0) "● Cached · Updating" else "● Connecting to market", 10f, if (price > 0) green else muted)
        prices.addView(marketStatus)
        priceRow.addView(prices, LinearLayout.LayoutParams(0, -2, 1f))
        priceRow.addView(label("UTC  " + SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()), 10f, muted))
        add(column, priceRow, dp(54))

        chart = CandleChart(this).apply { setBackgroundColor(bg) }
        chart!!.setCandles(candles)
        add(column, chart!!, dp(390))
        val tf = horizontal().apply { gravity = Gravity.CENTER; setPadding(0, dp(2), 0, dp(2)) }
        intervals.forEach { value ->
            val item = label(value, 11f, if (interval == value) blue else muted, interval == value)
            item.gravity = Gravity.CENTER
            tf.addView(item, LinearLayout.LayoutParams(0, dp(34), 1f))
            item.setOnClickListener {
                interval = value
                candles.clear()
                candles.addAll(chartCaches[chartCacheKey()].orEmpty())
                renderPage()
                fetchCandles()
            }
        }
        add(column, tf, dp(36))

        val controls = panelBox(10)
        val row = horizontal()
        val left = vertical()
        left.addView(label("Timer", 11f, muted))
        val timer = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, durations)
            setSelection(durationIndex)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { durationIndex = position }
            }
        }
        left.addView(timer, LinearLayout.LayoutParams(-1, dp(43)))
        row.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        val right = vertical().apply { setPadding(dp(10), 0, 0, 0) }
        right.addView(label("Investment", 11f, muted))
        val invest = horizontal().apply {
            background = rounded(panel2, 8)
            gravity = Gravity.CENTER
        }
        val minus = label("−", 22f, white, true).apply { gravity = Gravity.CENTER }
        invest.addView(minus, LinearLayout.LayoutParams(dp(38), dp(43)))
        stakeText = label("$" + fmt.format(stake), 16f, white, true).apply { gravity = Gravity.CENTER }
        stakeText?.text = formatMoney(stake)
        invest.addView(stakeText, LinearLayout.LayoutParams(0, dp(43), 1f))
        val plus = label("+", 22f, white, true).apply { gravity = Gravity.CENTER }
        invest.addView(plus, LinearLayout.LayoutParams(dp(38), dp(43)))
        minus.setOnClickListener { stake = max(1.0, stake - 1.0); stakeText?.text = formatMoney(stake) }
        plus.setOnClickListener { stake = min(1000.0, stake + 1.0); stakeText?.text = formatMoney(stake) }
        right.addView(invest)
        row.addView(right, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(row)
        val payoutRow = horizontal().apply { setPadding(0, dp(8), 0, dp(5)) }
        payoutRow.addView(label("Payout", 12f, muted), LinearLayout.LayoutParams(0, -2, 1f))
        payoutRow.addView(label(fmt.format(payout * 100) + "%  ·  " + formatMoney(stake * (1.0 + payout)), 13f, white, true))
        controls.addView(payoutRow)
        val buttons = horizontal()
        val up = label("Buy   ↑", 16f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(green, 8)
            setPadding(0, dp(13), 0, dp(13))
        }
        val down = label("Sell   ↓", 16f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(red, 8)
            setPadding(0, dp(13), 0, dp(13))
        }
        buttons.addView(up, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
        buttons.addView(down, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(5) })
        up.setOnClickListener { openPracticePosition("UP") }
        down.setOnClickListener { openPracticePosition("DOWN") }
        controls.addView(buttons)
        add(column, controls)
        val activeHeader = horizontal().apply { setPadding(dp(4), dp(10), dp(4), dp(4)) }
        activeHeader.addView(label("Open trades", 14f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        activeHeader.addView(label(positions.size.toString(), 12f, muted, true))
        column.addView(activeHeader)
        positionList = vertical()
        column.addView(positionList)
        refreshOpenPositions()
        return scrollPage(column)
    }

    private fun assetName(): String {
        val s = symbols[symbolIndex]
        return s.substring(0, s.length - 4) + "/" + s.substring(s.length - 4) + "   " + (names[s] ?: s)
    }

    private fun chooseAsset() {
        val options = symbols.map { s ->
            s.substring(0, s.length - 4) + "/" + s.substring(s.length - 4) + "   ·   " + (names[s] ?: s)
        }
        AlertDialog.Builder(this)
            .setTitle("Select market")
            .setItems(options.toTypedArray()) { _, which ->
                symbolIndex = which
                price = marketPrices[symbols[symbolIndex]] ?: 0.0
                candles.clear()
                candles.addAll(chartCaches[chartCacheKey()].orEmpty())
                renderPage()
                fetchCandles()
                fetchTicker()
            }.show()
    }

    private fun marketPage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(10)) }
        c.addView(label("Markets", 22f, white, true))
        c.addView(label("Live crypto prices", 12f, muted))
        c.addView(space(10))
        symbols.forEachIndexed { index, sym ->
            val row = horizontal().apply {
                setPadding(dp(12), dp(11), dp(12), dp(11))
                background = rounded(panel, 10)
            }
            val col = vertical()
            col.addView(label(sym.substring(0, sym.length - 4) + "/" + sym.substring(sym.length - 4), 14f, white, true))
            col.addView(label(names[sym] ?: sym, 10f, muted))
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            val value = marketPrices[sym]?.let { formatPrice(it) } ?: if (index == symbolIndex && price > 0) formatPrice(price) else "Loading…"
            val valueView = label(value, 13f, white, true)
            marketValueViews[sym] = valueView
            row.addView(valueView)
            c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
            row.setOnClickListener {
                symbolIndex = index
                price = marketPrices[symbols[symbolIndex]] ?: 0.0
                candles.clear()
                candles.addAll(chartCaches[chartCacheKey()].orEmpty())
                page = "TRADE"
                renderPage()
                fetchCandles()
                fetchTicker()
            }
        }
        return scrollPage(c)
    }

    private fun historyPage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(label("Trades", 22f, white, true))
        c.addView(label(if (isShowcaseAccount) "Virtual account activity" else "Demo activity", 12f, muted))
        c.addView(space(12))
        val stats = horizontal()
        stats.addView(statCard("TOTAL", completed.size.toString()), LinearLayout.LayoutParams(0, dp(76), 1f).apply { marginEnd = dp(5) })
        stats.addView(statCard("OPEN", positions.size.toString()), LinearLayout.LayoutParams(0, dp(76), 1f).apply { marginStart = dp(5); marginEnd = dp(5) })
        stats.addView(statCard("WIN RATE", winRate() + "%"), LinearLayout.LayoutParams(0, dp(76), 1f).apply { marginStart = dp(5) })
        c.addView(stats)
        c.addView(space(12))
        if (completed.isEmpty()) {
            c.addView(panelBox().apply {
                addView(label("No completed trades yet", 14f, white, true))
                addView(label("Your practice activity will appear here.", 11f, muted))
            })
        } else {
            completed.take(100).forEach { record ->
                val row = panelBox(12)
                val top = horizontal()
                top.addView(label(record.symbol, 14f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
                top.addView(label((if (record.result >= 0) "+" else "−") + formatMoney(kotlin.math.abs(record.result)), 14f, if (record.result >= 0) green else red, true))
                row.addView(top)
                val detail = horizontal().apply { setPadding(0, dp(7), 0, 0) }
                detail.addView(label(record.side + "  ·  " + formatPrice(record.entry) + " → " + formatPrice(record.exit), 11f, muted), LinearLayout.LayoutParams(0, -2, 1f))
                detail.addView(label(SimpleDateFormat("dd MMM  HH:mm", Locale.US).format(Date(record.time)), 10f, muted))
                row.addView(detail)
                row.addView(label("SIMULATED RESULT  ·  SAMPLE DATA", 9f, muted, true).apply { setPadding(0, dp(6), 0, 0) })
                c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
            }
        }
        return scrollPage(c)
    }

    private fun statCard(caption: String, value: String): View = panelBox(9).apply {
        addView(label(caption, 9f, muted, true))
        addView(label(value, 18f, white, true))
    }

    private fun paymentsPage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(horizontal().apply {
            addView(label("Payments", 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("SAMPLE", 10f, Color.rgb(255, 190, 75), true))
        })
        c.addView(label("Transaction ID                                      Amount", 11f, muted, true))
        c.addView(space(8))
        if (transactions.isEmpty()) {
            c.addView(panelBox().apply { addView(label("No activity", 14f, white, true)) })
        } else {
            transactions.sortedByDescending { it.time }.forEach { t ->
                val row = panelBox(12)
                val top = horizontal()
                top.addView(label(t.id, 12f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
                top.addView(label((if (t.amount >= 0) "+" else "−") + "₹" + fmt.format(kotlin.math.abs(t.amount)), 14f, if (t.amount >= 0) green else red, true))
                row.addView(top)
                val mid = horizontal().apply { setPadding(0, dp(5), 0, 0) }
                mid.addView(label(SimpleDateFormat("dd/MM/yyyy, HH:mm:ss", Locale.US).format(Date(t.time)), 11f, muted), LinearLayout.LayoutParams(0, -2, 1f))
                mid.addView(label(t.type, 11f, white))
                row.addView(mid)
                row.addView(label("SIMULATED  ·  " + t.detail, 10f, Color.rgb(255, 190, 75), true).apply { setPadding(0, dp(6), 0, 0) })
                row.addView(label("Sample record · Not a payment", 9f, muted))
                c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
            }
        }
        return scrollPage(c)
    }

    private fun profilePage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        val titleRow = horizontal()
        titleRow.addView(label("My account", 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(label(if (isShowcaseAccount) "REAL · VIRTUAL FUNDS" else "DEMO", 11f, if (isShowcaseAccount) Color.rgb(255, 190, 75) else green, true))
        c.addView(titleRow)
        c.addView(space(14))
        c.addView(label("Personal data", 16f, white, true))
        c.addView(space(8))
        c.addView(panelBox().apply {
            addView(label("◉   " + profileName, 17f, white, true))
            addView(label("Real account view  ·  ID: QX-SAMPLE-50106", 11f, muted))
            addView(label("SAMPLE PROFILE  ·  NOT VERIFIED", 10f, Color.rgb(255, 190, 75), true))
        })
        c.addView(space(12))
        c.addView(label("Nickname", 11f, muted))
        val nickname = EditText(this).apply {
            setText(profileName)
            setTextColor(white)
            textSize = 15f
            setSingleLine(true)
            setPadding(dp(12), 0, dp(12), 0)
            background = rounded(panel, 8)
        }
        c.addView(nickname, LinearLayout.LayoutParams(-1, dp(48)))
        c.addView(space(8))
        c.addView(label("First name", 11f, muted))
        c.addView(label(profileName, 15f, white).apply { setPadding(dp(12), dp(12), 0, dp(12)); background = rounded(panel, 8) })
        c.addView(space(8))
        c.addView(label("Last name", 11f, muted))
        c.addView(label("Sample", 15f, white).apply { setPadding(dp(12), dp(12), 0, dp(12)); background = rounded(panel, 8) })
        c.addView(space(8))
        c.addView(label("Date of birth", 11f, muted))
        c.addView(label("mm/dd/yyyy", 15f, muted).apply { setPadding(dp(12), dp(12), 0, dp(12)); background = rounded(panel, 8) })
        c.addView(space(8))
        c.addView(label("Email", 11f, muted))
        c.addView(label("showcase@example.invalid   ·   Sample", 13f, muted).apply { setPadding(dp(12), dp(12), 0, dp(12)); background = rounded(panel, 8) })
        c.addView(space(8))
        c.addView(label("Country", 11f, muted))
        c.addView(label("India", 15f, white).apply { setPadding(dp(12), dp(12), 0, dp(12)); background = rounded(panel, 8) })
        c.addView(space(14))
        val save = actionButton("Save changes", blue)
        c.addView(save, LinearLayout.LayoutParams(-1, dp(46)))
        save.setOnClickListener {
            profileName = nickname.text.toString().trim().ifBlank { "Trader" }
            getSharedPreferences("quotexx_demo", MODE_PRIVATE).edit().putString("nickname", profileName).apply()
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }
        c.addView(space(10))
        c.addView(label("Account settings", 16f, white, true))
        c.addView(menuRow("Language", "English") {})
        c.addView(menuRow("Theme", "Dark") {})
        return scrollPage(c)
    }

    private fun morePage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(10)) }
        c.addView(label("More", 23f, white, true))
        c.addView(space(10))
        c.addView(menuRow("▣   Market", "›") { page = "MARKET"; renderPage() })
        c.addView(menuRow("◔   Analytics", "›") { page = "ANALYTICS"; renderPage() })
        c.addView(menuRow("▥   TOP", "›") { page = "ANALYTICS"; renderPage() })
        c.addView(menuRow("◉   Signals", "›") { page = "SIGNALS"; renderPage() })
        c.addView(space(10))
        c.addView(menuRow("Payments", "›") { page = "PAYMENTS"; renderPage() })
        c.addView(menuRow("Trades", "›") { page = "HISTORY"; renderPage() })
        c.addView(menuRow("Withdrawal", "›") { showVirtualFundsDialog() })
        c.addView(menuRow("Settings", "›") { page = "SETTINGS"; renderPage() })
        c.addView(space(18))
        c.addView(label(if (isShowcaseAccount) "SHOWCASE ACCOUNT" else "DEMO ACCOUNT", 10f, Color.rgb(255, 190, 75), true))
        c.addView(label("All balances, transactions and trade records shown here are simulated sample data.", 11f, muted))
        return scrollPage(c)
    }

    private fun menuRow(title: String, value: String, action: () -> Unit): View {
        val row = horizontal().apply {
            setPadding(dp(13), dp(13), dp(13), dp(13))
            background = rounded(panel, 9)
        }
        row.addView(label(title, 14f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(label(value, 15f, muted))
        row.setOnClickListener { action() }
        row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) }
        return row
    }

    private fun analyticsPage(): View {
        val total = completed.size
        val wins = completed.count { it.result > 0 }
        val losses = completed.count { it.result < 0 }
        val net = completed.sumOf { it.result }
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(horizontal().apply {
            addView(label("Analytics", 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("‹ Back", 13f, blue, true).apply { setOnClickListener { page = "MORE"; renderPage() } })
        })
        c.addView(space(12))
        c.addView(statCard("TOTAL TRADES", total.toString()))
        c.addView(space(8))
        val r = horizontal()
        r.addView(statCard("WINS", wins.toString()), LinearLayout.LayoutParams(0, dp(72), 1f).apply { marginEnd = dp(5) })
        r.addView(statCard("LOSSES", losses.toString()), LinearLayout.LayoutParams(0, dp(72), 1f).apply { marginStart = dp(5) })
        c.addView(r)
        c.addView(space(8))
        c.addView(panelBox().apply {
            addView(label("Net practice result", 11f, muted))
            addView(label((if (net >= 0) "+" else "") + "$" + fmt.format(net), 24f, if (net >= 0) green else red, true))
        })
        return scrollPage(c)
    }

    private fun simplePage(title: String, subtitle: String, desc: String): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(horizontal().apply {
            addView(label(title, 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("‹ Back", 13f, blue, true).apply { setOnClickListener { page = "MORE"; renderPage() } })
        })
        c.addView(space(12))
        c.addView(panelBox().apply {
            addView(label(subtitle, 15f, white, true))
            addView(label(desc, 12f, muted))
        })
        return scrollPage(c)
    }

    private fun settingsPage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(horizontal().apply {
            addView(label("Settings", 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("‹ Back", 13f, blue, true).apply { setOnClickListener { page = "MORE"; renderPage() } })
        })
        c.addView(space(12))
        c.addView(menuRow("Reset practice account", "↻") {
            AlertDialog.Builder(this)
                .setTitle("Reset practice account?")
                .setMessage("Your virtual balance will return to $10,000 and practice history will be cleared.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset") { _, _ ->
                    balance = 10000.0
                    completed.clear()
                    positions.clear()
                    persist()
                    renderPage()
                    updateBalance()
                }.show()
        })
        c.addView(menuRow("Dark appearance", "On") {})
        return scrollPage(c)
    }

    private fun actionButton(title: String, color: Int): TextView = label(title, 14f, Color.WHITE, true).apply {
        gravity = Gravity.CENTER
        background = rounded(color, 8)
    }

    private fun openPracticePosition(side: String) {
        if (price <= 0.0) {
            Toast.makeText(this, "Waiting for live market data", Toast.LENGTH_SHORT).show()
            return
        }
        if (stake <= 0.0 || stake > balance) {
            Toast.makeText(this, "Choose an amount within your demo balance", Toast.LENGTH_SHORT).show()
            return
        }
        balance -= stake
        positions.add(Position(side, symbols[symbolIndex], stake, price, System.currentTimeMillis() + durationSeconds[durationIndex] * 1000L))
        persist()
        updateBalance()
        refreshOpenPositions()
    }

    private fun refreshOpenPositions() {
        val list = positionList ?: return
        list.removeAllViews()
        if (positions.isEmpty()) {
            list.addView(label("No open trades", 11f, muted).apply { setPadding(dp(4), dp(6), 0, dp(6)) })
            return
        }
        positions.toList().forEach { p ->
            val row = horizontal().apply {
                setPadding(dp(10), dp(9), dp(10), dp(9))
                background = rounded(panel, 8)
            }
            val remain = max(0L, (p.expiry - System.currentTimeMillis() + 999L) / 1000L)
            row.addView(label(p.symbol + "   " + p.side, 12f, if (p.side == "UP") green else red, true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label(remain.toString() + "s", 12f, white, true))
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })
        }
        settlePositions()
    }

    private fun settlePositions() {
        val now = System.currentTimeMillis()
        val finished = positions.filter { it.expiry <= now && price > 0 }
        if (finished.isEmpty()) return
        finished.forEach { p ->
            val win = if (p.side == "UP") price > p.entry else price < p.entry
            val amount = if (win) p.stake * payout else -p.stake
            val returned = if (win) p.stake * (1.0 + payout) else 0.0
            balance += returned
            completed.add(0, TradeRecord(p.side, p.symbol, p.stake, p.entry, price, amount, now))
            transactions.add(0, ShowcaseTransaction("SAMPLE-TRD-" + now.toString().takeLast(6), "Practice result", p.symbol + " · " + p.side, amount, now))
        }
        positions.removeAll(finished.toSet())
        persist()
        updateBalance()
        if (page == "HISTORY" || page == "ACTIVITY" || page == "ANALYTICS") renderPage()
        refreshOpenPositions()
    }

    private fun updateBalance() {
        balanceText?.text = formatMoney(balance)
    }

    private fun persist() {
        val arr = JSONArray()
        completed.take(100).forEach { t ->
            arr.put(JSONObject().put("side", t.side).put("symbol", t.symbol).put("stake", t.stake)
                .put("entry", t.entry).put("exit", t.exit).put("result", t.result).put("time", t.time))
        }
        val tx = JSONArray()
        transactions.take(100).forEach { t ->
            tx.put(JSONObject().put("id", t.id).put("type", t.type).put("detail", t.detail).put("amount", t.amount).put("time", t.time))
        }
        getSharedPreferences("quotexx_demo", MODE_PRIVATE).edit()
            .putFloat("demoBalance", demoBalance.toFloat())
            .putFloat("showcaseBalance", showcaseBalance.toFloat())
            .putBoolean("showcase", isShowcaseAccount)
            .putString("history", arr.toString())
            .putString("transactions", tx.toString())
            .apply()
    }

    private fun restoreHistory(raw: String) {
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                completed.add(TradeRecord(o.getString("side"), o.getString("symbol"), o.getDouble("stake"),
                    o.getDouble("entry"), o.getDouble("exit"), o.getDouble("result"), o.getLong("time")))
            }
        } catch (_: Exception) { completed.clear() }
    }

    private fun restoreTransactions(raw: String) {
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                transactions.add(ShowcaseTransaction(o.getString("id"), o.getString("type"), o.getString("detail"), o.getDouble("amount"), o.getLong("time")))
            }
        } catch (_: Exception) { transactions.clear() }
    }

    private fun seedShowcaseIfNeeded(prefs: android.content.SharedPreferences) {
        if (prefs.getBoolean("showcaseSeeded", false)) return
        completed.clear()
        transactions.clear()
        val now = System.currentTimeMillis()
        val samples = listOf(
            TradeRecord("UP", "USD/ZAR (OTC)", 5000.0, 18.421, 18.489, 12700.0, now - 7200000L),
            TradeRecord("DOWN", "CAD/CHF (OTC)", 4000.0, 0.6421, 0.6415, 8400.0, now - 6100000L),
            TradeRecord("UP", "EUR/JPY", 7000.0, 162.440, 162.510, 15300.0, now - 4900000L),
            TradeRecord("UP", "GBP/USD", 3000.0, 1.2710, 1.2721, 4200.0, now - 3500000L),
            TradeRecord("DOWN", "USD/JPY", 1000.0, 149.210, 149.260, -494.0, now - 1700000L)
        )
        completed.addAll(samples.sortedByDescending { it.time })
        transactions.add(ShowcaseTransaction("SAMPLE-DEP-001", "Deposit", "Virtual top-up · Showcase", 10000.0, now - 8500000L))
        samples.forEachIndexed { index, t ->
            transactions.add(ShowcaseTransaction("SAMPLE-PAY-00" + (index + 1), "Practice result", t.symbol + " · " + t.side, t.result, t.time))
        }
        showcaseBalance = 50106.0
        prefs.edit().putBoolean("showcaseSeeded", true).putFloat("showcaseBalance", showcaseBalance.toFloat()).apply()
        persist()
    }

    private fun formatMoney(amount: Double): String = (if (isShowcaseAccount) "₹" else "$") + fmt.format(amount)

    private fun winRate(): String {
        if (completed.isEmpty()) return "0"
        return ((completed.count { it.result > 0 } * 100) / completed.size).toString()
    }

    private fun showAccountMenu() {
        val options = arrayOf(
            (if (isShowcaseAccount) "✓  REAL · " else "   REAL · ") + "₹" + fmt.format(showcaseBalance),
            (if (!isShowcaseAccount) "✓  DEMO · " else "   DEMO · ") + "$" + fmt.format(demoBalance)
        )
        AlertDialog.Builder(this).setTitle("Switch account")
            .setItems(options) { _, which ->
                isShowcaseAccount = (which == 0)
                persist()
                updateBalance()
                buildShell()
                renderPage()
            }.show()
    }

    private fun showVirtualFundsDialog() {
        AlertDialog.Builder(this)
            .setTitle("Virtual funds")
            .setMessage("This showcase profile uses simulated funds and sample activity only. No payment or withdrawal is processed.")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun fetchTicker() {
        if (tickerLoading) return
        tickerLoading = true
        val symbol = symbols[symbolIndex]
        thread {
            try {
                val conn = URL("https://api.binance.com/api/v3/ticker/price?symbol=" + symbol).openConnection() as HttpURLConnection
                conn.connectTimeout = 7000
                conn.readTimeout = 7000
                conn.setRequestProperty("Accept", "application/json")
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val latest = JSONObject(raw).getDouble("price")
                runOnUiThread {
                    tickerLoading = false
                    marketPrices[symbol] = latest
                    marketValueViews[symbol]?.text = formatPrice(latest)
                    persistMarketCache()
                    if (symbol != symbols[symbolIndex]) return@runOnUiThread
                    previousPrice = if (price == 0.0) latest else price
                    price = latest
                    priceText?.text = formatPrice(latest)
                    val diff = if (previousPrice == 0.0) 0.0 else (latest - previousPrice) * 100.0 / previousPrice
                    marketStatus?.text = String.format(Locale.US, "● LIVE  %+.3f%%", diff)
                    marketStatus?.setTextColor(if (diff >= 0) green else red)
                    chart?.updateLastPrice(latest)
                    settlePositions()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    tickerLoading = false
                    marketStatus?.text = "● RECONNECTING"
                    marketStatus?.setTextColor(red)
                }
            }
        }
    }

    private fun fetchCandles() {
        if (candlesLoading) return
        candlesLoading = true
        val symbol = symbols[symbolIndex]
        val selectedInterval = interval
        thread {
            try {
                val conn = URL("https://api.binance.com/api/v3/klines?symbol=" + symbol + "&interval=" + selectedInterval + "&limit=70").openConnection() as HttpURLConnection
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
                    candlesLoading = false
                    if (selectedInterval == interval && symbol == symbols[symbolIndex]) {
                        candles = result
                        chartCaches[chartCacheKey(symbol, selectedInterval)] = result
                        chart?.setCandles(result)
                        persistMarketCache()
                    } else {
                        handler.post { fetchCandles() }
                    }
                }
            } catch (_: Exception) {
                runOnUiThread { candlesLoading = false; marketStatus?.text = "● CHART UNAVAILABLE" }
            }
        }
    }

    private fun fetchMarketSnapshot() {
        thread {
            try {
                val conn = URL("https://api.binance.com/api/v3/ticker/price").openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
                conn.disconnect()
                val wanted = symbols.toSet()
                val updates = mutableMapOf<String, Double>()
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val sym = item.getString("symbol")
                    if (sym in wanted) updates[sym] = item.getString("price").toDouble()
                }
                runOnUiThread {
                    marketPrices.putAll(updates)
                    updates.forEach { (sym, value) -> marketValueViews[sym]?.text = formatPrice(value) }
                    persistMarketCache()
                }
            } catch (_: Exception) { /* Existing cached quotes remain visible. */ }
        }
    }

    private fun restoreMarketCache(prefs: android.content.SharedPreferences) {
        try {
            val obj = JSONObject(prefs.getString("marketCache", "{}") ?: "{}")
            symbols.forEach { sym -> if (obj.has(sym)) marketPrices[sym] = obj.getDouble(sym) }
            val all = JSONObject(prefs.getString("chartCaches", "{}") ?: "{}")
            val keys = all.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val arr = all.getJSONArray(key)
                val items = mutableListOf<Candle>()
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    items.add(Candle(c.getDouble("o"), c.getDouble("h"), c.getDouble("l"), c.getDouble("c")))
                }
                chartCaches[key] = items
            }
            candles.addAll(chartCaches[chartCacheKey()].orEmpty())
            price = marketPrices[symbols[symbolIndex]] ?: 0.0
            previousPrice = price
        } catch (_: Exception) { /* First launch has no cached data yet. */ }
    }

    private fun persistMarketCache() {
        val obj = JSONObject()
        marketPrices.forEach { (key, value) -> obj.put(key, value) }
        chartCaches[chartCacheKey()] = candles.takeLast(80).toMutableList()
        val allCharts = JSONObject()
        chartCaches.forEach { (key, items) ->
            val arr = JSONArray()
            items.takeLast(80).forEach { c -> arr.put(JSONObject().put("o", c.open).put("h", c.high).put("l", c.low).put("c", c.close)) }
            allCharts.put(key, arr)
        }
        getSharedPreferences("quotexx_demo", MODE_PRIVATE).edit()
            .putString("marketCache", obj.toString())
            .putString("chartCaches", allCharts.toString())
            .apply()
    }

    private fun formatPrice(v: Double): String = if (v >= 1000) DecimalFormat("#,##0.00").format(v) else DecimalFormat("0.00000").format(v)

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    inner class CandleChart(context: android.content.Context) : View(context) {
        private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(55, 62, 82); strokeWidth = dp(1).toFloat() }
        private val wick = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = dp(1.2f.toInt()).toFloat() }
        private val body = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = dp(10).toFloat() }
        private val currentLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 213, 228)
            strokeWidth = dp(1).toFloat()
            pathEffect = DashPathEffect(floatArrayOf(dp(7).toFloat(), dp(5).toFloat()), 0f)
        }
        private val expiryLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 213, 228)
            strokeWidth = dp(1).toFloat()
            pathEffect = DashPathEffect(floatArrayOf(dp(6).toFloat(), dp(5).toFloat()), 0f)
        }
        private var data: List<Candle> = emptyList()

        fun setCandles(items: List<Candle>) { data = items.toList(); invalidate() }
        fun updateLastPrice(value: Double) {
            if (data.isNotEmpty()) {
                val last = data.last()
                data = data.dropLast(1) + Candle(last.open, max(last.high, value), min(last.low, value), value)
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val left = dp(3).toFloat()
            val right = w - dp(60)
            val top = dp(8).toFloat()
            val bottom = h - dp(10)
            for (i in 0..4) {
                val y = top + (bottom - top) * i / 4f
                canvas.drawLine(left, y, right, y, grid)
            }
            for (i in 0..5) {
                val x = left + (right - left) * i / 5f
                canvas.drawLine(x, top, x, bottom, grid)
            }
            val expiryX = right - dp(38).toFloat()
            canvas.drawLine(expiryX, top, expiryX, bottom, expiryLine)
            val watermark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 180, 190, 215); textSize = dp(78).toFloat(); typeface = Typeface.create("sans-serif", Typeface.BOLD) }
            canvas.drawText("QX", left + dp(55), top + (bottom - top) * 0.55f, watermark)
            if (data.isEmpty()) {
                canvas.drawText("Loading market data…", left + dp(12), h / 2f, textPaint)
                return
            }
            val low = data.minOf { it.low }
            val high = data.maxOf { it.high }
            val range = max(0.0000001, high - low)
            fun y(v: Double): Float = bottom - ((v - low) / range).toFloat() * (bottom - top)
            val step = (right - left) / data.size
            val candleWidth = max(dp(2).toFloat(), step * 0.62f)
            data.forEachIndexed { i, candle ->
                val x = left + i * step + step / 2f
                val up = candle.close >= candle.open
                val c = if (up) green else red
                wick.color = c
                body.color = c
                canvas.drawLine(x, y(candle.high), x, y(candle.low), wick)
                val y1 = y(max(candle.open, candle.close))
                val y2 = y(min(candle.open, candle.close))
                canvas.drawRect(x - candleWidth / 2f, y1, x + candleWidth / 2f, max(y1 + dp(2), y2), body)
            }
            for (i in 0..4) {
                val axisValue = high - range * i / 4.0
                canvas.drawText(formatPrice(axisValue), right + dp(4), top + (bottom - top) * i / 4f + dp(3), textPaint)
            }
            val last = data.last().close
            canvas.drawLine(left, y(last), right, y(last), currentLine)
            val markerY = y(last)
            val pill = android.graphics.Paint(Paint.ANTI_ALIAS_FLAG).apply { color = blue }
            canvas.drawRoundRect(right + dp(1).toFloat(), markerY - dp(11), w - dp(1).toFloat(), markerY + dp(11), dp(7).toFloat(), dp(7).toFloat(), pill)
            textPaint.color = Color.WHITE
            textPaint.textSize = dp(9).toFloat()
            canvas.drawText(formatPrice(last), right + dp(5), markerY + dp(3), textPaint)
            textPaint.color = muted
            textPaint.textSize = dp(10).toFloat()
        }
    }
}