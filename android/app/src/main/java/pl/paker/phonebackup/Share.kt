package pl.paker.phonebackup

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

const val SHARE_AUTHORITY = "pl.paker.phonebackup.files"

/** Folder roboczy aplikacji na zewnetrznym nosniku (bez uprawnien): tu powstaje ZIP do wyslania na Dysk i rozpakowana kopia. */
fun workDir(ctx: Context): File = ctx.getExternalFilesDir(null) ?: ctx.filesDir

/** Adres content:// pliku z folderu roboczego - system (Dysk Google, Kontakty) moze go przeczytac bez uprawnien do pamieci. */
fun shareUri(ctx: Context, f: File): Uri? {
    val base = workDir(ctx).canonicalFile
    val file = f.canonicalFile
    if (!file.path.startsWith(base.path + File.separator)) return null
    val rel = file.path.substring(base.path.length + 1).split(File.separatorChar)
    val b = Uri.Builder().scheme("content").authority(SHARE_AUTHORITY)
    for (seg in rel) b.appendPath(seg)
    return b.build()
}

/** Wydaje tylko pliki z folderu roboczego aplikacji, tylko do odczytu. */
class FileShareProvider : ContentProvider() {
    private fun resolve(uri: Uri): File? {
        val ctx = context ?: return null
        val base = workDir(ctx).canonicalFile
        val f = File(base, uri.pathSegments.joinToString(File.separator)).canonicalFile
        return if (f.path.startsWith(base.path + File.separator) && f.isFile) f else null
    }

    override fun onCreate() = true
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val f = resolve(uri) ?: throw java.io.FileNotFoundException(uri.toString())
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val f = resolve(uri) ?: return null
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val row = cols.map {
            when (it) {
                OpenableColumns.DISPLAY_NAME -> f.name
                OpenableColumns.SIZE -> f.length()
                else -> null
            }
        }
        return MatrixCursor(cols).apply { addRow(row) }
    }

    override fun getType(uri: Uri): String = resolve(uri)?.let { mimeFor(it.name) } ?: "application/octet-stream"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}

/** Zapisuje cala kopie jako jeden plik ZIP (pliki kolejno, bez kopii posredniej na dysku). */
class ZipSink(file: File) : Sink {
    private val zip = ZipOutputStream(FileOutputStream(file).buffered(256 * 1024)).apply { setLevel(Deflater.BEST_SPEED) }

    override fun open(dir: String, name: String, overwrite: Boolean): OutputStream {
        if (!safeRelative(dir, true) || !safeSegment(name)) throw IOException("Invalid archive path")
        zip.putNextEntry(ZipEntry(join(dir, name)))
        return object : FilterOutputStream(zip) {
            private var closed = false
            override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len) }
            override fun close() { if (!closed) { closed = true; zip.closeEntry() } }
        }
    }

    fun finish() { zip.close() }
    fun abort() { try { zip.close() } catch (_: Exception) { } }
}

/** Extract only into a new empty directory, with bounded bytes and entry count. */
fun unzipTo(input: java.io.InputStream, dest: File, onFile: (Int) -> Unit = {}): Int {
    if (dest.exists() && (!dest.isDirectory || dest.list()?.isNotEmpty() != false)) throw IOException("Extraction directory must be empty")
    if (!dest.exists() && !dest.mkdirs()) throw IOException("Cannot create extraction directory")
    val base = dest.canonicalFile
    val seen = HashSet<String>()
    var n = 0
    var entries = 0
    var total = 0L
    val maxTotal = 64L * 1024 * 1024 * 1024
    val maxFile = 16L * 1024 * 1024 * 1024
    val available = (base.usableSpace - 100L * 1024 * 1024).coerceAtLeast(0)
    try {
        ZipInputStream(input.buffered(256 * 1024)).use { z ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val e = z.nextEntry ?: break
                if (++entries > 100_000) throw IOException("Too many archive entries")
                val name = if (e.isDirectory) e.name.removeSuffix("/") else e.name
                if (!safeRelative(name) || !seen.add(name)) throw IOException("Invalid or duplicate archive path")
                val out = scopedFile(base, name)
                if (e.isDirectory) {
                    if (!out.isDirectory && !out.mkdirs()) throw IOException("Cannot create archive directory")
                    continue
                }
                if (out.exists() || e.size > maxFile) throw IOException("Invalid or oversized archive entry")
                if (!out.parentFile!!.isDirectory && !out.parentFile!!.mkdirs()) throw IOException("Cannot create archive directory")
                var bytes = 0L
                FileOutputStream(out).use { file ->
                    while (true) {
                        val count = z.read(buf)
                        if (count < 0) break
                        bytes += count
                        total += count
                        if (bytes > maxFile || total > maxTotal || total > available) throw IOException("Archive exceeds extraction limit or free space")
                        file.write(buf, 0, count)
                    }
                }
                z.closeEntry()
                n++; onFile(n)
            }
        }
        if (n == 0) throw IOException("Archive contains no files")
        return n
    } catch (e: Exception) {
        // Only this operation's initially empty destination can be cleaned.
        base.deleteRecursively()
        throw e
    }
}
