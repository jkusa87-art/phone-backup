package pl.paker.phonebackup

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

data class Entry(val name: String, val isDir: Boolean, val size: Long)

/** Tam, gdzie zapisujemy kopie. Sciezki wzgledne, rozdzielane '/'. */
interface Sink {
    fun open(dir: String, name: String, overwrite: Boolean = false): OutputStream
}

/** Stad czytamy (kopia do przywrocenia albo folder WhatsAppa). */
interface Source {
    fun list(dir: String): List<Entry>
    fun open(path: String): InputStream?
    fun uri(path: String): Uri?
    fun exists(path: String): Boolean
}

fun mimeFor(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
}

fun join(a: String, b: String) = if (a.isEmpty()) b else "$a/$b"

class FileSource(private val root: File, private val ctx: Context? = null) : Source {
    override fun list(dir: String): List<Entry> =
        scopedFile(root, dir, true).listFiles()?.map { Entry(it.name, it.isDirectory, if (it.isFile) it.length() else 0L) } ?: emptyList()

    override fun open(path: String): InputStream? = scopedFile(root, path).takeIf { it.isFile }?.let { FileInputStream(it) }
    override fun uri(path: String): Uri? = scopedFile(root, path).takeIf { it.exists() }?.let { f -> ctx?.let { shareUri(it, f) } ?: Uri.fromFile(f) }
    override fun exists(path: String) = scopedFile(root, path, true).exists()
}

class FileSink(private val root: File) : Sink {
    override fun open(dir: String, name: String, overwrite: Boolean): OutputStream {
        if (!safeSegment(name)) throw IOException("Invalid backup filename")
        val d = scopedFile(root, dir, true)
        d.mkdirs()
        val file = scopedFile(root, join(dir, name))
        if (file.exists() && !overwrite) throw IOException("Backup file already exists")
        return FileOutputStream(file)
    }
}

/** Zapis do publicznego folderu Pobrane/Paker/Kopia telefonu/<folder> - latwo pobrac kablem (ADB) albo z menedzera plikow. */
class DownloadSink(private val ctx: Context, private val folder: String) : Sink {
    companion object { val BASE = "Paker/" + if (android.content.res.Resources.getSystem().configuration.locales[0].language == "pl") "Kopia telefonu" else "Phone Backup" }
    private val cr = ctx.contentResolver

    override fun open(dir: String, name: String, overwrite: Boolean): OutputStream {
        if (!safeRelative(dir, true) || !safeSegment(name) || !safeSegment(folder)) throw IOException("Invalid backup path")
        val rel = "$BASE/$folder" + if (dir.isEmpty()) "" else "/$dir"
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeFor(name))
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + rel)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: throw IOException("MediaStore insert failed")
            val os = try { cr.openOutputStream(uri) ?: throw IOException("openOutputStream failed") } catch (e: Exception) { cr.delete(uri, null, null); throw e }
            return object : FilterOutputStream(os) {
                private var closed = false
                override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len) }
                override fun close() {
                    if (closed) return
                    closed = true
                    super.close()
                    cr.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                }
            }
        }
        @Suppress("DEPRECATION")
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val d = File(base, rel)
        d.mkdirs()
        return FileOutputStream(File(d, name))
    }
}

/** Czytanie z drzewa SAF (folder wybrany przez uzytkownika). */
class TreeSource(val ctx: Context, val tree: Uri, val baseDocId: String = DocumentsContract.getTreeDocumentId(tree)) : Source {
    private val cr = ctx.contentResolver
    private val cache = HashMap<String, String>()

    fun cacheInsert(path: String, id: String) { cache[path] = id }
    fun cacheRemove(path: String) { cache.remove(path) }

    data class Child(val id: String, val name: String, val dir: Boolean, val size: Long)

    fun children(docId: String): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val res = ArrayList<Child>()
        try {
            cr.query(
                uri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                ), null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    res.add(
                        Child(
                            c.getString(0), c.getString(1) ?: "",
                            c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR,
                            if (c.isNull(3)) 0L else c.getLong(3)
                        )
                    )
                }
            } ?: throw IOException("Provider returned no cursor")
        } catch (e: Exception) {
            throw IOException("Cannot read selected folder", e)
        }
        if (res.any { !safeSegment(it.name) } || res.map { it.name }.toSet().size != res.size) throw IOException("Invalid or ambiguous document names")
        return res
    }

    fun docId(path: String): String? {
        if (!safeRelative(path, true)) throw IOException("Invalid document path")
        if (path.isEmpty()) return baseDocId
        cache[path]?.let { return it }
        val parent = path.substringBeforeLast('/', "")
        val pid = docId(parent) ?: return null
        for (ch in children(pid)) cache[join(parent, ch.name)] = ch.id
        return cache[path]
    }

    override fun list(dir: String): List<Entry> {
        val id = docId(dir) ?: return emptyList()
        val kids = children(id)
        for (ch in kids) cache[join(dir, ch.name)] = ch.id
        return kids.map { Entry(it.name, it.dir, it.size) }
    }

    override fun uri(path: String): Uri? = docId(path)?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it) }
    override fun open(path: String): InputStream? = uri(path)?.let { cr.openInputStream(it) }
    override fun exists(path: String) = docId(path) != null
}

/** Zapis do drzewa SAF (np. WhatsApp przy przywracaniu albo folder wybrany na kopie). */
class TreeSink(ctx: Context, tree: Uri, baseDocId: String = DocumentsContract.getTreeDocumentId(tree)) : Sink {
    val src = TreeSource(ctx, tree, baseDocId)
    private val cr = ctx.contentResolver
    private val tree = tree

    private fun ensureDir(dir: String): String {
        if (dir.isEmpty()) return src.baseDocId
        src.docId(dir)?.let { return it }
        val parent = dir.substringBeforeLast('/', "")
        val pid = ensureDir(parent)
        val created = DocumentsContract.createDocument(
            cr, DocumentsContract.buildDocumentUriUsingTree(tree, pid),
            DocumentsContract.Document.MIME_TYPE_DIR, dir.substringAfterLast('/')
        ) ?: throw IOException("createDocument(dir) failed: $dir")
        val id = DocumentsContract.getDocumentId(created)
        src.cacheInsert(dir, id)
        return id
    }

    override fun open(dir: String, name: String, overwrite: Boolean): OutputStream {
        if (!safeRelative(dir, true) || !safeSegment(name)) throw IOException("Invalid document path")
        val pid = ensureDir(dir)
        val path = join(dir, name)
        if (src.exists(path)) throw IOException("Destination document already exists")
        val created = DocumentsContract.createDocument(
            cr, DocumentsContract.buildDocumentUriUsingTree(tree, pid), mimeFor(name), name
        ) ?: throw IOException("createDocument failed: $path")
        src.cacheInsert(path, DocumentsContract.getDocumentId(created))
        return cr.openOutputStream(created, "w") ?: throw IOException("openOutputStream failed")
    }
}

fun copyTree(
    src: Source, srcDir: String, sink: Sink, dstDir: String,
    overwrite: Boolean, onFile: (path: String, bytes: Long) -> Unit, cancelled: () -> Boolean,
    skipExisting: ((String) -> Boolean)? = null, onSkip: () -> Unit = {}
) {
    for (e in src.list(srcDir)) {
        if (cancelled()) throw IOException("Copy cancelled")
        if (!safeSegment(e.name) || !safeRelative(srcDir, true) || !safeRelative(dstDir, true)) throw IOException("Invalid backup path")
        val sp = join(srcDir, e.name)
        if (e.isDir) {
            copyTree(src, sp, sink, join(dstDir, e.name), overwrite, onFile, cancelled, skipExisting, onSkip)
        } else {
            if (skipExisting?.invoke(join(dstDir, e.name)) == true) { onSkip(); continue }
            val ins = src.open(sp) ?: throw IOException("Cannot open source file")
            val bytes = ins.use { i ->
                sink.open(dstDir, e.name, overwrite).use { o -> i.copyTo(o, 256 * 1024) }
            }
            if (e.size > 0 && bytes != e.size) throw IOException("Source file changed during copy")
            onFile(sp, bytes)
        }
    }
}

class SubSource(private val s: Source, private val prefix: String) : Source {
    override fun list(dir: String) = s.list(join(prefix, dir).trim('/'))
    override fun open(path: String) = s.open(join(prefix, path))
    override fun uri(path: String) = s.uri(join(prefix, path))
    override fun exists(path: String) = s.exists(join(prefix, path).trim('/'))
}

class SubSink(private val s: Sink, private val prefix: String) : Sink {
    override fun open(dir: String, name: String, overwrite: Boolean) = s.open(join(prefix, dir).trim('/'), name, overwrite)
}
