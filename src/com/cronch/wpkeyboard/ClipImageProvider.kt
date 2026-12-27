package com.cronch.wpkeyboard

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.provider.OpenableColumns
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Serves clipboard-history image copies from app-private storage so they
 * can be pasted into other apps via commitContent with a URI grant.
 * Not exported; access only through per-URI grants we hand out.
 */
class ClipImageProvider : ContentProvider() {

    companion object {
        val AUTHORITY: String get() = Edition.PACKAGE + ".clipimages"
        fun uriFor(fileName: String): Uri =
            Uri.parse("content://$AUTHORITY/$fileName")
    }

    private fun fileFor(uri: Uri): File {
        val name = uri.lastPathSegment ?: throw FileNotFoundException("no name")
        // Only plain file names from our own folder. No traversal.
        if (name.contains("/") || name.contains("..")) {
            throw FileNotFoundException("bad name")
        }
        val dir = File(context!!.filesDir, "clip_images")
        return File(dir, name)
    }

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val file = fileFor(uri)
        if (!file.exists()) throw FileNotFoundException(uri.toString())
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String {
        val name = uri.lastPathSegment?.lowercase() ?: return "image/*"
        return when {
            name.endsWith(".png") -> "image/png"
            name.endsWith(".gif") -> "image/gif"
            name.endsWith(".webp") -> "image/webp"
            name.endsWith(".heic") -> "image/heic"
            name.endsWith(".heif") -> "image/heif"
            name.endsWith(".avif") -> "image/avif"
            name.endsWith(".bmp") -> "image/bmp"
            else -> "image/jpeg"
        }
    }

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?
    ): Cursor? {
        // Receivers commonly query openable metadata before accepting an
        // image. Report only metadata about the explicitly granted file;
        // never expose the private storage path or enumerate history.
        val file = fileFor(uri)
        if (!file.isFile) return null
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val row = cols.map { column ->
            when (column) {
                OpenableColumns.DISPLAY_NAME -> file.name
                OpenableColumns.SIZE -> file.length()
                "mime_type" -> getType(uri)
                else -> null
            }
        }
        return MatrixCursor(cols).apply { addRow(row) }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri, values: ContentValues?, selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
