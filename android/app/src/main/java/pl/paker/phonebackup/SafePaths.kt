package pl.paker.phonebackup

import java.io.File
import java.io.IOException

/** Backup paths are relative to the selected root, never filesystem commands. */
fun safeSegment(name: String): Boolean =
    name.isNotEmpty() && name.length <= 255 && name != "." && name != ".." &&
        name.none { it == '/' || it == '\\' || it == ':' || it.isISOControl() }

fun safeRelative(path: String, allowEmpty: Boolean = false): Boolean =
    (path.isEmpty() && allowEmpty) || (path.length <= 4096 && path.split('/').size <= 64 && path.split('/').all(::safeSegment))

fun scopedFile(root: File, path: String, allowEmpty: Boolean = false): File {
    if (!safeRelative(path, allowEmpty)) throw IOException("Invalid backup path")
    val base = root.canonicalFile
    val target = File(base, path).canonicalFile
    if (target != base && !target.path.startsWith(base.path + File.separator)) throw IOException("Backup path outside root")
    if (target == base && !allowEmpty) throw IOException("Invalid backup path")
    return target
}
