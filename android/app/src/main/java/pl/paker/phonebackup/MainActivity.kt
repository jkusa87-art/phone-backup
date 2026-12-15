package pl.paker.phonebackup

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.DocumentsContract
import android.provider.Settings
import android.provider.Telephony
import android.text.method.ScrollingMovementMethod
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun tr(pl: String, en: String) = if (Locale.getDefault().language == "pl") pl else en

class Opts(
    val contacts: Boolean, val calls: Boolean, val sms: Boolean,
    val wa: Boolean, val waMedia: Boolean
)

class MainActivity : Activity() {
    companion object {
        const val RC_DEST = 1
        const val RC_RESTORE = 2
        const val RC_WA_SRC = 3
        const val RC_WA_DST = 4
        const val RC_ROLE = 5
        const val RC_PERM = 6
        const val VERSION = "1.0"
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var cbContacts: CheckBox
    private lateinit var cbCalls: CheckBox
    private lateinit var cbSms: CheckBox
    private lateinit var cbWa: CheckBox
    private lateinit var cbWaMedia: CheckBox
    private lateinit var rbDownloads: RadioButton
    private lateinit var rbFolder: RadioButton
    private lateinit var tvDest: TextView
    private lateinit var btnBackup: Button
    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView

    private lateinit var btnPickRestore: Button
    private lateinit var tvRestoreInfo: TextView
    private lateinit var cbRContacts: CheckBox
    private lateinit var cbRCalls: CheckBox
    private lateinit var cbRSms: CheckBox
    private lateinit var cbRWa: CheckBox
    private lateinit var btnRestore: Button
    private lateinit var btnDefaultBack: Button

    private var destTree: Uri? = null
    private var waSrcTree: Uri? = null
    private var waDstTree: Uri? = null
    private var restoreSrc: Source? = null
    private var restoreTree: Uri? = null
    private var pending: (() -> Unit)? = null
    private var permAsked = false
    private var roleAsked = false
    @Volatile private var busy = false
    private var wake: PowerManager.WakeLock? = null

    // ---------------------------------------------------------------- UI

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun text(s: String, size: Float = 15f, bold: Boolean = false, color: Int = 0xFF212121.toInt()) =
        TextView(this).apply {
            this.text = s; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun check(s: String, on: Boolean = true) = CheckBox(this).apply { text = s; isChecked = on; textSize = 15f }

    private fun button(s: String, f: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; setOnClickListener { f() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("paker", Context.MODE_PRIVATE)
        getExternalFilesDir(null) // tworzy folder files/ (dla trybu automatycznego z komputera)
        destTree = prefs.getString("destTree", null)?.let { Uri.parse(it) }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(24)) }
        root.addView(text("Phone Backup by Paker", 22f, true, 0xFF1565C0.toInt()))
        root.addView(text(tr(
            "Kopia i przywracanie kontaktów, połączeń, SMS-ów i czatów WhatsApp. Dane zostają na telefonie i w wybranym przez Ciebie miejscu – nic nie jest wysyłane do internetu.",
            "Back up and restore contacts, calls, SMS and WhatsApp chats. Data stays on the phone and in the place you choose – nothing is sent to the internet."), 14f))

        // ---- kopia
        root.addView(text(tr("Zrób kopię", "Back up"), 18f, true).apply { setPadding(0, dp(16), 0, dp(4)) })
        cbContacts = check(tr("Kontakty (.vcf)", "Contacts (.vcf)"))
        cbCalls = check(tr("Historia połączeń", "Call log"))
        cbSms = check(tr("SMS-y (bez MMS)", "SMS (no MMS)"))
        cbWa = check(tr("Czaty WhatsApp (baza i kopie)", "WhatsApp chats (database and backups)"))
        cbWaMedia = check(tr("  + zdjęcia, filmy i notatki głosowe z WhatsAppa (duże!)", "  + WhatsApp photos, videos and voice notes (big!)"), false)
        listOf(cbContacts, cbCalls, cbSms, cbWa, cbWaMedia).forEach { root.addView(it) }
        root.addView(text(tr(
            "WhatsApp: przed kopią otwórz WhatsApp → Ustawienia → Czaty → Kopia zapasowa czatów → Utwórz kopię (lokalną).",
            "WhatsApp: before the backup open WhatsApp → Settings → Chats → Chat backup → Back up (local)."), 13f, false, 0xFF616161.toInt()))

        root.addView(text(tr("Gdzie zapisać", "Where to save"), 15f, true).apply { setPadding(0, dp(10), 0, 0) })
        val rg = RadioGroup(this)
        rbDownloads = RadioButton(this).apply { text = tr("Pobrane / PhoneBackupByPaker (łatwo pobrać kablem)", "Downloads / PhoneBackupByPaker (easy to pull over cable)"); isChecked = destTree == null; id = View.generateViewId() }
        rbFolder = RadioButton(this).apply { text = tr("Wybrany folder (np. karta SD, chmura)", "Chosen folder (e.g. SD card, cloud)"); isChecked = destTree != null; id = View.generateViewId() }
        rg.addView(rbDownloads); rg.addView(rbFolder)
        root.addView(rg)
        tvDest = text("", 13f, false, 0xFF616161.toInt())
        root.addView(tvDest)
        root.addView(button(tr("Wybierz folder zapisu…", "Choose save folder…")) {
            startActivityForResult(treeIntent(null), RC_DEST)
        })
        rbFolder.setOnCheckedChangeListener { _, _ -> updateDest() }
        updateDest()

        btnBackup = button(tr("Zrób kopię zapasową", "Back up now")) { onBackupClick() }
        root.addView(btnBackup)
        tvStatus = text("", 14f, true, 0xFF1565C0.toInt())
        root.addView(tvStatus)

        // ---- przywracanie
        root.addView(text(tr("Przywróć", "Restore"), 18f, true).apply { setPadding(0, dp(20), 0, dp(4)) })
        btnPickRestore = button(tr("Wybierz folder z kopią…", "Choose the backup folder…")) {
            startActivityForResult(treeIntent(null), RC_RESTORE)
        }
        root.addView(btnPickRestore)
        tvRestoreInfo = text("", 13f, false, 0xFF616161.toInt())
        root.addView(tvRestoreInfo)
        cbRContacts = check(tr("Kontakty", "Contacts")).apply { isEnabled = false }
        cbRCalls = check(tr("Historia połączeń", "Call log")).apply { isEnabled = false }
        cbRSms = check(tr("SMS-y (na chwilę ustawi tę aplikację jako domyślną do SMS)", "SMS (briefly sets this app as the default SMS app)")).apply { isEnabled = false }
        cbRWa = check(tr("Czaty WhatsApp", "WhatsApp chats")).apply { isEnabled = false }
        listOf(cbRContacts, cbRCalls, cbRSms, cbRWa).forEach { root.addView(it) }
        btnRestore = button(tr("Przywróć zaznaczone", "Restore selected")) { onRestoreClick() }.apply { isEnabled = false }
        root.addView(btnRestore)
        btnDefaultBack = button(tr("Przywróć poprzednią aplikację SMS", "Switch back to the previous SMS app")) { giveBackSms() }.apply { visibility = View.GONE }
        root.addView(btnDefaultBack)
        root.addView(text(tr(
            "Duplikaty są pomijane – można przywracać wielokrotnie. Podczas przywracania SMS-ów ta aplikacja jest domyślną aplikacją SMS i nie odbiera nowych wiadomości, więc zrób to szybko i od razu oddaj domyślną aplikację.",
            "Duplicates are skipped – restoring twice is safe. While SMS are restored this app is the default SMS app and does not receive new messages, so do it quickly and hand the role back right away."), 12f, false, 0xFF616161.toInt()))

        tvLog = text("", 12f, false, 0xFF424242.toInt()).apply { typeface = Typeface.MONOSPACE; setPadding(0, dp(16), 0, 0) }
        root.addView(tvLog)
        root.addView(text("GPL-3.0 · © 2026 jkusa87-art · v$VERSION", 11f, false, 0xFF9E9E9E.toInt()).apply { gravity = Gravity.CENTER })

        setContentView(ScrollView(this).apply { addView(root) })
        handleAuto(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuto(intent)
    }

    private fun updateDest() {
        tvDest.text = if (destTree != null) tr("Wybrany folder: ", "Chosen folder: ") + (destTree?.lastPathSegment ?: "")
        else tr("Folder zapisu: Pobrane/PhoneBackupByPaker/<model>_<data>", "Save folder: Downloads/PhoneBackupByPaker/<model>_<date>")
    }

    private fun ui(f: () -> Unit) = runOnUiThread(f)
    private fun status(s: String) = ui { tvStatus.text = s }
    private fun log(s: String) = ui { tvLog.append(s + "\n") }

    private fun setBusy(b: Boolean) {
        busy = b
        ui {
            btnBackup.isEnabled = !b
            btnRestore.isEnabled = !b && restoreSrc != null
            if (b) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (b) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "paker:backup").apply { acquire(6 * 60 * 60 * 1000L) }
        } else {
            wake?.let { if (it.isHeld) it.release() }
            wake = null
        }
    }

    private fun dialog(title: String, msg: String, ok: () -> Unit = {}) = ui {
        AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK") { _, _ -> ok() }.show()
    }

    // ---------------------------------------------------------------- uprawnienia i wybieraki

    private fun has(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun ensurePerms(perms: List<String>, then: () -> Unit): Boolean {
        val missing = perms.filter { !has(it) }
        if (missing.isEmpty() || permAsked) return true
        permAsked = true
        pending = then
        requestPermissions(missing.toTypedArray(), RC_PERM)
        return false
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val p = pending; pending = null
        p?.invoke()
    }

    private fun treeIntent(initial: Uri?): Intent {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        i.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        )
        if (initial != null && Build.VERSION.SDK_INT >= 26) i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, initial)
        return i
    }

    private fun waInitial() = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Android/media/com.whatsapp")

    private fun persist(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: Exception) {
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        val ok = resultCode == RESULT_OK
        when (requestCode) {
            RC_DEST -> if (ok && uri != null) {
                persist(uri); destTree = uri; prefs.edit().putString("destTree", uri.toString()).apply()
                rbFolder.isChecked = true; updateDest()
                pending?.let { pending = null; it() }
            } else pending = null
            RC_WA_SRC -> if (ok && uri != null) {
                persist(uri); waSrcTree = uri
                pending?.let { pending = null; it() }
            } else { pending = null; log(tr("Nie wybrano folderu WhatsAppa.", "No WhatsApp folder chosen.")) }
            RC_WA_DST -> if (ok && uri != null) {
                persist(uri); waDstTree = uri
                pending?.let { pending = null; it() }
            } else { pending = null; cbRWa.isChecked = false; log(tr("Nie wybrano folderu WhatsAppa – pomijam.", "No WhatsApp folder chosen – skipping.")) }
            RC_RESTORE -> if (ok && uri != null) {
                persist(uri); restoreTree = uri; restoreSrc = TreeSource(this, uri); scanRestore()
            }
            RC_ROLE -> {
                if (!isDefaultSms()) {
                    cbRSms.isChecked = false
                    log(tr("Nie ustawiono domyślnej aplikacji SMS – SMS-y pominięte.", "Default SMS app not set – SMS skipped."))
                }
                pending?.let { pending = null; it() }
            }
        }
    }

    private fun isDefaultSms() = Telephony.Sms.getDefaultSmsPackage(this) == packageName

    // ---------------------------------------------------------------- kopia

    private fun readOpts() = Opts(cbContacts.isChecked, cbCalls.isChecked, cbSms.isChecked, cbWa.isChecked, cbWa.isChecked && cbWaMedia.isChecked)

    private fun onBackupClick() {
        if (busy) return
        val o = readOpts()
        if (!o.contacts && !o.calls && !o.sms && !o.wa) { Toast.makeText(this, tr("Nic nie zaznaczono", "Nothing selected"), Toast.LENGTH_SHORT).show(); return }
        val perms = ArrayList<String>()
        if (o.contacts || o.calls || o.sms) perms.add(Manifest.permission.READ_CONTACTS)
        if (o.calls) perms.add(Manifest.permission.READ_CALL_LOG)
        if (o.sms) perms.add(Manifest.permission.READ_SMS)
        if (o.wa && Build.VERSION.SDK_INT < 30 && Build.VERSION.SDK_INT <= 32) perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        if (rbDownloads.isChecked && Build.VERSION.SDK_INT <= 28) perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (!ensurePerms(perms) { onBackupClick() }) return

        if (rbFolder.isChecked && destTree == null) { pending = { onBackupClick() }; startActivityForResult(treeIntent(null), RC_DEST); return }

        var wa: Pair<String, Source>? = null
        if (o.wa) {
            wa = findWhatsApp()
            if (wa == null) {
                if (Build.VERSION.SDK_INT >= 30) {
                    pending = { onBackupClick() }
                    dialog(
                        tr("Wskaż folder WhatsAppa", "Choose the WhatsApp folder"),
                        tr(
                            "Android nie pozwala czytać folderów innych aplikacji bez Twojej zgody. Na następnym ekranie wejdź w Android → media → com.whatsapp i stuknij „Użyj tego folderu”, potem „Zezwalaj”.",
                            "Android does not let apps read other apps' folders without your consent. On the next screen go to Android → media → com.whatsapp, tap “Use this folder”, then “Allow”."
                        )
                    ) { startActivityForResult(treeIntent(waInitial()), RC_WA_SRC) }
                    return
                }
                log(tr("Nie znaleziono folderu WhatsAppa – pomijam.", "WhatsApp folder not found – skipping."))
            }
        }
        val folder = (Build.MODEL ?: "phone").replace(Regex("[^A-Za-z0-9._-]"), "_") + "_" + SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
        val sink: Sink
        val label: String
        if (rbFolder.isChecked && destTree != null) {
            sink = SubSink(TreeSink(this, destTree!!), "PhoneBackupByPaker_$folder"); label = destTree!!.lastPathSegment + "/PhoneBackupByPaker_$folder"
        } else {
            sink = DownloadSink(this, folder); label = "Download/PhoneBackupByPaker/$folder"
        }
        permAsked = false
        tvLog.text = ""
        Thread { performBackup(sink, label, o, wa, null) }.start()
    }

    /** Szuka folderu WhatsAppa: wybrany przez uzytkownika (SAF) albo klasyczne sciezki (Android 10 i starszy). */
    private fun findWhatsApp(): Pair<String, Source>? {
        waSrcTree?.let { tree ->
            val ts = TreeSource(this, tree)
            val pkg = if (DocumentsContract.getTreeDocumentId(tree).contains("w4b")) "com.whatsapp.w4b" else "com.whatsapp"
            for (base in listOf("", "WhatsApp", "WhatsApp Business"))
                if (ts.exists(join(base, "Databases")) || ts.exists(join(base, "Backups"))) return pkg to SubSource(ts, base)
        }
        if (Build.VERSION.SDK_INT < 30 && has(Manifest.permission.READ_EXTERNAL_STORAGE)) {
            @Suppress("DEPRECATION")
            val sd = android.os.Environment.getExternalStorageDirectory()
            for ((pkg, rel) in listOf(
                "com.whatsapp" to "Android/media/com.whatsapp/WhatsApp", "com.whatsapp" to "WhatsApp",
                "com.whatsapp.w4b" to "Android/media/com.whatsapp.w4b/WhatsApp Business", "com.whatsapp.w4b" to "WhatsApp Business"
            )) {
                val f = File(sd, rel)
                if (File(f, "Databases").isDirectory || File(f, "Backups").isDirectory) return pkg to FileSource(f)
            }
        }
        return null
    }

    fun performBackup(sink: Sink, label: String, o: Opts, wa: Pair<String, Source>?, statusFile: File?) {
        setBusy(true)
        val man = JSONObject()
        man.put("app", "Phone Backup by Paker").put("version", VERSION)
        man.put("device", (Build.MANUFACTURER ?: "") + " " + (Build.MODEL ?: "")).put("android", Build.VERSION.RELEASE)
        man.put("date", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date()))
        var errors = 0
        fun fail(what: String, e: Throwable) { errors++; log("✗ $what: ${e.javaClass.simpleName} ${e.message ?: ""}") }
        statusFile?.writeText("""{"state":"running"}""")
        try {
            if (o.contacts) try {
                if (!has(Manifest.permission.READ_CONTACTS)) throw SecurityException("READ_CONTACTS")
                status(tr("Kontakty…", "Contacts…"))
                val n = sink.open("", "contacts.vcf").use { Backup.contacts(this, it) { c -> status(tr("Kontakty: ", "Contacts: ") + c) } }
                man.put("contacts", n); log("✓ " + tr("Kontakty: ", "Contacts: ") + n)
            } catch (e: Throwable) { fail("contacts", e) }
            if (o.calls) try {
                if (!has(Manifest.permission.READ_CALL_LOG)) throw SecurityException("READ_CALL_LOG")
                status(tr("Połączenia…", "Calls…"))
                val n = sink.open("", "calls.xml").use { Backup.calls(this, it) { c -> status(tr("Połączenia: ", "Calls: ") + c) } }
                man.put("calls", n); log("✓ " + tr("Połączenia: ", "Calls: ") + n)
            } catch (e: Throwable) { fail("calls", e) }
            if (o.sms) try {
                if (!has(Manifest.permission.READ_SMS)) throw SecurityException("READ_SMS")
                status(tr("SMS-y…", "SMS…"))
                val n = sink.open("", "sms.xml").use { Backup.sms(this, it) { c -> status("SMS: $c") } }
                man.put("sms", n); log("✓ SMS: $n")
            } catch (e: Throwable) { fail("sms", e) }
            if (o.wa && wa != null) try {
                val (pkg, src) = wa
                var files = 0; var bytes = 0L
                val dirs = if (o.waMedia) listOf("Databases", "Backups", "Media") else listOf("Databases", "Backups")
                for (d in dirs) {
                    if (!src.exists(d)) continue
                    copyTree(src, d, sink, "whatsapp/$pkg/$d", false, { p, b ->
                        files++; bytes += b
                        if (files % 20 == 0) status("WhatsApp: $files " + tr("plików", "files") + " (" + (bytes / 1048576) + " MB)")
                    }, { false })
                }
                man.put("whatsapp", JSONObject().put("package", pkg).put("files", files).put("bytes", bytes).put("media", o.waMedia))
                log("✓ WhatsApp: $files " + tr("plików", "files") + ", " + (bytes / 1048576) + " MB")
            } catch (e: Throwable) { fail("whatsapp", e) }
            man.put("errors", errors)
            sink.open("", "paker-phone.json").use { it.write(man.toString(2).toByteArray()) }
            statusFile?.writeText(JSONObject(man.toString()).put("state", if (errors == 0) "done" else "error").toString())
            status(tr("Gotowe. ", "Done. ") + label)
            log("→ $label")
            if (statusFile == null) dialog(
                if (errors == 0) tr("Kopia gotowa", "Backup finished") else tr("Kopia z błędami", "Backup finished with errors"),
                label
            )
        } catch (e: Throwable) {
            log("✗ " + e.message)
            statusFile?.writeText("""{"state":"error","message":"${(e.message ?: "").replace("\"", "'")}"}""")
        } finally {
            setBusy(false)
        }
    }

    // ---------------------------------------------------------------- przywracanie

    private fun scanRestore() {
        val s = restoreSrc ?: return
        val hasC = s.exists("contacts.vcf"); val hasCa = s.exists("calls.xml"); val hasS = s.exists("sms.xml")
        val hasW = s.exists("whatsapp") && s.list("whatsapp").isNotEmpty()
        cbRContacts.isEnabled = hasC; cbRContacts.isChecked = hasC
        cbRCalls.isEnabled = hasCa; cbRCalls.isChecked = hasCa
        cbRSms.isEnabled = hasS; cbRSms.isChecked = hasS
        cbRWa.isEnabled = hasW; cbRWa.isChecked = hasW
        val any = hasC || hasCa || hasS || hasW
        tvRestoreInfo.text = if (any) {
            tr("Znaleziono w kopii: ", "Found in the backup: ") + listOfNotNull(
                if (hasC) tr("kontakty", "contacts") else null, if (hasCa) tr("połączenia", "calls") else null,
                if (hasS) "SMS" else null, if (hasW) "WhatsApp" else null
            ).joinToString(", ")
        } else tr("W tym folderze nie ma kopii. Wybierz folder, w którym są pliki sms.xml / calls.xml / contacts.vcf.", "No backup in this folder. Choose the folder with sms.xml / calls.xml / contacts.vcf.")
        btnRestore.isEnabled = any && !busy
    }

    private fun onRestoreClick() {
        if (busy) return
        val s = restoreSrc ?: return
        val perms = ArrayList<String>()
        if (cbRCalls.isChecked) { perms.add(Manifest.permission.READ_CALL_LOG); perms.add(Manifest.permission.WRITE_CALL_LOG) }
        if (cbRSms.isChecked) perms.add(Manifest.permission.READ_SMS)
        if (!ensurePerms(perms) { onRestoreClick() }) return
        if (cbRSms.isChecked && !isDefaultSms()) {
            prefs.edit().putString("prevSms", Telephony.Sms.getDefaultSmsPackage(this) ?: "").apply()
            pending = { onRestoreClick() }
            requestSmsRole(); return
        }
        if (cbRWa.isChecked && waDstTree == null) {
            pending = { onRestoreClick() }
            dialog(
                tr("Wskaż folder WhatsAppa", "Choose the WhatsApp folder"),
                tr(
                    "Najpierw zainstaluj WhatsAppa i otwórz go tylko do ekranu z numerem telefonu – NIE weryfikuj numeru. Potem wróć tu i wskaż Android → media → com.whatsapp („Użyj tego folderu”, „Zezwalaj”). Po przywróceniu otwórz WhatsAppa, zweryfikuj ten sam numer i wybierz „Przywróć”.",
                    "First install WhatsApp and open it only up to the phone number screen – do NOT verify the number. Then come back and choose Android → media → com.whatsapp (“Use this folder”, “Allow”). After restoring open WhatsApp, verify the same number and choose “Restore”."
                )
            ) { startActivityForResult(treeIntent(waInitial()), RC_WA_DST) }
            return
        }
        permAsked = false
        val o = Opts(cbRContacts.isChecked, cbRCalls.isChecked, cbRSms.isChecked, cbRWa.isChecked, false)
        tvLog.text = ""
        Thread { performRestore(s, o, null) }.start()
    }

    private fun requestSmsRole() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS)) startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_SMS), RC_ROLE)
            else { cbRSms.isChecked = false; log(tr("Ten telefon nie pozwala na zmianę aplikacji SMS.", "This phone cannot change the SMS app.")); pending?.let { pending = null; it() } }
        } else {
            startActivityForResult(
                Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName), RC_ROLE
            )
        }
    }

    fun performRestore(src: Source, o: Opts, statusFile: File?) {
        setBusy(true)
        var errors = 0
        var smsDone = false
        fun fail(what: String, e: Throwable) { errors++; log("✗ $what: ${e.javaClass.simpleName} ${e.message ?: ""}") }
        statusFile?.writeText("""{"state":"running"}""")
        try {
            if (o.calls && src.exists("calls.xml")) try {
                status(tr("Połączenia…", "Calls…"))
                val (a, sk) = src.open("calls.xml")!!.use { Restore.calls(this, it) { c -> status(tr("Połączenia: ", "Calls: ") + c) } }
                log("✓ " + tr("Połączenia: dodano $a, pominięto duplikatów $sk", "Calls: added $a, skipped duplicates $sk"))
            } catch (e: Throwable) { fail("calls", e) }
            if (o.sms && src.exists("sms.xml")) try {
                if (!isDefaultSms()) throw SecurityException(tr("to nie jest domyślna aplikacja SMS", "not the default SMS app"))
                status("SMS…")
                val (a, sk) = src.open("sms.xml")!!.use { Restore.sms(this, it) { c -> status("SMS: $c") } }
                smsDone = true
                log("✓ " + tr("SMS: dodano $a, pominięto duplikatów $sk", "SMS: added $a, skipped duplicates $sk"))
            } catch (e: Throwable) { fail("sms", e) }
            if (o.wa && src.exists("whatsapp") && statusFile == null) try {
                val tree = waDstTree ?: throw IllegalStateException("no WhatsApp folder")
                val ts = TreeSink(this, tree)
                val base = when {
                    ts.src.exists("Databases") -> ""
                    ts.src.exists("WhatsApp") -> "WhatsApp"
                    ts.src.exists("WhatsApp Business") -> "WhatsApp Business"
                    else -> if (DocumentsContract.getTreeDocumentId(tree).contains("w4b")) "WhatsApp Business" else "WhatsApp"
                }
                val sink = SubSink(ts, base)
                var files = 0
                for (pkgEntry in src.list("whatsapp")) {
                    if (!pkgEntry.isDir) continue
                    // kopie sa w whatsapp/<pakiet>/{Databases,Backups,Media}
                    for (d in src.list("whatsapp/${pkgEntry.name}")) {
                        if (!d.isDir) continue
                        copyTree(src, "whatsapp/${pkgEntry.name}/${d.name}", sink, d.name, true, { _, _ ->
                            files++; if (files % 20 == 0) status("WhatsApp: $files " + tr("plików", "files"))
                        }, { false })
                    }
                }
                log("✓ WhatsApp: $files " + tr("plików. Teraz otwórz WhatsAppa, zweryfikuj ten sam numer i wybierz „Przywróć”.", "files. Now open WhatsApp, verify the same number and choose “Restore”."))
            } catch (e: Throwable) { fail("whatsapp", e) }
            if (o.contacts && src.exists("contacts.vcf") && statusFile == null) {
                val u = src.uri("contacts.vcf")
                ui {
                    try {
                        startActivity(
                            Intent(Intent.ACTION_VIEW).setDataAndType(u, "text/x-vcard")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        )
                        log(tr("Kontakty: otwarto import w aplikacji Kontakty – potwierdź tam.", "Contacts: import opened in the Contacts app – confirm there."))
                    } catch (e: Exception) {
                        log("✗ " + tr("Brak aplikacji do importu .vcf – otwórz plik contacts.vcf w aplikacji Kontakty.", "No app to import .vcf – open contacts.vcf from the Contacts app."))
                    }
                }
            }
            status(if (errors == 0) tr("Gotowe.", "Done.") else tr("Gotowe, z błędami.", "Done, with errors."))
            statusFile?.writeText("""{"state":"${if (errors == 0) "done" else "error"}","smsRestored":$smsDone}""")
            if (isDefaultSms()) ui {
                btnDefaultBack.visibility = View.VISIBLE
                if (statusFile == null) AlertDialog.Builder(this)
                    .setTitle(tr("Oddaj aplikację SMS", "Hand back the SMS app"))
                    .setMessage(tr("Ta aplikacja jest teraz domyślną aplikacją SMS i nie odbiera nowych wiadomości. Przywróć poprzednią aplikację SMS.", "This app is now the default SMS app and does not receive new messages. Switch back to your previous SMS app."))
                    .setPositiveButton(tr("Przywróć", "Switch back")) { _, _ -> giveBackSms() }
                    .setNegativeButton(tr("Później", "Later"), null).show()
            }
        } catch (e: Throwable) {
            log("✗ " + e.message)
            statusFile?.writeText("""{"state":"error"}""")
        } finally {
            setBusy(false)
        }
    }

    private fun giveBackSms() {
        val prev = prefs.getString("prevSms", "") ?: ""
        if (Build.VERSION.SDK_INT < 29 && prev.isNotEmpty()) {
            startActivity(
                Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, prev)
            )
        } else {
            try { startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
            catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
            Toast.makeText(this, tr("Wybierz „Aplikacja do SMS-ów” i wskaż poprzednią aplikację", "Choose “SMS app” and pick your previous app"), Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::btnDefaultBack.isInitialized) btnDefaultBack.visibility = if (isDefaultSms()) View.VISIBLE else View.GONE
    }

    // ---------------------------------------------------------------- tryb automatyczny (z komputera przez ADB)
    //  adb shell am start -n pl.paker.phonebackup/.MainActivity --es auto backup   -> .../files/export/{sms.xml,calls.xml,contacts.vcf,status.json}
    //  adb shell am start -n pl.paker.phonebackup/.MainActivity --es auto restore  <- .../files/import/{sms.xml,calls.xml}
    //  Uprawnienia mozna nadac wczesniej: adb shell pm grant pl.paker.phonebackup android.permission.READ_SMS (itd.)

    private fun handleAuto(i: Intent?) {
        when (i?.getStringExtra("auto")) {
            "backup" -> autoBackup()
            "restore" -> autoRestore()
        }
    }

    private fun autoDir() = getExternalFilesDir(null) ?: filesDir

    private fun autoBackup() {
        if (busy) return
        val perms = listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_SMS)
        if (!ensurePerms(perms) { autoBackup() }) return
        val dir = File(autoDir(), "export")
        dir.deleteRecursively(); dir.mkdirs()
        permAsked = false
        Thread { performBackup(FileSink(dir), dir.absolutePath, Opts(true, true, true, false, false), null, File(autoDir(), "status.json")) }.start()
    }

    private fun autoRestore() {
        if (busy) return
        val dir = File(autoDir(), "import")
        restoreSrc = FileSource(dir)
        val perms = listOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG, Manifest.permission.READ_SMS)
        if (!ensurePerms(perms) { autoRestore() }) return
        val wantSms = File(dir, "sms.xml").exists()
        if (wantSms && !isDefaultSms() && !roleAsked) {
            roleAsked = true
            prefs.edit().putString("prevSms", Telephony.Sms.getDefaultSmsPackage(this) ?: "").apply()
            cbRSms.isChecked = true
            pending = { autoRestore() }
            requestSmsRole(); return
        }
        permAsked = false; roleAsked = false
        Thread { performRestore(FileSource(dir), Opts(false, true, wantSms && isDefaultSms(), false, false), File(autoDir(), "status.json")) }.start()
    }
}
