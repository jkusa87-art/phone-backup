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
import android.graphics.drawable.AnimationDrawable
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
import android.widget.ImageView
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


class Opts(
    val contacts: Boolean, val calls: Boolean, val sms: Boolean,
    val wa: Boolean, val waMedia: Boolean
)

class MainActivity : Activity() {
    /** Pilot telewizora i klawiatura: strzałki chodzą po przyciskach. */
    override fun dispatchKeyEvent(e: android.view.KeyEvent) = PakerPilot.key(this, e) || super.dispatchKeyEvent(e)

    companion object {
        const val RC_DEST = 1
        const val RC_RESTORE = 2
        const val RC_WA_SRC = 3
        const val RC_WA_DST = 4
        const val RC_ROLE = 5
        const val RC_PERM = 6
        const val RC_GOOGLE = 7
        const val RC_ACCT = 8
        const val VERSION = "1.10.5"
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var cbContacts: CheckBox
    private lateinit var cbCalls: CheckBox
    private lateinit var cbSms: CheckBox
    private lateinit var cbWa: CheckBox
    private lateinit var cbWaMedia: CheckBox
    private lateinit var rbDownloads: RadioButton
    private lateinit var rbFolder: RadioButton
    private lateinit var rbGoogle: RadioButton
    private lateinit var btnGoogleRestore: Button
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
    private var extractedDir: File? = null
    private var pending: (() -> Unit)? = null
    private var permAsked = false
    private var roleAsked = false
    @Volatile private var busy = false
    private var wake: PowerManager.WakeLock? = null

    // ---------------------------------------------------------------- UI (wyglad rodziny Paker: kremowe tlo, biale karty, pomaranczowy akcent)

    private fun dp(n: Int) = Ui.dp(this, n)

    private fun text(s: String, size: Float = 15f, bold: Boolean = false, color: Int = Ui.INK) =
        TextView(this).apply {
            this.text = s; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }

    private fun muted(s: String, size: Float = 13f) = text(s, size, false, Ui.MUTED)

    private fun check(s: String, on: Boolean = true) = CheckBox(this).apply { text = s; isChecked = on; textSize = 15f; Ui.tint(this) }

    private fun radio(s: String, on: Boolean) = RadioButton(this).apply { text = s; isChecked = on; textSize = 15f; id = View.generateViewId(); Ui.tint(this) }

    private fun button(s: String, primary: Boolean = false, f: () -> Unit) = Button(this).apply {
        text = s; setOnClickListener { f() }
        Ui.styleButton(this@MainActivity, this, primary)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(8) }
    }

    /** Animowana ikona programu (klatki z jednego źródła na stronie jkusa87-art.github.io); gra w kółko, bez zużycia baterii poza ekranem. */
    private fun animatedLogo(): ImageView {
        val ms = intArrayOf(320, 55, 55, 55, 320, 55, 55, 55, 320, 55, 55, 55, 320, 55, 55, 55, 1100, 55, 55, 55)
        val frames = intArrayOf(
            R.drawable.anim_00,
            R.drawable.anim_01,
            R.drawable.anim_02,
            R.drawable.anim_03,
            R.drawable.anim_04,
            R.drawable.anim_05,
            R.drawable.anim_06,
            R.drawable.anim_07,
            R.drawable.anim_08,
            R.drawable.anim_09,
            R.drawable.anim_10,
            R.drawable.anim_11,
            R.drawable.anim_12,
            R.drawable.anim_13,
            R.drawable.anim_14,
            R.drawable.anim_15,
            R.drawable.anim_16,
            R.drawable.anim_17,
            R.drawable.anim_18,
            R.drawable.anim_19,
        )
        val anim = AnimationDrawable().apply {
            isOneShot = false
            for (i in frames.indices) addFrame(resources.getDrawable(frames[i], theme), ms[i])
        }
        return ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(anim)
            contentDescription = "Phone Backup by Paker"
            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { if (anim.numberOfFrames > 1) anim.start() }
                override fun onViewDetachedFromWindow(v: View) { anim.stop() }
            })
        }
    }

    private fun appVersion(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: VERSION
    } catch (_: Throwable) { VERSION }

    private fun section(title: String) = text(title, 18f, true).apply { setPadding(0, 0, 0, dp(4)) }

    private fun card(stroke: Int = Ui.LINE, vararg v: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(14))
        background = Ui.round(this@MainActivity, Ui.CARD, 16, stroke)
        v.forEach { addView(it) }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
    }

    /** Standardowy pasek Paker: ikona i nazwa po lewej, jedyna ikona ustawień po prawej; nie przewija się z treścią. */
    private fun topBar() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(Ui.CARD); val slim = PakerAds.sideways(this@MainActivity); val edge = dp(if (PakerAds.wide(this@MainActivity)) 28 else 12) // telefon bokiem: cienka belka; telewizory obcinają krawędzie
        setPadding(edge, dp(2), edge, dp(2)); minimumHeight = dp(if (slim) 44 else 52)
        addView(animatedLogo(), LinearLayout.LayoutParams(dp(32), dp(32)).apply { rightMargin = dp(10) })
        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(Lang.appName(), 16f, true).apply { this.text = PakerIcons.named(Lang.appName()); setPadding(0, 0, 0, 0); isSingleLine = true; ellipsize = android.text.TextUtils.TruncateAt.END })
            addView(muted(Lang.tagline(), 12f).apply { setPadding(0, 0, 0, 0) })
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(ImageView(this@MainActivity).apply {
            setImageBitmap(PakerIcons.gear(dp(36), Ui.INK)); contentDescription = Lang.settings(); isClickable = true; isFocusable = true
            setOnClickListener { showSettings() }
        }, LinearLayout.LayoutParams(dp(36), dp(36)).apply { leftMargin = dp(8) })
    }

    private fun showSettings() {
        if (busy) return // zmiana trybu odtwarza okno, a kopia właśnie trwa
        val modes = listOf("auto", "light", "dark")
        PakerSettings(this, Ui.dark, Lang.code()).show(Lang.settings(), Lang.close(), Lang.themes(), modes.indexOf(prefs.getString("theme", "auto")).coerceAtLeast(0), Lang.language(), Lang.system(), Lang.NAMES, prefs.getString("lang", null),
            listOf<Pair<String, () -> Unit>>(PakerSettings.guide(this, "phone-backup", Lang.code(), Ui.dark), Lang.site() to { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://pakersoft.com/?app=phone-backup"))) } catch (_: Throwable) { } }),
            onTheme = { prefs.edit().putString("theme", modes[it]).apply(); recreate() },
            onLanguage = { prefs.edit().apply { if (it == null) remove("lang") else putString("lang", it) }.apply(); recreate() })
    }

    /** Tryb wybrany w ustawieniach obejmuje też okienka i pasek z innymi programami. */
    override fun attachBaseContext(base: Context) {
        val p = base.getSharedPreferences("paker", Context.MODE_PRIVATE)
        Lang.choose(p.getString("lang", null))
        val night = when (p.getString("theme", "auto")) { "light" -> false; "dark" -> true; else -> null }
        val c = android.content.res.Configuration(base.resources.configuration)
        if (night != null) c.uiMode = (c.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or (if (night) android.content.res.Configuration.UI_MODE_NIGHT_YES else android.content.res.Configuration.UI_MODE_NIGHT_NO)
        super.attachBaseContext(base.createConfigurationContext(c))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Ui.apply((resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES)
        setTheme(if (Ui.dark) R.style.AppThemeDark else R.style.AppTheme)
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.CARD
        window.navigationBarColor = if (Ui.dark || Build.VERSION.SDK_INT >= 26) Ui.CARD else android.graphics.Color.BLACK
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (Ui.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or (if (Build.VERSION.SDK_INT >= 26) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
        prefs = getSharedPreferences("paker", Context.MODE_PRIVATE)
        getExternalFilesDir(null) // tworzy folder files/ (dla trybu automatycznego z komputera)
        destTree = prefs.getString("destTree", null)?.let { Uri.parse(it) }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(24)) }

        root.addView(muted(tr(
            "Kopia i przywracanie kontaktów, połączeń, SMS-ów i czatów WhatsApp. Dane zostają na telefonie, w wybranym przez Ciebie miejscu albo na Twoim koncie Google.",
            "Back up and restore contacts, calls, SMS and WhatsApp chats. Data stays on the phone, in the place you choose or in your Google account."), 13f)
            .apply { setPadding(dp(2), dp(4), dp(2), 0) })

        // telefon trzymany bokiem: po lewej kopia, po prawej przywracanie; telewizor: co zapisać, gdzie zapisać i przywracanie
        val wide = PakerAds.wide(this)
        val side = wide || PakerAds.sideways(this)
        if (wide) root.setPadding(dp(24), dp(4), dp(24), dp(16))
        val columns = LinearLayout(this).apply { orientation = if (side) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL }
        root.addView(columns)
        fun column(v: View) = columns.addView(v.apply { if (side) layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { topMargin = dp(8); if (columns.childCount > 0) leftMargin = dp(10) } })

        // ---- kopia
        cbContacts = check(tr("Kontakty (.vcf)", "Contacts (.vcf)"))
        cbCalls = check(tr("Historia połączeń", "Call log"))
        cbSms = check(tr("SMS-y (bez MMS)", "SMS (no MMS)"))
        cbWa = check(tr("Czaty WhatsApp (baza i kopie)", "WhatsApp chats (database and backups)"))
        cbWaMedia = check(tr("+ zdjęcia, filmy i notatki głosowe z WhatsAppa (duże!)", "+ WhatsApp photos, videos and voice notes (big!)"), false)
            .apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(28) } }
        rbDownloads = radio(tr("Pobrane / Paker / Kopia telefonu (łatwo pobrać kablem)", "Downloads / Paker / Phone Backup (easy to pull over cable)"), destTree == null)
        rbFolder = radio(tr("Wybrany folder (np. karta SD, chmura)", "Chosen folder (e.g. SD card, cloud)"), destTree != null)
        rbGoogle = radio(tr("Konto Google (Dysk Google) – jeden plik ZIP", "Google account (Google Drive) – one ZIP file"), false)
        val rg = RadioGroup(this).apply { addView(rbDownloads); addView(rbFolder); addView(rbGoogle) }
        tvDest = muted("")
        btnBackup = button(tr("Zrób kopię zapasową", "Back up now"), true) { onBackupClick() }
        tvStatus = text("", 14f, true, Ui.ACCT)
        rbFolder.setOnCheckedChangeListener { _, _ -> updateDest() }
        rbGoogle.setOnCheckedChangeListener { _, _ -> updateDest() }
        updateDest()
        if (intent?.getStringExtra("auto") == null && savedInstanceState == null) ui { consentFlow() }

        val what = arrayOf<View>(
            section(tr("Zrób kopię", "Back up")),
            cbContacts, cbCalls, cbSms, cbWa, cbWaMedia,
            muted(tr(
                "WhatsApp: przed kopią otwórz WhatsApp → Ustawienia → Czaty → Kopia zapasowa czatów → Utwórz kopię (lokalną).",
                "WhatsApp: before the backup open WhatsApp → Settings → Chats → Chat backup → Back up (local)."))
        )
        val where = arrayOf<View>(
            if (wide) section(tr("Gdzie zapisać", "Where to save")) else text(tr("Gdzie zapisać", "Where to save"), 15f, true).apply { setPadding(0, dp(12), 0, 0) },
            rg, tvDest,
            button(tr("Wybierz folder zapisu…", "Choose save folder…")) { pickTree(null, RC_DEST) },
            btnBackup, tvStatus
        )
        if (wide) { column(card(Ui.LINE, *what)); column(card(Ui.LINE, *where)) } else column(card(Ui.LINE, *what, *where))

        // ---- przywracanie
        btnPickRestore = button(tr("Wybierz folder z kopią…", "Choose the backup folder…")) {
            pickTree(null, RC_RESTORE)
        }
        btnGoogleRestore = button(tr("Wczytaj kopię z konta Google…", "Load backup from Google account…")) { pickGoogleZip() }
        tvRestoreInfo = muted("")
        cbRContacts = check(tr("Kontakty", "Contacts")).apply { isEnabled = false }
        cbRCalls = check(tr("Historia połączeń", "Call log")).apply { isEnabled = false }
        cbRSms = check(tr("SMS-y (na chwilę ustawi tę aplikację jako domyślną do SMS)", "SMS (briefly sets this app as the default SMS app)")).apply { isEnabled = false }
        cbRWa = check(tr("Czaty WhatsApp", "WhatsApp chats")).apply { isEnabled = false }
        btnRestore = button(tr("Przywróć zaznaczone", "Restore selected"), true) { onRestoreClick() }.apply { isEnabled = false }
        btnDefaultBack = button(tr("Przywróć poprzednią aplikację SMS", "Switch back to the previous SMS app")) { giveBackSms() }.apply { visibility = View.GONE }
        column(card(Ui.LINE,
            section(tr("Przywróć", "Restore")),
            muted(tr(
                "Kopię wskaż z folderu na telefonie albo wczytaj z Dysku Google – na innym telefonie zaloguj to samo konto Google.",
                "Pick the backup from a folder on the phone or load it from Google Drive – on another phone sign in to the same Google account.")),
            btnPickRestore, btnGoogleRestore, tvRestoreInfo,
            cbRContacts, cbRCalls, cbRSms, cbRWa, btnRestore, btnDefaultBack,
            muted(tr(
                "Duplikaty są pomijane – można przywracać wielokrotnie. Podczas przywracania SMS-ów ta aplikacja jest domyślną aplikacją SMS i nie odbiera nowych wiadomości, więc zrób to szybko i od razu oddaj domyślną aplikację.",
                "Duplicates are skipped – restoring twice is safe. While SMS are restored this app is the default SMS app and does not receive new messages, so do it quickly and hand the role back right away."), 12f)
                .apply { setPadding(0, dp(8), 0, 0) }
        ))

        tvLog = text("", 12f, false, Ui.MUTED).apply { typeface = Typeface.MONOSPACE; setPadding(dp(4), dp(14), dp(4), 0) }
        root.addView(tvLog)
        root.addView(text("GPL-3.0 · © 2026 PakerSoft (pakersoft.com)", 11f, false, Ui.MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) })

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Ui.BG); clipToPadding = false; isVerticalScrollBarEnabled = false
            addView(root)
        }
        // przewijana treść, a pod nią baner z innymi programami Paker
        val frame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(Ui.CARD)
            addView(topBar())
            addView(View(this@MainActivity).apply { setBackgroundColor(Ui.LINE) }, LinearLayout.LayoutParams(-1, dp(1)))
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            val ads = PakerAds.view(this@MainActivity, "phone-backup").apply { if (wide) setPadding(dp(16), 0, dp(20), dp(6)) }
            addView(ads)
            clipToPadding = false
            setOnApplyWindowInsetsListener { v, insets ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val i = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                    v.setPadding(i.left, i.top, i.right, i.bottom)
                    PakerAds.edge(ads, i.left, i.right)
                } else {
                    @Suppress("DEPRECATION")
                    v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
                }
                insets
            }
        }
        setContentView(frame)
        if (wide && Build.VERSION.SDK_INT >= 26) cbContacts.isFocusedByDefault = true // pilot zaczyna od pierwszej kolumny, a nie od koła zębatego
        PakerPilot.attach(window)
        if (wide) frame.post { if (!frame.isInTouchMode) cbContacts.requestFocus() }
        handleAuto(intent)
    }


    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuto(intent)
    }

    private fun updateDest() {
        tvDest.text = when {
            rbGoogle.isChecked -> tr(
                "Cała kopia powstanie jako jeden plik ZIP. Po zakończeniu wybierzesz Dysk Google, konto (to zalogowane na tym telefonie lub inne) i folder.",
                "The whole backup becomes one ZIP file. When it is ready you choose Google Drive, the account (the one signed in on this phone or another) and the folder."
            )
            destTree != null -> tr("Wybrany folder: ", "Chosen folder: ") + (destTree?.lastPathSegment ?: "")
            else -> tr("Folder zapisu: Pobrane/Paker/Kopia telefonu/<model>_<data>", "Save folder: Downloads/Paker/Phone Backup/<model>_<date>")
        }
    }

    private fun ui(f: () -> Unit) = runOnUiThread(f)
    private fun status(s: String) = ui { tvStatus.text = s }
    private fun log(s: String) = ui { tvLog.append(s + "\n") }

    @Synchronized private fun setBusy(b: Boolean) {
        if (busy == b) return
        busy = b
        ui {
            btnBackup.isEnabled = !b
            btnPickRestore.isEnabled = !b
            btnGoogleRestore.isEnabled = !b
            btnRestore.isEnabled = !b && restoreSrc != null
            if (b) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (b) {
            try {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "paker:backup").apply { acquire(6 * 60 * 60 * 1000L) }
            } catch (_: Throwable) { wake = null } // blokada uspienia jest tylko dodatkiem - kopia ma isc dalej
        } else {
            wake?.let { if (it.isHeld) it.release() }
            wake = null
        }
    }

    private fun dialog(title: String, msg: String, ok: () -> Unit = {}) = ui {
        AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK") { _, _ -> ok() }.show()
    }

    // ---------------------------------------------------------------- uprawnienia i wybieraki

    // Aplikacje instalowane spoza Sklepu Play maja SMS-y i polaczenia na liscie "ustawien z ograniczeniami" - uprawnienie trzeba odblokowac recznie.
    private fun smsHelp() = dialog(
        tr("Brak zgody na SMS-y", "SMS permission missing"),
        tr(
            "Android zablokował dostęp do SMS-ów (aplikacja jest spoza Sklepu Play). Otworzę ustawienia aplikacji: stuknij ⋮ w prawym górnym rogu → „Zezwól na ustawienia z ograniczeniami”, potem Uprawnienia → SMS → Zezwól. Wróć i zrób kopię ponownie.",
            "Android blocked SMS access (app installed outside Play Store). I will open app settings: tap ⋮ at the top right → “Allow restricted settings”, then Permissions → SMS → Allow. Come back and run the backup again."
        )
    ) { try { startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) } catch (_: Throwable) {} }

    // Jedno pytanie na starcie: "Tak" i aplikacja sama prosi Androida o kontakty, polaczenia i SMS-y oraz o folder WhatsAppa.
    private fun consentFlow() {
        val need = listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_SMS).filter { !has(it) }
        val needWa = Build.VERSION.SDK_INT >= 30 && waSrcTree == null && !prefs.getBoolean("waAsked", false)
        if (need.isEmpty() && !needWa) return
        AlertDialog.Builder(this)
            .setTitle(tr("Zgoda na dostęp", "Access consent"))
            .setMessage(tr(
                "Żeby zrobić i przywrócić kopię, aplikacja potrzebuje Twojej zgody na:\n• kontakty\n• historię połączeń\n• SMS-y\n• czaty WhatsApp (wskażesz folder)\n\nDane zostają na telefonie albo trafiają tam, gdzie sam wskażesz. Zezwolić?",
                "To back up and restore, the app needs your consent for:\n• contacts\n• call history\n• SMS\n• WhatsApp chats (you pick the folder)\n\nData stays on the phone or goes where you choose. Allow?"
            ))
            .setPositiveButton(tr("Tak, zezwalam", "Yes, allow")) { _, _ ->
                pending = { afterConsent(needWa) }
                permAsked = true
                if (need.isEmpty()) { permAsked = false; val p = pending; pending = null; p?.invoke() }
                else requestPermissions(need.toTypedArray(), RC_PERM)
            }
            .setNegativeButton(tr("Nie teraz", "Not now"), null)
            .show()
    }

    private fun afterConsent(needWa: Boolean) {
        permAsked = false
        if (needWa) {
            prefs.edit().putBoolean("waAsked", true).apply()
            pending = { smsCheck() }
            pickTree(waInitial(), RC_WA_SRC)
        } else smsCheck()
    }

    private fun smsCheck() { if (!has(Manifest.permission.READ_SMS)) smsHelp() }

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

    /** Telewizory często nie mają systemowego okna wyboru folderu. Bez tej osłony program by się wtedy wyłączył. */
    private fun pickTree(initial: Uri?, code: Int) {
        try { startActivityForResult(treeIntent(initial), code) } catch (_: android.content.ActivityNotFoundException) {
            pending = null
            if (code == RC_DEST && destTree == null) rbDownloads.isChecked = true
            if (code == RC_WA_DST) cbRWa.isChecked = false
            val s = tr("To urządzenie nie ma okna wyboru folderu.", "This device has no folder picker.")
            Toast.makeText(this, s, Toast.LENGTH_LONG).show(); log(s)
        }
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
            RC_RESTORE -> if (!busy && ok && uri != null) {
                try {
                    persist(uri)
                    val selected = TreeSource(this, uri)
                    selected.list("")
                    extractedDir?.deleteRecursively(); extractedDir = null; restoreTree = uri; restoreSrc = selected; scanRestore()
                } catch (_: Exception) { log(tr("Nie można odczytać wybranego folderu.", "Cannot read the selected folder.")) }
            }
            RC_GOOGLE -> if (ok && uri != null) loadZip(uri)
            RC_ACCT -> {
                val name = data?.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME)
                if (ok && name != null) { googleAccount = name; val p = pending; pending = null; p?.invoke() }
                else { pending = null; log(tr("Nie wybrano konta Google.", "No Google account chosen.")) }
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

    // ---------------------------------------------------------------- konto Google (Dysk Google)

    /** Oddaje gotowy ZIP Dyskowi Google (okno „Zapisz na Dysku”: konto i folder wybiera uzytkownik). */
    private var googleAccount: String? = null

    /** Systemowe okno wyboru konta: konta Google z telefonu albo "Dodaj konto" (logowanie innym kontem odbywa sie w oknie Androida). */
    private fun chooseGoogleAccount(next: () -> Unit) {
        pending = next
        @Suppress("DEPRECATION")
        val i = android.accounts.AccountManager.newChooseAccountIntent(
            null, null, arrayOf("com.google"), true,
            tr("Na które konto Google zapisać kopię? Możesz też dodać inne konto.", "Which Google account should the backup go to? You can also add another account."),
            null, null, null
        )
        try { startActivityForResult(i, RC_ACCT) } catch (e: Exception) { pending = null; log("✗ " + e.message) }
    }

    private fun shareZip(f: File) {
        val u = shareUri(this, f) ?: return
        val send = Intent(Intent.ACTION_SEND).setType("application/zip")
            .putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_SUBJECT, f.name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        googleAccount?.let { send.putExtra("authAccount", it).putExtra("android.intent.extra.EMAIL", arrayOf(it)) }
        send.clipData = android.content.ClipData.newRawUri(f.name, u)
        val acct = googleAccount; googleAccount = null // przy nastepnej kopii pytamy o konto od nowa
        dialog(
            tr("Kopia gotowa – zapisz ją na Dysku Google", "Backup ready – save it to Google Drive"),
            tr(
                "Wybrane konto: {0}. Plik ma {1} MB. Na następnym ekranie (Zapisz na Dysku) wybierz konto Google i folder, potem stuknij Zapisz. Na innym telefonie wczytasz go z tego samego konta przyciskiem „Wczytaj kopię z konta Google”.",
                "Chosen account: {0}. The file is {1} MB. On the next screen (Save to Drive) choose the Google account and folder, then tap Save. On another phone load it from the same account with “Load backup from Google account”.",
                acct ?: "-", f.length() / 1048576
            )
        ) {
            try { startActivity(Intent(send).setPackage("com.google.android.apps.docs")) }
            catch (_: Exception) {
                try { startActivity(Intent.createChooser(send, tr("Zapisz kopię…", "Save the backup…"))) }
                catch (e: Exception) { log("✗ " + e.message) }
            }
        }
    }

    private fun pickGoogleZip() { chooseGoogleAccount { pickGoogleZip2() } }

    private fun pickGoogleZip2() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        try { startActivityForResult(i, RC_GOOGLE) } catch (e: Exception) { log("✗ " + e.message) }
    }

    /** Rozpakowuje wybrany ZIP (np. z Dysku Google) i pokazuje, co jest w kopii. */
    private fun loadZip(uri: Uri) {
        if (busy) return
        setBusy(true)
        Thread {
            try {
                status(tr("Wczytuję kopię…", "Loading the backup…"))
                val dir = File(workDir(this), "unzipped-" + java.util.UUID.randomUUID())
                val n = (contentResolver.openInputStream(uri) ?: throw java.io.IOException("openInputStream")).use { ins ->
                    unzipTo(ins, dir) { c -> if (c % 20 == 0) status(tr("Rozpakowano plików: ", "Files unpacked: ") + c) }
                }
                ui { extractedDir?.deleteRecursively(); extractedDir = dir; restoreTree = null; restoreSrc = FileSource(dir, this); scanRestore() }
                status(tr("Wczytano ({0} plików).", "Loaded ({0} files).", n))
            } catch (e: Throwable) {
                log("✗ " + tr("Nie udało się wczytać kopii: ", "Could not load the backup: ") + (e.message ?: e.javaClass.simpleName))
                status("")
            } finally { setBusy(false) }
        }.start()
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

        if (rbFolder.isChecked && destTree == null) { pending = { onBackupClick() }; pickTree(null, RC_DEST); return }

        var wa: Pair<String, Source>? = null
        if (o.wa) {
            wa = try { findWhatsApp() } catch (_: Exception) { log(tr("Nie można odczytać folderu WhatsAppa.", "Cannot read WhatsApp folder.")); return }
            if (wa == null) {
                if (Build.VERSION.SDK_INT >= 30) {
                    pending = { onBackupClick() }
                    dialog(
                        tr("Wskaż folder WhatsAppa", "Choose the WhatsApp folder"),
                        tr(
                            "Android nie pozwala czytać folderów innych aplikacji bez Twojej zgody. Na następnym ekranie wejdź w Android → media → com.whatsapp i stuknij „Użyj tego folderu”, potem „Zezwalaj”.",
                            "Android does not let apps read other apps' folders without your consent. On the next screen go to Android → media → com.whatsapp, tap “Use this folder”, then “Allow”."
                        )
                    ) { pickTree(waInitial(), RC_WA_SRC) }
                    return
                }
                log(tr("Nie znaleziono folderu WhatsAppa – pomijam.", "WhatsApp folder not found – skipping."))
            }
        }
        if (rbGoogle.isChecked && googleAccount == null) { chooseGoogleAccount { onBackupClick() }; return }
        val folder = (Build.MODEL ?: "phone").replace(Regex("[^A-Za-z0-9._-]"), "_") + "_" + SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(Date()) + "_" + java.util.UUID.randomUUID().toString().take(8)
        if (rbGoogle.isChecked) {
            val dir = File(workDir(this), "share"); dir.deleteRecursively(); dir.mkdirs()
            val zipFile = File(dir, "PhoneBackupByPaker_$folder.zip")
            val zs = try { ZipSink(zipFile) } catch (e: Exception) { log("✗ " + e.message); return }
            permAsked = false
            tvLog.text = ""
            setBusy(true)
            Thread { try { performBackup(zs, tr("konto Google (plik ZIP)", "Google account (ZIP file)"), o, wa, null) { zs.finish(); shareZip(zipFile) } } finally { zs.abort() } }.start()
            return
        }
        val sink: Sink
        val label: String
        if (rbFolder.isChecked && destTree != null) {
            sink = SubSink(TreeSink(this, destTree!!), "PhoneBackupByPaker_$folder"); label = destTree!!.lastPathSegment + "/PhoneBackupByPaker_$folder"
        } else {
            sink = DownloadSink(this, folder); label = "Download/" + DownloadSink.BASE + "/$folder"
        }
        permAsked = false
        tvLog.text = ""
        setBusy(true)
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

    fun performBackup(sink: Sink, label: String, o: Opts, wa: Pair<String, Source>?, statusFile: File?, finish: (() -> Unit)? = null) {
        setBusy(true)
        val man = JSONObject()
        man.put("app", "Phone Backup by Paker").put("version", packageManager.getPackageInfo(packageName, 0).versionName ?: VERSION)
        man.put("device", (Build.MANUFACTURER ?: "") + " " + (Build.MODEL ?: "")).put("android", Build.VERSION.RELEASE)
        man.put("date", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date()))
        var errors = 0
        fun fail(what: String, e: Throwable) { errors++; log("✗ $what: ${e.javaClass.simpleName} ${e.message ?: ""}") }
        try {
            statusFile?.writeText("""{"state":"running"}""")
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
                if (!has(Manifest.permission.READ_SMS)) { smsHelp(); throw SecurityException("READ_SMS") }
                status(tr("SMS-y…", "SMS…"))
                val n = sink.open("", "sms.xml").use { Backup.sms(this, it) { c -> status("SMS: $c") } }
                man.put("sms", n); log("✓ SMS: $n")
            } catch (e: Throwable) { fail("sms", e) }
            if (o.wa && wa == null) { errors++; log(tr("✗ WhatsApp: brak źródła", "✗ WhatsApp: no source")) }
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
            status((if (errors == 0) tr("Gotowe. ", "Done. ") else tr("Kopia z błędami. ", "Backup with errors. ")) + label)
            log("→ $label")
            if (finish != null) finish()
            else if (statusFile == null) dialog(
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
            ) { pickTree(waInitial(), RC_WA_DST) }
            return
        }
        permAsked = false
        val o = Opts(cbRContacts.isChecked, cbRCalls.isChecked, cbRSms.isChecked, cbRWa.isChecked, false)
        tvLog.text = ""
        setBusy(true)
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
        try {
            statusFile?.writeText("""{"state":"running"}""")
            if (o.calls && src.exists("calls.xml")) try {
                status(tr("Połączenia…", "Calls…"))
                val (a, sk, failed) = src.open("calls.xml")!!.use { Restore.calls(this, it) { c -> status(tr("Połączenia: ", "Calls: ") + c) } }
                if (failed > 0) errors++
                log(tr("Połączenia: dodano {0}, duplikaty {1}, niepotwierdzone {2}", "Calls: added {0}, duplicates {1}, unconfirmed {2}", a, sk, failed))
            } catch (e: Throwable) { fail("calls", e) }
            if (o.sms && src.exists("sms.xml")) try {
                if (!isDefaultSms()) throw SecurityException(tr("to nie jest domyślna aplikacja SMS", "not the default SMS app"))
                status("SMS…")
                val (a, sk, failed) = src.open("sms.xml")!!.use { Restore.sms(this, it) { c -> status("SMS: $c") } }
                smsDone = failed == 0
                if (failed > 0) errors++
                log(tr("SMS: dodano {0}, duplikaty {1}, niepotwierdzone {2}", "SMS: added {0}, duplicates {1}, unconfirmed {2}", a, sk, failed))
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
                var conflicts = 0
                val treeId = DocumentsContract.getTreeDocumentId(tree)
                val pkg = if (treeId.contains("com.whatsapp.w4b")) "com.whatsapp.w4b" else if (treeId.contains("com.whatsapp") && !treeId.contains("com.whatsapp.w4b")) "com.whatsapp" else throw java.io.IOException("Select the WhatsApp app folder")
                for (pkgEntry in src.list("whatsapp")) {
                    if (!pkgEntry.isDir || pkgEntry.name != pkg) continue
                    // kopie sa w whatsapp/<pakiet>/{Databases,Backups,Media}
                    for (d in src.list("whatsapp/${pkgEntry.name}")) {
                        if (!d.isDir || d.name !in listOf("Databases", "Backups", "Media")) continue
                        copyTree(src, "whatsapp/${pkgEntry.name}/${d.name}", sink, d.name, false, { _, _ ->
                            files++; if (files % 20 == 0) status("WhatsApp: $files " + tr("plików", "files"))
                        }, { false }, { path -> ts.src.exists(join(base, path)) }, { conflicts++ })
                    }
                }
                if (conflicts > 0) {
                    errors++
                    log(tr("Pominięto istniejące pliki WhatsApp: {0}. Nie zastąpiono ich.", "Existing WhatsApp files skipped: {0}. They were not overwritten.", conflicts))
                }
                if (files == 0 && conflicts == 0) throw java.io.IOException("No matching WhatsApp files")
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
        val request = i ?: return
        val mode = request.getStringExtra("auto") ?: return
        if (mode !in listOf("backup", "restore") || busy) return
        val allowed = AdbActivity.consume(request.getStringExtra("adbTicket"), mode)
        request.removeExtra("auto"); request.removeExtra("adbTicket")
        val run = { if (mode == "backup") autoBackup() else autoRestore() }
        if (allowed) run()
        else AlertDialog.Builder(this)
            .setTitle(tr("Żądanie z innej aplikacji", "Request from another app"))
            .setMessage(if (mode == "backup") tr("Rozpocząć eksport prywatnych danych do folderu ADB?", "Export private data to the ADB folder?") else tr("Rozpocząć przywracanie danych z folderu ADB?", "Restore data from the ADB folder?"))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ -> if (!busy) run() }.show()
    }

    private fun autoDir() = getExternalFilesDir(null) ?: filesDir

    private fun autoBackup() {
        if (busy) return
        val perms = listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_SMS)
        if (!ensurePerms(perms) { autoBackup() }) return
        val dir = File(autoDir(), "export")
        dir.deleteRecursively(); dir.mkdirs()
        permAsked = false
        setBusy(true)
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
        setBusy(true)
        Thread { performRestore(FileSource(dir), Opts(false, true, wantSms && isDefaultSms(), false, false), File(autoDir(), "status.json")) }.start()
    }
}
