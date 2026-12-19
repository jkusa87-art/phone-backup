package pl.paker.phonebackup

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import java.util.UUID

/** Entry point protected by the Android DUMP permission; ordinary apps cannot invoke it. */
class AdbActivity : Activity() {
    companion object {
        private var token: String? = null
        private var operation: String? = null
        @Synchronized fun issue(mode: String): String = UUID.randomUUID().toString().also { token = it; operation = mode }
        @Synchronized fun consume(key: String?, mode: String): Boolean {
            if (key == null || token != key || operation != mode) return false
            token = null
            operation = null
            return true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra("auto")
        if (mode == "backup" || mode == "restore") {
            startActivity(Intent(this, MainActivity::class.java).putExtra("auto", mode)
                .putExtra("adbTicket", issue(mode)))
        }
        finish()
    }
}
