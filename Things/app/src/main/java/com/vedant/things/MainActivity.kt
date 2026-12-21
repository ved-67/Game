package com.vedant.things

import android.app.*
import android.os.Bundle
import android.content.*
import android.database.sqlite.*
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.widget.*
import android.content.ContentValues
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import java.text.SimpleDateFormat
import java.util.*
import org.json.JSONArray
import org.json.JSONObject

private const val BG = 0xFF090E18.toInt()
private const val PANEL = 0xFF151E2D.toInt()
private const val FG = 0xFFF2F5FA.toInt()
private const val MUTED = 0xFF8D9AAF.toInt()
private const val GOLD = 0xFFE4C68F.toInt()
private const val CYAN = 0xFF66E7E0.toInt()

data class Entry(val id: Long, val title: String, val body: String, val day: String)

object Vault {
    private const val ALIAS = "ThingsDiaryAES"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
    fun encrypt(value: String): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
    }
    fun decrypt(value: ByteArray): String {
        require(value.size >= 28) { "Invalid encrypted diary item" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, value.copyOfRange(0, 12)))
        return String(cipher.doFinal(value.copyOfRange(12, value.size)), Charsets.UTF_8)
    }
}

class DiaryStore(context: Context) : SQLiteOpenHelper(context, "things.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE entries (id INTEGER PRIMARY KEY AUTOINCREMENT, title BLOB NOT NULL, body BLOB NOT NULL, day TEXT NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun all(): List<Entry> {
        val items = mutableListOf<Entry>()
        readableDatabase.rawQuery("SELECT id,title,body,day FROM entries ORDER BY day DESC,id DESC", null).use { cursor ->
            while (cursor.moveToNext()) items += Entry(
                cursor.getLong(0), Vault.decrypt(cursor.getBlob(1)),
                Vault.decrypt(cursor.getBlob(2)), cursor.getString(3)
            )
        }
        return items
    }

    fun save(entry: Entry) {
        val values = ContentValues().apply {
            put("title", Vault.encrypt(entry.title))
            put("body", Vault.encrypt(entry.body))
            put("day", entry.day)
        }
        if (entry.id == 0L) writableDatabase.insertOrThrow("entries", null, values)
        else writableDatabase.update("entries", values, "id=?", arrayOf(entry.id.toString()))
    }

    fun delete(id: Long) { writableDatabase.delete("entries", "id=?", arrayOf(id.toString())) }

    fun replaceAll(entries: List<Entry>) {
        val database = writableDatabase
        database.beginTransaction()
        try {
            database.delete("entries", null, null)
            entries.forEach { entry ->
                val values = ContentValues().apply {
                    put("id", entry.id)
                    put("title", Vault.encrypt(entry.title))
                    put("body", Vault.encrypt(entry.body))
                    put("day", entry.day)
                }
                database.insertOrThrow("entries", null, values)
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }
}

class MainActivity : Activity() {
    private lateinit var db: DiaryStore
    private lateinit var root: LinearLayout
    private lateinit var pinDots: TextView
    private val prefs by lazy { getSharedPreferences("security", MODE_PRIVATE) }

    private var locked = true
    private var externalPickerOpen = false
    private var editId = 0L
    private var selectedDay = today()
    private var pinBuffer = ""
    private var firstPin = ""
    private var pendingBackup: ByteArray? = null

    companion object {
        private const val REQUEST_EXPORT = 4101
        private const val REQUEST_IMPORT = 4102
        private const val BACKUP_MAGIC = "THINGSBK1"
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        db = DiaryStore(this)
        if (prefs.getString("hash", null) == null) pinScreen("create") else pinScreen("unlock")
    }

    override fun onPause() {
        super.onPause()
        if (!externalPickerOpen && prefs.getString("hash", null) != null) locked = true
    }

    override fun onResume() {
        super.onResume()
        if (!externalPickerOpen && ::root.isInitialized && locked && prefs.getString("hash", null) != null) {
            pinScreen("unlock")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        externalPickerOpen = false
        if (resultCode != RESULT_OK || data?.data == null) {
            pendingBackup = null
            showCurrentScreen()
            return
        }
        val uri = data.data!!
        when (requestCode) {
            REQUEST_EXPORT -> {
                val bytes = pendingBackup
                pendingBackup = null
                if (bytes == null) {
                    toast("Backup could not be prepared.")
                    showCurrentScreen()
                    return
                }
                try {
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: throw IllegalStateException("Could not open the selected file.")
                    toast("Encrypted backup saved.")
                } catch (error: Exception) {
                    toast("Export failed: ${error.message ?: "storage error"}")
                }
                showCurrentScreen()
            }
            REQUEST_IMPORT -> {
                try {
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not read the selected file.")
                    require(bytes.size in 38..20_000_000) { "Invalid backup file size." }
                    askImportPassword(bytes)
                } catch (error: Exception) {
                    toast("Could not open backup: ${error.message ?: "invalid file"}")
                    showCurrentScreen()
                }
            }
        }
    }

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun formatDate(value: String): String = try {
        SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value)!!
        )
    } catch (_: Exception) { value }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun panel(color: Int = PANEL, radius: Int = 18): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), 0x44516A82)
        }

    private fun pageBackground() = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(0xFF14243A.toInt(), BG, 0xFF101522.toInt())
    )

    private fun base(center: Boolean = false) {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(18))
            background = pageBackground()
            if (center) gravity = Gravity.CENTER
        }
        setContentView(root)
    }

    private fun animateIn(view: View, delay: Long = 0L) {
        view.alpha = 0f
        view.translationY = dp(14).toFloat()
        view.scaleX = 0.985f
        view.scaleY = 0.985f
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setStartDelay(delay).setDuration(260)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    private fun press(view: View, action: () -> Unit) {
        view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(75)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(120)
                    .setInterpolator(DecelerateInterpolator()).start()
                action()
            }.start()
    }

    private fun label(value: String, size: Float = 15f, color: Int = FG, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = if (size < 14f) 0.07f else 0.01f
        }

    private fun add(view: View, top: Int = 10) {
        root.addView(view, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top)
        })
        animateIn(view, (root.childCount - 1) * 28L)
    }

    private fun button(text: String, primary: Boolean = false, action: () -> Unit) =
        TextView(this).apply {
            this.text = text
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(if (primary) BG else FG)
            setPadding(dp(17), dp(14), dp(17), dp(14))
            background = if (primary) GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, CYAN)
            ).apply { cornerRadius = dp(15).toFloat() } else panel()
            elevation = dp(if (primary) 3 else 0).toFloat()
            setOnClickListener { press(this, action) }
        }

    private fun input(hintText: String, multiline: Boolean = false) =
        EditText(this).apply {
            hint = hintText
            setHintTextColor(MUTED)
            setTextColor(FG)
            textSize = 16f
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = panel()
            inputType = if (multiline) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            } else InputType.TYPE_CLASS_TEXT
            if (multiline) {
                minLines = 8
                gravity = Gravity.TOP
            } else setSingleLine(true)
        }

    private fun logo(size: Int): ImageView = ImageView(this).apply {
        setImageResource(R.drawable.ic_things_mark)
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    }

    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

    private fun hashPin(pin: String): String {
        val salt = prefs.getString("salt", null)?.let { Base64.decode(it, Base64.NO_WRAP) }
            ?: ByteArray(16).also {
                java.security.SecureRandom().nextBytes(it)
                prefs.edit().putString("salt", Base64.encodeToString(it, Base64.NO_WRAP)).apply()
            }
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        val result = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(result, Base64.NO_WRAP)
    }

    private fun showCurrentScreen() {
        if (prefs.getString("hash", null) == null) pinScreen("create")
        else if (locked) pinScreen("unlock")
        else home()
    }

    private fun pinScreen(mode: String) {
        pinBuffer = ""
        base(center = true)

        val mark = logo(76)
        root.addView(mark, LinearLayout.LayoutParams(dp(76), dp(76)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        animateIn(mark)

        add(label("THINGS", 29f, GOLD, true).apply { gravity = Gravity.CENTER }, 7)
        add(label("YOUR PRIVATE SPACE", 10f, CYAN, true).apply { gravity = Gravity.CENTER }, 2)

        val heading = when (mode) {
            "create" -> "Create your PIN"
            "confirm" -> "Confirm your PIN"
            else -> "Welcome back"
        }
        add(label(heading, 22f, FG, true).apply { gravity = Gravity.CENTER }, 18)
        add(label(
            when (mode) {
                "create" -> "Choose 4–8 digits to protect your diary"
                "confirm" -> "Enter the same PIN once more"
                else -> "Enter your PIN to unlock Things"
            }, 12f, MUTED
        ).apply { gravity = Gravity.CENTER }, 4)

        pinDots = label("○  ○  ○  ○  ○  ○  ○  ○", 22f, CYAN, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.05f
        }
        add(pinDots, 14)

        val keypad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf(" ", "0", "⌫")
        )
        rows.forEach { rowKeys ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowKeys.forEach { key ->
                val keyView = TextView(this).apply {
                    text = key
                    textSize = if (key == "⌫") 21f else 22f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setTextColor(if (key == " ") MUTED else FG)
                    background = panel(0xFF172438.toInt(), 16)
                    isClickable = key != " "
                    setOnClickListener {
                        if (key == " ") return@setOnClickListener
                        press(this) {
                            when (key) {
                                "⌫" -> {
                                    if (pinBuffer.isNotEmpty()) pinBuffer = pinBuffer.dropLast(1)
                                }
                                else -> {
                                    if (pinBuffer.length < 8) pinBuffer += key
                                }
                            }
                            updatePinDots()
                        }
                    }
                }
                row.addView(keyView, LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                    setMargins(dp(5), dp(4), dp(5), dp(4))
                })
            }
            keypad.addView(row)
        }
        root.addView(keypad, LinearLayout.LayoutParams(dp(280), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(4)
        })
        animateIn(keypad, 100)

        val submitText = when (mode) {
            "create" -> "CONTINUE"
            "confirm" -> "CREATE MY DIARY"
            else -> "UNLOCK THINGS"
        }
        add(button(submitText, true) {
            when (mode) {
                "create" -> {
                    if (pinBuffer.length !in 4..8) toast("Choose at least 4 digits.")
                    else {
                        firstPin = pinBuffer
                        pinScreen("confirm")
                    }
                }
                "confirm" -> {
                    if (pinBuffer != firstPin) {
                        firstPin = ""
                        toast("PINs did not match. Start again.")
                        pinScreen("create")
                    } else {
                        prefs.edit().remove("salt").apply()
                        val savedHash = hashPin(firstPin)
                        prefs.edit().putString("hash", savedHash).apply()
                        firstPin = ""
                        locked = false
                        home()
                    }
                }
                else -> {
                    if (pinBuffer.length >= 4 && hashPin(pinBuffer) == prefs.getString("hash", "")) {
                        locked = false
                        home()
                    } else {
                        toast("Incorrect PIN. Try again.")
                        pinBuffer = ""
                        updatePinDots()
                    }
                }
            }
        }, 12)

        if (mode == "create") add(button("IMPORT AN EXISTING BACKUP") { chooseImport() }, 8)
        else if (mode == "unlock") add(button("IMPORT BACKUP FILE") { chooseImport() }, 8)
    }

    private fun updatePinDots() {
        if (!::pinDots.isInitialized) return
        pinDots.text = (0 until 8).joinToString("  ") { index ->
            if (index < pinBuffer.length) "●" else "○"
        }
        pinDots.animate().alpha(0.45f).setDuration(65).withEndAction {
            pinDots.animate().alpha(1f).setDuration(110).start()
        }.start()
    }

    private fun home(query: String = "") {
        locked = false
        base()

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val identity = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        identity.addView(logo(42))
        val nameBlock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        nameBlock.addView(label("Things", 27f, GOLD, true))
        nameBlock.addView(label("YOUR DAILY TIMELINE", 9f, CYAN, true))
        identity.addView(nameBlock)
        header.addView(identity, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(button("⚙") { settingsScreen() }, LinearLayout.LayoutParams(dp(50), dp(48)))
        header.addView(button("+ NEW", true) { editor(null) }, LinearLayout.LayoutParams(-2, dp(48)).apply {
            leftMargin = dp(8)
        })
        root.addView(header)
        animateIn(header)

        add(label(SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date()), 12f, MUTED), 17)
        val search = input("Search your memories…").apply { setText(query) }
        add(search, 13)
        search.setOnEditorActionListener { _, _, _ ->
            home(search.text.toString())
            true
        }

        val scroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val entries = db.all().filter {
            query.isBlank() || it.title.contains(query, true) ||
                it.body.contains(query, true) || it.day.contains(query, true)
        }
        entries.forEachIndexed { index, entry ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF1A2940.toInt(), PANEL)
                ).apply {
                    cornerRadius = dp(17).toFloat()
                    setStroke(dp(1), 0x554D7185)
                }
                setOnClickListener { press(this) { editor(entry) } }
            }
            card.addView(label(formatDate(entry.day).uppercase(Locale.getDefault()), 10f, CYAN, true))
            card.addView(label(entry.title.ifBlank { "Untitled day" }, 18f, FG, true).apply {
                setPadding(0, dp(5), 0, dp(3))
            })
            card.addView(label(entry.body.replace('\n', ' ').take(135), 13f, MUTED))
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            animateIn(card, index * 38L)
        }
        if (list.childCount == 0) {
            list.addView(label(
                if (query.isBlank()) "YOUR STORY STARTS HERE\n\nTap + NEW to save your first day."
                else "No memories found for that search.",
                14f, MUTED
            ).apply { gravity = Gravity.CENTER; setPadding(dp(10), dp(55), dp(10), dp(55)) })
        }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(14) })
        add(label("${entries.size} ${if (entries.size == 1) "memory" else "memories"}  •  STORED ON THIS DEVICE", 10f, MUTED), 8)
    }

    private fun settingsScreen() {
        base()
        add(label("Settings", 28f, GOLD, true), 8)
        add(label("Your diary. Your device. Your control.", 12f, MUTED), 4)
        add(label("BACKUP & TRANSFER", 10f, CYAN, true), 28)
        add(label(
            "Move Things to a new phone with an encrypted backup file. Entries and your PIN are included.",
            13f, MUTED
        ), 6)
        add(button("EXPORT ENCRYPTED BACKUP", true) { askExportPassword() }, 16)
        add(button("IMPORT BACKUP FILE") { chooseImport() }, 9)
        add(label(
            "The backup password is separate from your Things PIN. Keep it safe: it cannot be recovered.",
            11f, MUTED
        ), 14)
        add(button("‹  BACK TO DIARY") { home() }, 25)
    }

    private fun editor(entry: Entry?) {
        editId = entry?.id ?: 0L
        selectedDay = entry?.day ?: today()
        base()

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        toolbar.addView(button("‹ BACK") { home() })
        toolbar.addView(label(if (entry == null) "  New memory" else "  Edit memory", 19f, FG, true).apply {
            gravity = Gravity.CENTER_VERTICAL
        })
        root.addView(toolbar)
        animateIn(toolbar)

        add(label("DATE", 10f, CYAN, true), 20)
        val dateButton = button(formatDate(selectedDay)) {
            val parts = selectedDay.split("-").map { it.toInt() }
            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                selectedDay = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                // The date control is looked up from the current editor screen after selection.
                val dateLabel = root.getChildAt(2) as? TextView
                dateLabel?.text = formatDate(selectedDay)
            }, parts[0], parts[1] - 1, parts[2]).show()
        }
        add(dateButton, 7)
        add(label("TITLE", 10f, CYAN, true), 17)
        val title = input("Give this day a title").apply { setText(entry?.title ?: "") }
        add(title, 7)
        add(label("YOUR DAY", 10f, CYAN, true), 17)
        val body = input("What happened today? Write anything…", true).apply {
            setText(entry?.body ?: "")
        }
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(7)
            bottomMargin = dp(10)
        })
        animateIn(body, 100)
        add(button("SAVE MEMORY  ✓", true) {
            val titleText = title.text.toString().trim()
            val bodyText = body.text.toString().trim()
            if (titleText.isBlank() && bodyText.isBlank()) toast("Write something before saving.")
            else {
                db.save(Entry(editId, titleText, bodyText, selectedDay))
                toast("Memory saved.")
                home()
            }
        }, 3)
        if (entry != null) add(button("DELETE MEMORY") {
            AlertDialog.Builder(this).setTitle("Delete this memory?")
                .setMessage("This action cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete") { _, _ ->
                    db.delete(entry.id)
                    toast("Memory deleted.")
                    home()
                }.show()
        }, 8)
    }

    private fun askExportPassword() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), 0)
        }
        val password = input("Backup password (8+ characters)").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val confirm = input("Confirm backup password").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        box.addView(password)
        box.addView(confirm, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        val dialog = AlertDialog.Builder(this).setTitle("Encrypt your backup")
            .setMessage("Choose a separate password for this backup file.")
            .setView(box).setNegativeButton("Cancel", null)
            .setPositiveButton("Create file", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val first = password.text.toString()
                if (first.length < 8) toast("Use at least 8 characters.")
                else if (first != confirm.text.toString()) toast("The passwords do not match.")
                else {
                    try {
                        pendingBackup = buildBackup(first)
                        dialog.dismiss()
                        createBackupFile()
                    } catch (error: Exception) {
                        toast("Could not create backup: ${error.message ?: "unknown error"}")
                    }
                }
            }
        }
        dialog.show()
    }

    private fun buildBackup(password: String): ByteArray {
        val items = JSONArray()
        db.all().forEach { entry ->
            items.put(JSONObject().put("id", entry.id).put("title", entry.title)
                .put("body", entry.body).put("day", entry.day))
        }
        val json = JSONObject()
            .put("format", "things-backup")
            .put("version", 1)
            .put("created", System.currentTimeMillis())
            .put("pin_hash", prefs.getString("hash", ""))
            .put("pin_salt", prefs.getString("salt", ""))
            .put("entries", items)
            .toString()
            .toByteArray(Charsets.UTF_8)
        return encryptBackup(json, password)
    }

    private fun backupKey(password: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, 220_000, 256)
        val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        spec.clearPassword()
        return javax.crypto.spec.SecretKeySpec(encoded, "AES")
    }

    private fun encryptBackup(data: ByteArray, password: String): ByteArray {
        val random = java.security.SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, backupKey(password, salt), GCMParameterSpec(128, iv))
        return BACKUP_MAGIC.toByteArray(Charsets.US_ASCII) + salt + iv + cipher.doFinal(data)
    }

    private fun decryptBackup(file: ByteArray, password: String): JSONObject {
        val magic = BACKUP_MAGIC.toByteArray(Charsets.US_ASCII)
        require(file.size > magic.size + 16 + 12 + 16) { "Backup file is too small." }
        require(file.copyOfRange(0, magic.size).contentEquals(magic)) { "Not a Things backup file." }
        val salt = file.copyOfRange(magic.size, magic.size + 16)
        val iv = file.copyOfRange(magic.size + 16, magic.size + 28)
        val encrypted = file.copyOfRange(magic.size + 28, file.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, backupKey(password, salt), GCMParameterSpec(128, iv))
        val decoded = JSONObject(String(cipher.doFinal(encrypted), Charsets.UTF_8))
        require(decoded.optString("format") == "things-backup") { "Unsupported backup format." }
        require(decoded.optInt("version") == 1) { "Unsupported backup version." }
        return decoded
    }

    private fun createBackupFile() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "Things-Backup-${today()}.things")
        }
        try {
            externalPickerOpen = true
            startActivityForResult(intent, REQUEST_EXPORT)
        } catch (error: Exception) {
            externalPickerOpen = false
            pendingBackup = null
            toast("File picker unavailable: ${error.message ?: "unknown error"}")
        }
    }

    private fun chooseImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            externalPickerOpen = true
            startActivityForResult(intent, REQUEST_IMPORT)
        } catch (error: Exception) {
            externalPickerOpen = false
            toast("File picker unavailable: ${error.message ?: "unknown error"}")
        }
    }

    private fun askImportPassword(file: ByteArray) {
        val password = input("Backup password").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), 0)
            addView(password)
        }
        val dialog = AlertDialog.Builder(this).setTitle("Unlock backup")
            .setMessage("Enter the password used when this backup was exported.")
            .setView(box).setNegativeButton("Cancel", null)
            .setPositiveButton("Unlock", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                try {
                    val backup = decryptBackup(file, password.text.toString())
                    val jsonEntries = backup.getJSONArray("entries")
                    require(jsonEntries.length() <= 100_000) { "Too many entries in backup." }
                    val entries = mutableListOf<Entry>()
                    for (index in 0 until jsonEntries.length()) {
                        val item = jsonEntries.getJSONObject(index)
                        val date = item.getString("day")
                        require(date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "Invalid entry date." }
                        entries += Entry(
                            item.optLong("id", index.toLong() + 1L),
                            item.optString("title", ""),
                            item.optString("body", ""),
                            date
                        )
                    }
                    val pinHash = backup.optString("pin_hash")
                    val pinSalt = backup.optString("pin_salt")
                    require(pinHash.isNotBlank() && pinSalt.isNotBlank()) { "PIN settings missing from backup." }
                    dialog.dismiss()
                    confirmRestore(entries, pinHash, pinSalt)
                } catch (_: Exception) {
                    toast("Could not unlock backup. Check the password and try again.")
                }
            }
        }
        dialog.show()
    }

    private fun confirmRestore(entries: List<Entry>, pinHash: String, pinSalt: String) {
        AlertDialog.Builder(this)
            .setTitle("Restore Things?")
            .setMessage("Restore ${entries.size} memories and your existing PIN? This replaces entries currently on this phone.")
            .setNegativeButton("Cancel") { _, _ -> showCurrentScreen() }
            .setPositiveButton("Restore backup") { _, _ ->
                try {
                    db.replaceAll(entries)
                    prefs.edit().putString("hash", pinHash).putString("salt", pinSalt).apply()
                    locked = false
                    toast("Your diary has been restored.")
                    home()
                } catch (error: Exception) {
                    toast("Restore failed: ${error.message ?: "storage error"}")
                    showCurrentScreen()
                }
            }.show()
    }
}
