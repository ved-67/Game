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
data class TradeRecord(val side: String, val symbol: String, val stake: Double, val entry: Double, val exit: Double, val result: Double, val time: Long, val idea: Boolean = false, val duration: String = "00:15")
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
    private var showcaseBalance = 40106.0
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
    private var historyFilter = "ALL"
    private var paymentFilter = "ALL"
    private val localChat = mutableListOf("Quick Trade Support: Welcome to the local showcase chat.")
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
        showcaseBalance = prefs.getFloat("showcaseBalance", 40106f).toDouble()
        if (!prefs.getBoolean("accountBalanceV3", false)) {
            showcaseBalance = 40106.0
            prefs.edit().putFloat("showcaseBalance", showcaseBalance.toFloat()).putBoolean("accountBalanceV3", true).apply()
        }
        isShowcaseAccount = prefs.getBoolean("showcase", true)
        profileName = prefs.getString("nickname", "Trader") ?: "Trader"
        restoreHistory(prefs.getString("history", "[]") ?: "[]")
        restoreTransactions(prefs.getString("transactions", "[]") ?: "[]")
        if (!prefs.getBoolean("historyTotalsV3", false)) {
            val oldSeedIndex = completed.indexOfFirst { it.symbol == "USD/ZAR (OTC)" && it.result > 10000.0 }
            if (oldSeedIndex >= 0) {
                completed[oldSeedIndex] = completed[oldSeedIndex].copy(result = 2700.0)
                for (i in transactions.indices) {
                    val tx = transactions[i]
                    if (tx.type.contains("result", true) && tx.detail.contains("USD/ZAR (OTC)")) {
                        transactions[i] = tx.copy(amount = 2700.0)
                    }
                }
            }
            prefs.edit().putBoolean("historyTotalsV3", true).apply()
            persist()
        }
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
            setOnClickListener { AlertDialog.Builder(this@MainActivity).setTitle("Notifications").setMessage("Welcome to Quick Trade. Market data refreshes when connected. Practice mode is active; all balances and sample records are virtual.").setPositiveButton("OK", null).show() }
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
        val bannerText = label("PRACTICE", 11f, Color.WHITE, true)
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
        val nav = horizontal().apply { gravity = Gravity.CENTER; setBackgroundColor(panel); setPadding(dp(4), dp(3), dp(4), dp(3)) }
        val items = listOf("⌁\nTrade", "?\nHelp", "●\nProfile", "▣\nChat")
        val keys = listOf("TRADE", "HELP", "PROFILE", "CHAT")
        items.forEachIndexed { i, title ->
            val item = label(title, 10f, if (page == keys[i]) white else muted, true)
            item.gravity = Gravity.CENTER
            nav.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
            item.setOnClickListener { page = keys[i]; renderPage() }
        }
        return nav
    }


    private fun refreshNav() {
        val nav = root?.getChildAt(root!!.childCount - 1) as? LinearLayout ?: return
        val keys = listOf("TRADE", "HELP", "PROFILE", "CHAT")
        for (i in 0 until nav.childCount) (nav.getChildAt(i) as? TextView)?.setTextColor(if (page == keys[i]) white else muted)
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
            "SIGNALS" -> simplePage("Signals", "Market overview", "Educational market observations only.")
            "TOP" -> topPage()
            "HELP" -> helpPage()
            "FOR_YOU" -> forYouPage()
            "CHAT" -> chatPage()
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
        val flags = label("•••", 18f, blue, true).apply { setOnClickListener { page = "MORE"; renderPage() } }
        asset.addView(flags)
        val assetInfo = vertical().apply { setPadding(dp(8), 0, 0, 0) }
        assetText = label(assetName(), 15f, white, true)
        assetInfo.addView(assetText)
        assetInfo.addView(label("LIVE MARKET  ·  CRYPTO", 9f, muted, true))
        asset.addView(assetInfo, LinearLayout.LayoutParams(0, -2, 1f))
        val select = label("LIVE  ▾", 13f, blue, true).apply { gravity = Gravity.CENTER }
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
        left.addView(label("Chart time", 11f, muted))
        val timer = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, intervals)
            setSelection(intervals.indexOf(interval).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    val selected = intervals[position]
                    if (selected != interval) { interval = selected; candles.clear(); candles.addAll(chartCaches[chartCacheKey()].orEmpty()); renderPage(); fetchCandles() }
                }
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
        payoutRow.addView(label("Order mode", 12f, muted), LinearLayout.LayoutParams(0, -2, 1f))
        payoutRow.addView(label("PAPER PREVIEW  ·  NO ORDER SENT", 10f, Color.rgb(255, 190, 75), true))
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
        activeHeader.addView(label("Recent activity", 14f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        activeHeader.addView(label(completed.size.toString(), 12f, muted, true))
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
        val c = vertical().apply { setPadding(dp(12), dp(10), dp(12), dp(10)) }
        c.addView(horizontal().apply {
            addView(label("Trades", 21f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("PRACTICE", 9f, Color.rgb(255, 190, 75), true))
        })
        val wins = completed.filter { !it.idea && it.result > 0 }.sumOf { it.result }
        val losses = completed.filter { !it.idea && it.result < 0 }.sumOf { kotlin.math.abs(it.result) }
        c.addView(horizontal().apply {
            addView(statCard("WON", "₹" + fmt.format(wins)), LinearLayout.LayoutParams(0, dp(66), 1f).apply { marginEnd = dp(4) })
            addView(statCard("LOST", "₹" + fmt.format(losses)), LinearLayout.LayoutParams(0, dp(66), 1f).apply { marginStart = dp(4) })
        })
        c.addView(space(8))
        val filters = horizontal().apply { background = rounded(panel, 9); setPadding(dp(3), dp(3), dp(3), dp(3)) }
        listOf("ALL", "SUCCESSFUL", "FAILED").forEach { f ->
            val title = when (f) { "SUCCESSFUL" -> "Successful"; "FAILED" -> "Failed"; else -> "All" }
            filters.addView(label(title, 11f, if (historyFilter == f) white else muted, historyFilter == f).apply {
                gravity = Gravity.CENTER
                background = if (historyFilter == f) rounded(Color.rgb(22, 91, 163), 7) else rounded(panel, 7)
                setOnClickListener { historyFilter = f; renderPage() }
            }, LinearLayout.LayoutParams(0, dp(35), 1f).apply { marginEnd = dp(3) })
        }
        c.addView(filters, LinearLayout.LayoutParams(-1, dp(42)).apply { bottomMargin = dp(7) })
        val shown = when (historyFilter) {
            "SUCCESSFUL" -> completed.filter { !it.idea && it.result > 0 }
            "FAILED" -> completed.filter { !it.idea && it.result < 0 }
            else -> completed.toList()
        }
        if (shown.isEmpty()) c.addView(label("No trades yet", 13f, muted).apply { setPadding(dp(8), dp(18), 0, dp(18)) })
        shown.forEach { record ->
            val row = panelBox(9)
            val first = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
            first.addView(label(if (record.symbol.contains("BTC")) "₿" else if (record.symbol.contains("ETH")) "◆" else "●", 17f, blue, true).apply {
                gravity = Gravity.CENTER; background = rounded(panel2, 22)
            }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(8) })
            val pairCol = vertical()
            pairCol.addView(label(record.symbol, 12f, white, true))
            pairCol.addView(label((if (record.side.contains("DOWN")) "↓ SELL" else "↑ BUY") + "  ·  " + record.duration, 9f, muted))
            first.addView(pairCol, LinearLayout.LayoutParams(0, -2, 1f))
            val resultText = when {
                record.idea -> "SAVED"
                record.result > 0 -> "+₹" + fmt.format(record.result)
                record.result < 0 -> "−₹" + fmt.format(kotlin.math.abs(record.result))
                else -> "—"
            }
            first.addView(label(resultText, 12f, if (record.result > 0) green else if (record.result < 0) red else muted, true))
            row.addView(first)
            row.addView(label(SimpleDateFormat("dd/MM/yyyy, HH:mm:ss", Locale.US).format(Date(record.time)) +
                "   ·   " + (if (record.idea) "Saved idea" else if (record.result > 0) "Won" else if (record.result < 0) "Lost" else "—") +
                "   ·   Practice", 9f, muted).apply { setPadding(dp(42), dp(5), 0, 0) })
            c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })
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
        c.addView(label("Transaction ID                                      Amount", 10f, muted, true))
        val filter = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("All transactions", "Virtual deposits", "Practice results"))
            setSelection(when (paymentFilter) { "DEPOSIT" -> 1; "RESULT" -> 2; else -> 0 })
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    val next = when (position) { 1 -> "DEPOSIT"; 2 -> "RESULT"; else -> "ALL" }
                    if (next != paymentFilter) { paymentFilter = next; renderPage() }
                }
            }
        }
        c.addView(filter, LinearLayout.LayoutParams(-1, dp(42)))
        c.addView(space(7))
        val shown = when (paymentFilter) {
            "DEPOSIT" -> transactions.filter { it.type.contains("deposit", true) }
            "RESULT" -> transactions.filter { !it.type.contains("deposit", true) }
            else -> transactions
        }.sortedByDescending { it.time }
        if (shown.isEmpty()) c.addView(panelBox().apply { addView(label("No sample transactions", 13f, white, true)) })
        shown.forEach { t ->
            val row = panelBox(11)
            val top = horizontal()
            top.addView(label(t.id, 10f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(label((if (t.amount >= 0) "+" else "−") + "₹" + fmt.format(kotlin.math.abs(t.amount)), 13f, if (t.amount >= 0) green else red, true))
            row.addView(top)
            val mid = horizontal().apply { setPadding(0, dp(5), 0, 0) }
            mid.addView(label(SimpleDateFormat("dd/MM/yyyy, HH:mm:ss", Locale.US).format(Date(t.time)), 9f, muted), LinearLayout.LayoutParams(0, -2, 1f))
            mid.addView(label(t.type, 10f, white))
            row.addView(mid)
            row.addView(label("SIMULATED  ·  " + t.detail, 9f, Color.rgb(255, 190, 75), true).apply { setPadding(0, dp(5), 0, 0) })
            row.addView(label("Sample record · Not a payment", 8f, muted))
            c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        }
        return scrollPage(c)
    }

    private fun profilePage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        val titleRow = horizontal()
        titleRow.addView(label("My account", 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(label(if (isShowcaseAccount) "REAL" else "DEMO", 11f, if (isShowcaseAccount) Color.rgb(255, 190, 75) else green, true))
        c.addView(titleRow)
        c.addView(space(14))
        c.addView(label("Personal data", 16f, white, true))
        c.addView(space(8))
        c.addView(panelBox().apply {
            addView(label("◉   " + profileName, 17f, white, true))
            addView(label("Account details", 11f, muted))
            addView(label("Practice", 10f, Color.rgb(255, 190, 75), true))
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
        c.addView(menuRow("◉   Market", "4+  ›") { page = "MARKET"; renderPage() })
        c.addView(menuRow("◔   Analytics", "›") { page = "ANALYTICS"; renderPage() })
        c.addView(menuRow("▥   TOP", "›") { page = "TOP"; renderPage() })
        c.addView(menuRow("◎   Signals", "›") { page = "SIGNALS"; renderPage() })
        c.addView(space(8))
        c.addView(menuRow("＋   Deposit", "›") { showVirtualFundsDialog() })
        c.addView(menuRow("↗   Withdrawal", "›") { showWithdrawalDialog() })
        c.addView(menuRow("▤   Payments", "›") { page = "PAYMENTS"; renderPage() })
        c.addView(menuRow("▣   Trades", "›") { page = "HISTORY"; renderPage() })
        c.addView(menuRow("⚙   Settings", "›") { page = "SETTINGS"; renderPage() })
        c.addView(space(8))
        c.addView(menuRow("?   Help centre", "›") { page = "HELP"; renderPage() })
        c.addView(menuRow("▣   Join Us", "›") { page = "CHAT"; renderPage() })
        c.addView(menuRow("⇥   Logout", "›") { showLogoutDialog() })
        c.addView(space(8))
        c.addView(label("QUICK TRADE", 9f, Color.rgb(255, 190, 75), true))
        c.addView(label("", 10f, muted))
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
        val total = completed.count { !it.idea }
        val wins = completed.count { !it.idea && it.result > 0 }
        val losses = completed.count { !it.idea && it.result < 0 }
        val net = completed.filter { !it.idea }.sumOf { it.result }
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
            addView(label("Net sample result", 11f, muted))
            addView(label((if (net >= 0) "+" else "−") + "₹" + fmt.format(kotlin.math.abs(net)), 24f, if (net >= 0) green else red, true))
            addView(label("Won ₹" + fmt.format(completed.filter { it.result > 0 }.sumOf { it.result }) + "   ·   Lost ₹" + fmt.format(completed.filter { it.result < 0 }.sumOf { kotlin.math.abs(it.result) }), 10f, muted))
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
        AlertDialog.Builder(this)
            .setTitle(side + " · " + assetName())
            .setMessage("Practice preview\n\nQuote: " + formatPrice(price) + " USDT\nDisplay amount: " + formatMoney(stake) + "\n\nThis saves a paper-trading idea only. No asset is bought or sold and your balance will not change.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save idea") { _, _ ->
                completed.add(0, TradeRecord(side + " IDEA", symbols[symbolIndex], stake, price, price, 0.0, System.currentTimeMillis(), true))
                persist()
                refreshOpenPositions()
                Toast.makeText(this, "Practice idea saved", Toast.LENGTH_SHORT).show()
            }
            .show()
    }


    private fun refreshOpenPositions() {
        val list = positionList ?: return
        list.removeAllViews()
        if (completed.isEmpty()) {
            list.addView(label("No recent activity", 11f, muted).apply { setPadding(dp(4), dp(6), 0, dp(6)) })
            return
        }
        completed.forEach { record ->
            val row = horizontal().apply { setPadding(dp(9), dp(7), dp(9), dp(7)); background = rounded(panel, 8) }
            row.addView(label(record.symbol + "  ·  " + record.side, 10f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            val value = if (record.idea) "Saved" else if (record.result >= 0) "+" + formatMoney(record.result) else "−" + formatMoney(kotlin.math.abs(record.result))
            row.addView(label(value, 10f, if (record.result > 0) green else if (record.result < 0) red else Color.rgb(255, 190, 75), true))
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) })
        }
    }


    private fun settlePositions() {
        // Timed payout settlement is disabled in this showcase build.
    }

    private fun updateBalance() {
        balanceText?.text = formatMoney(balance)
    }

    private fun persist() {
        val arr = JSONArray()
        completed.forEach { t ->
            arr.put(JSONObject().put("side", t.side).put("symbol", t.symbol).put("stake", t.stake)
                .put("entry", t.entry).put("exit", t.exit).put("result", t.result).put("time", t.time).put("idea", t.idea).put("duration", t.duration))
        }
        val tx = JSONArray()
        transactions.forEach { t ->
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
                    o.getDouble("entry"), o.getDouble("exit"), o.getDouble("result"), o.getLong("time"), o.optBoolean("idea", false), o.optString("duration", "00:15")))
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
            TradeRecord("UP", "USD/ZAR (OTC)", 5000.0, 18.421, 18.489, 2700.0, now - 7200000L),
            TradeRecord("DOWN", "CAD/CHF (OTC)", 4000.0, 0.6421, 0.6415, 8400.0, now - 6100000L),
            TradeRecord("UP", "EUR/JPY", 7000.0, 162.440, 162.510, 15300.0, now - 4900000L),
            TradeRecord("UP", "GBP/USD", 3000.0, 1.2710, 1.2721, 4200.0, now - 3500000L),
            TradeRecord("DOWN", "USD/JPY", 1000.0, 149.210, 149.260, -494.0, now - 1700000L)
        )
        completed.addAll(samples.sortedByDescending { it.time })
        transactions.add(ShowcaseTransaction("SAMPLE-DEP-001", "Deposit", "Sample showcase entry", 10000.0, now - 8500000L))
        samples.forEachIndexed { index, t ->
            transactions.add(ShowcaseTransaction("SAMPLE-PAY-00" + (index + 1), "Practice result", t.symbol + " · " + t.side, t.result, t.time))
        }
        showcaseBalance = 40106.0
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
        val options = arrayOf("Add virtual ₹1,000", "Add virtual ₹5,000", "Add virtual ₹10,000", "Cancel")
        AlertDialog.Builder(this)
            .setTitle("Virtual top-up")
            .setMessage("No bank or payment provider is connected. Choose a sample amount to add to the local virtual balance.")
            .setItems(options) { _, which ->
                val amount = when (which) { 0 -> 1000.0; 1 -> 5000.0; 2 -> 10000.0; else -> 0.0 }
                if (amount > 0.0) {
                    balance += amount
                    transactions.add(0, ShowcaseTransaction("SAMPLE-DEP-" + System.currentTimeMillis().toString().takeLast(7), "Virtual deposit", "Local showcase top-up", amount, System.currentTimeMillis()))
                    persist()
                    updateBalance()
                    Toast.makeText(this, "Virtual balance updated", Toast.LENGTH_SHORT).show()
                }
            }.show()
    }

    private fun showWithdrawalDialog() {
        AlertDialog.Builder(this).setTitle("Withdrawal unavailable")
            .setMessage("The displayed balance is virtual and cannot be withdrawn or transferred.")
            .setPositiveButton("OK", null).show()
    }

    private fun showLogoutDialog() {
        AlertDialog.Builder(this).setTitle("Showcase session")
            .setMessage("This build uses a local sample profile and has no real sign-in session.")
            .setPositiveButton("OK", null).show()
    }

    private fun topPage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(horizontal().apply {
            addView(label("TOP markets", 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("‹ Back", 12f, blue, true).apply { setOnClickListener { page = "MORE"; renderPage() } })
        })
        c.addView(label("Frequently viewed crypto pairs", 10f, muted))
        c.addView(space(9))
        symbols.forEachIndexed { index, symbol ->
            val value = marketPrices[symbol]?.let { formatPrice(it) } ?: "Loading…"
            val display = if (symbol.endsWith("USDT")) symbol.dropLast(4) + "/USDT" else symbol
            c.addView(menuRow((index + 1).toString() + ".  " + display + " · " + (names[symbol] ?: symbol), value) {
                symbolIndex = index
                price = marketPrices[symbol] ?: 0.0
                candles.clear(); candles.addAll(chartCaches[chartCacheKey()].orEmpty())
                page = "TRADE"; renderPage(); fetchCandles(); fetchTicker()
            })
        }
        return scrollPage(c)
    }


    private fun helpPage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(label("Help", 22f, white, true))
        c.addView(label("Quick Trade", 10f, muted))
        c.addView(space(10))
        val entries = listOf(
            "Market data" to "Market prices and saved charts refresh when connected.",
            "Chart controls" to "Choose a market and timeframe from the trading screen.",
            "Account switch" to "Use the account selector in the top bar."
        )
        entries.forEach { (question, answer) ->
            c.addView(menuRow(question, "›") {
                AlertDialog.Builder(this).setTitle(question).setMessage(answer).setPositiveButton("OK", null).show()
            })
        }
        c.addView(space(12))
        c.addView(menuRow("Withdrawal", "›") { })
        c.addView(menuRow("Transactions", "›") { page = "PAYMENTS"; renderPage() })
        c.addView(menuRow("For You", "›") { page = "FOR_YOU"; renderPage() })
        return scrollPage(c)
    }


    private fun forYouPage(): View {
        val c = vertical().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(horizontal().apply {
            addView(label("For You", 22f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("‹ Back", 12f, blue, true).apply { setOnClickListener { page = "HELP"; renderPage() } })
        })
        c.addView(space(8))
        c.addView(label("ACCOUNT BALANCE · PRACTICE", 10f, muted, true))
        c.addView(label("₹" + fmt.format(showcaseBalance), 25f, white, true))
        c.addView(menuRow("Edit account balance", "✎") { editShowcaseBalance() })
        c.addView(menuRow("Add win / loss", "＋") { addShowcaseTrade() })
        c.addView(menuRow("Add transaction", "＋") { editTransaction() })
        c.addView(space(10))
        c.addView(label("EDIT TRANSACTIONS", 11f, muted, true))
        if (transactions.isEmpty()) c.addView(label("No transactions yet", 11f, muted))
        transactions.forEachIndexed { index, tx ->
            val row = panelBox(9)
            val line = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
            line.addView(label(tx.type + "\\n" + tx.detail, 10f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(label("₹" + fmt.format(kotlin.math.abs(tx.amount)), 10f, if (tx.amount >= 0) green else red, true))
            line.addView(label("Edit", 10f, blue, true).apply {
                setPadding(dp(9), dp(8), dp(4), dp(8))
                setOnClickListener { editTransaction(index) }
            })
            row.addView(line)
            row.addView(label(SimpleDateFormat("dd/MM/yyyy, HH:mm:ss", Locale.US).format(Date(tx.time)) + " · SIMULATED", 9f, muted))
            c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })
        }
        c.addView(space(10))
        c.addView(label("EDIT TRADE HISTORY", 11f, muted, true))
        if (completed.isEmpty()) c.addView(label("No entries yet", 11f, muted))
        completed.forEachIndexed { index, trade ->
            val row = panelBox(9)
            val line = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
            line.addView(label(trade.symbol + "\n" + (if (trade.result >= 0) "Win" else "Loss") + " · " + trade.duration, 11f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(label("Edit", 11f, blue, true).apply { setPadding(dp(8), dp(8), dp(8), dp(8)); setOnClickListener { addShowcaseTrade(index) } })
            line.addView(label("×", 17f, red, true).apply { setPadding(dp(8), dp(5), dp(5), dp(5)); setOnClickListener {
                AlertDialog.Builder(this@MainActivity).setTitle("Delete sample entry")
                    .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                        val removed = completed.removeAt(index)
                        showcaseBalance = max(0.0, showcaseBalance - removed.result)
                        transactions.removeAll { it.type == "Practice result" && it.time == removed.time && it.detail.startsWith(removed.symbol) }
                        persist(); updateBalance(); renderPage()
                    }.show()
            } })
            row.addView(line)
            c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })
        }
        c.addView(space(8))
        c.addView(label("Saved locally · sample practice records", 10f, muted))
        return scrollPage(c)
    }

    private fun editTransaction(editIndex: Int? = null) {
        val existing = editIndex?.let { transactions.getOrNull(it) }
        val form = vertical().apply { setPadding(dp(18), dp(8), dp(18), 0) }
        fun field(hintText: String, initial: String, numeric: Boolean = false) = EditText(this).apply {
            hint = hintText
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            if (numeric) inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            setText(initial)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(panel, 8)
        }
        val type = field("Transaction type", existing?.type ?: "Transaction")
        val detail = field("Description", existing?.detail ?: "Practice entry")
        val amount = field("Amount (₹; use minus for debit)", existing?.amount?.toString() ?: "1000", true)
        val whenField = field("Date and time (dd/MM/yyyy HH:mm)", SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(existing?.time ?: System.currentTimeMillis())))
        listOf("Type", "Description", "Amount", "Date and time").forEachIndexed { i, title ->
            form.addView(label(title, 10f, muted))
            form.addView(listOf(type, detail, amount, whenField)[i], LinearLayout.LayoutParams(-1, dp(44)))
            form.addView(space(5))
        }
        val dialog = AlertDialog.Builder(this).setTitle(if (existing == null) "Add transaction" else "Edit transaction")
            .setView(form).setNegativeButton("Cancel", null).setPositiveButton(if (existing == null) "Add" else "Save", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = amount.text.toString().replace(",", "").toDoubleOrNull()
                val parser = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).apply { isLenient = false }
                val timestamp = try { parser.parse(whenField.text.toString())?.time } catch (_: Exception) { null }
                if (type.text.toString().isBlank() || detail.text.toString().isBlank() || value == null || timestamp == null) {
                    Toast.makeText(this, "Check the transaction details, amount and date", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val id = existing?.id ?: "SAMPLE-TXN-" + System.currentTimeMillis().toString().takeLast(7)
                val updated = ShowcaseTransaction(id, type.text.toString().trim(), detail.text.toString().trim(), value, timestamp)
                if (editIndex == null) transactions.add(0, updated) else transactions[editIndex] = updated
                persist()
                dialog.dismiss()
                renderPage()
            }
        }
        dialog.show()
    }

    private fun editShowcaseBalance() {
        val input = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(fmt.format(showcaseBalance))
            setTextColor(white)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = rounded(panel, 8)
        }
        AlertDialog.Builder(this)
            .setTitle("Edit practice balance")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val value = input.text.toString().replace(",", "").toDoubleOrNull()
                if (value == null || value < 0.0) {
                    Toast.makeText(this, "Enter a valid balance", Toast.LENGTH_SHORT).show()
                } else {
                    showcaseBalance = value
                    persist()
                    updateBalance()
                    renderPage()
                    Toast.makeText(this, "Balance updated", Toast.LENGTH_SHORT).show()
                }
            }.show()
    }

    private fun addShowcaseTrade(editIndex: Int? = null) {
        val form = vertical().apply { setPadding(dp(18), dp(8), dp(18), 0) }
        fun field(hintText: String, initial: String = "", numeric: Boolean = false): EditText =
            EditText(this).apply {
                hint = hintText
                setHintTextColor(muted)
                setTextColor(white)
                textSize = 14f
                setSingleLine(true)
                if (numeric) inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                setText(initial)
                setPadding(dp(10), dp(7), dp(10), dp(7))
                background = rounded(panel, 8)
            }
        val pairs = listOf("BTC/USDT (OTC)", "ETH/USDT (OTC)", "SOL/USDT (OTC)", "BNB/USDT (OTC)", "XRP/USDT (OTC)", "USD/ZAR (OTC)", "CAD/CHF (OTC)", "EUR/JPY", "GBP/USD", "USD/JPY")
        val pair = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, pairs) }
        val outcome = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Win", "Loss")) }
        val duration = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("00:15", "00:30", "01:00", "05:00")) }
        val existing = editIndex?.let { completed.getOrNull(it) }
        if (existing != null) {
            pair.setSelection(pairs.indexOf(existing.symbol).coerceAtLeast(0))
            outcome.setSelection(if (existing.result >= 0) 0 else 1)
            duration.setSelection(listOf("00:15", "00:30", "01:00", "05:00").indexOf(existing.duration).coerceAtLeast(0))
        }
        val amount = field("Result amount (₹)", existing?.let { fmt.format(kotlin.math.abs(it.result)) } ?: "1000", true)
        val whenField = field("Date and time (dd/MM/yyyy HH:mm)", SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(existing?.time ?: System.currentTimeMillis())))
        form.addView(label("Pair", 10f, muted)); form.addView(pair, LinearLayout.LayoutParams(-1, dp(44)))
        form.addView(space(5)); form.addView(label("Result", 10f, muted)); form.addView(outcome, LinearLayout.LayoutParams(-1, dp(44)))
        form.addView(space(5)); form.addView(label("Amount (₹)", 10f, muted)); form.addView(amount, LinearLayout.LayoutParams(-1, dp(46)))
        form.addView(space(5)); form.addView(label("Duration", 10f, muted)); form.addView(duration, LinearLayout.LayoutParams(-1, dp(44)))
        form.addView(space(5)); form.addView(label("Date and time", 10f, muted)); form.addView(whenField, LinearLayout.LayoutParams(-1, dp(46)))
        val dialog = AlertDialog.Builder(this).setTitle(if (existing == null) "Add sample trade" else "Edit sample trade")
            .setView(form).setNegativeButton("Cancel", null)
            .setPositiveButton("Add", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val amountValue = amount.text.toString().replace(",", "").toDoubleOrNull()
                val parser = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).apply { isLenient = false }
                val timestamp = try { parser.parse(whenField.text.toString())?.time } catch (_: Exception) { null }
                if (amountValue == null || amountValue <= 0.0 || timestamp == null) {
                    Toast.makeText(this, "Check the amount and date/time", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val won = outcome.selectedItemPosition == 0
                val signedResult = if (won) amountValue else -amountValue
                val selectedPair = pairs[pair.selectedItemPosition]
                val selectedDuration = duration.selectedItem.toString()
                val now = System.currentTimeMillis()
                if (editIndex != null && existing != null) {
                    completed[editIndex] = TradeRecord(if (won) "UP" else "DOWN", selectedPair, amountValue, 0.0, 0.0, signedResult, timestamp, false, selectedDuration)
                    transactions.removeAll { it.type == "Practice result" && it.time == existing.time && it.detail.startsWith(existing.symbol) }
                    showcaseBalance = max(0.0, showcaseBalance - existing.result + signedResult)
                } else {
                    completed.add(0, TradeRecord(if (won) "UP" else "DOWN", selectedPair, amountValue, 0.0, 0.0, signedResult, timestamp, false, selectedDuration))
                    showcaseBalance = max(0.0, showcaseBalance + signedResult)
                }
                transactions.add(0, ShowcaseTransaction("SAMPLE-TRD-" + now.toString().takeLast(7), "Practice result", selectedPair + " · " + (if (won) "Won" else "Lost") + " · " + selectedDuration, signedResult, timestamp))
                persist()
                updateBalance()
                dialog.dismiss()
                renderPage()
            }
        }
        dialog.show()
    }

    private fun chatPage(): View {
        val outer = vertical().apply { setPadding(dp(12), dp(10), dp(12), dp(8)) }
        outer.addView(label("Messages", 21f, white, true))
        outer.addView(label("Local showcase conversation", 10f, muted))
        val messages = vertical()
        localChat.forEach { message ->
            messages.addView(panelBox(10).apply { addView(label(message, 12f, white)) },
                LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(messages) }
        outer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val compose = horizontal().apply { setPadding(0, dp(8), 0, 0) }
        val input = EditText(this).apply {
            hint = "Write a message"; setHintTextColor(muted); setTextColor(white); textSize = 13f
            setSingleLine(true); inputType = android.text.InputType.TYPE_CLASS_TEXT
            setPadding(dp(10), 0, dp(10), 0); background = rounded(panel, 9)
        }
        compose.addView(input, LinearLayout.LayoutParams(0, dp(44), 1f))
        val send = label("Send", 12f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = rounded(blue, 8) }
        compose.addView(send, LinearLayout.LayoutParams(dp(66), dp(44)).apply { marginStart = dp(6) })
        send.setOnClickListener {
            val message = input.text.toString().trim()
            if (message.isNotEmpty()) {
                localChat.add("You: " + message)
                input.setText("")
                page = "CHAT"; renderPage()
            }
        }
        outer.addView(compose)
        return outer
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