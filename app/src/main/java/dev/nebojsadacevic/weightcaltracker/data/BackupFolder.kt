package dev.nebojsadacevic.weightcaltracker.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import java.io.IOException

/** The folder cannot be reached: it was deleted, or the app may no longer write to it. */
class FolderGone(cause: Throwable? = null) : IOException(cause)

/** The folders the user picks for the daily backup. */
interface BackupFolders {
    /** Keeps the app's access to [folder] after the phone restarts, and gives its name. */
    fun keep(folder: String): String

    /** Gives up the access that [keep] kept. */
    fun release(folder: String)

    /** @throws FolderGone if the folder cannot be reached. */
    fun open(folder: String): BackupFolder
}

/** One picked folder. Each call throws [FolderGone] if it cannot be reached any more. */
interface BackupFolder {
    /** The names of the files in it. */
    fun names(): List<String>

    /** Saves [bytes] under [name], in place of a file already called that. */
    fun write(name: String, bytes: ByteArray)

    fun delete(name: String)
}

/** Folders picked with the system's folder picker, reached through its document provider. */
class DocumentTreeFolders(context: Context) : BackupFolders {
    private val resolver = context.applicationContext.contentResolver

    override fun keep(folder: String): String {
        val tree = folder.toUri()
        resolver.takePersistableUriPermission(tree, ACCESS)
        return DocumentTreeFolder(resolver, tree).name()
    }

    override fun release(folder: String) {
        try {
            resolver.releasePersistableUriPermission(folder.toUri(), ACCESS)
        } catch (_: SecurityException) {
            // Already given up, as after the folder was deleted.
        }
    }

    override fun open(folder: String): BackupFolder {
        val tree = folder.toUri()
        val allowed = resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission }
        if (!allowed) throw FolderGone()
        return DocumentTreeFolder(resolver, tree)
    }

    private companion object {
        const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}

private class DocumentTreeFolder(private val resolver: ContentResolver, private val tree: Uri) : BackupFolder {
    private val folder: Uri = reach { DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)) }

    fun name(): String = reach {
        resolver.query(folder, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: throw FolderGone()
    }

    /** The files in the folder by name, with their document ids. */
    private fun files(): Map<String, String> = reach {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(folder))
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE)
        val cursor = resolver.query(children, columns, null, null, null) ?: throw FolderGone()
        cursor.use {
            buildMap {
                while (it.moveToNext()) {
                    if (it.getString(2) != Document.MIME_TYPE_DIR) put(it.getString(0), it.getString(1))
                }
            }
        }
    }

    private fun file(id: String): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)

    override fun names(): List<String> = files().keys.toList()

    override fun write(name: String, bytes: ByteArray) {
        val existing = files()[name]?.let(::file)
        val target = existing ?: reach { DocumentsContract.createDocument(resolver, folder, ZIP, name) }
            ?: throw IOException("not created")
        try {
            // "wt" empties a file that is being written over.
            val stream = resolver.openOutputStream(target, "wt") ?: throw IOException("not opened")
            stream.use { it.write(bytes) }
        } catch (e: IOException) {
            // A file cut off part way is no backup.
            runCatching { DocumentsContract.deleteDocument(resolver, target) }
            throw e
        }
    }

    override fun delete(name: String) {
        val id = files()[name] ?: return
        reach { DocumentsContract.deleteDocument(resolver, file(id)) }
    }

    /** Runs [action], counting the ways a document provider says a folder is gone as [FolderGone]. */
    private inline fun <T> reach(action: () -> T): T = try {
        action()
    } catch (e: SecurityException) {
        throw FolderGone(e)
    } catch (e: IllegalArgumentException) {
        throw FolderGone(e)
    } catch (e: java.io.FileNotFoundException) {
        throw FolderGone(e)
    }

    private companion object {
        const val ZIP = "application/zip"
    }
}
