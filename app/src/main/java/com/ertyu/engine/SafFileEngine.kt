package com.ertyu.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.ertyu.model.FileItem
import com.ertyu.model.TransferProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * SAF (Storage Access Framework) 文件引擎：通过 DocumentsContract 访问 content:// 目录树。
 * 用于 Termux Home 等 scoped storage 下普通 File API 无法直接访问的目录。
 * 仅依赖 Android framework，不需要额外库。
 */
class SafFileEngine(private val context: Context) : FileEngine {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    private fun childrenUri(dir: Uri): Uri =
        DocumentsContract.buildChildDocumentsUriUsingTree(dir, DocumentsContract.getDocumentId(dir))

    private fun parentUri(doc: Uri): Uri? {
        val id = DocumentsContract.getDocumentId(doc)
        // documentId 形如 "primary:Android/data/com.termux/files/home"
        val sep = id.indexOf(':')
        val pathPart = if (sep >= 0) id.substring(sep + 1) else id
        val slash = pathPart.lastIndexOf('/')
        if (slash <= 0) return null // 已是树根，没有上级
        val parentId = if (sep >= 0) id.substring(0, sep + 1) + pathPart.substring(0, slash)
                       else pathPart.substring(0, slash)
        return DocumentsContract.buildDocumentUriUsingTree(doc, parentId)
    }

    override suspend fun list(uri: Uri): List<FileItem> = withContext(Dispatchers.IO) {
        if (uri.scheme != "content") return@withContext emptyList()
        val result = ArrayList<FileItem>()
        val children = childrenUri(uri)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )
        context.contentResolver.query(children, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val mime = c.getString(2)
                val size = c.getLong(3)
                val modified = c.getLong(4)
                val flags = c.getInt(5)
                val docUri = DocumentsContract.buildDocumentUriUsingTree(uri, id)
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR ||
                    (flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0
                result.add(
                    FileItem(
                        name = name,
                        uri = docUri,
                        uriString = docUri.toString(),
                        isDirectory = isDir,
                        path = docUri.toString(),
                        size = if (isDir) 0L else size,
                        lastModified = modified,
                        mimeType = mime,
                        sizeText = if (isDir) "" else ItemSizeEngine.format(size),
                        lastModifiedText = if (modified > 0) dateFormat.format(Date(modified)) else "未知"
                    )
                )
            }
        }
        result.sortWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
        result
    }

    override fun getParent(uri: Uri): Uri? = try {
        if (uri.scheme == "content") parentUri(uri) else null
    } catch (_: Exception) {
        null
    }

    override fun getDisplayName(uri: Uri): String = runCatching {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: DocumentsContract.getDocumentId(uri).substringAfterLast('/')

    override suspend fun delete(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.isSuccess
    }

    override suspend fun createDirectory(parent: Uri, name: String): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            DocumentsContract.createDocument(
                context.contentResolver, parent,
                DocumentsContract.Document.MIME_TYPE_DIR, name
            )
        }.getOrNull()
    }

    override suspend fun rename(uri: Uri, newName: String): Uri? = withContext(Dispatchers.IO) {
        runCatching { DocumentsContract.renameDocument(context.contentResolver, uri, newName) }.getOrNull()
    }

    override suspend fun copy(source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit): Boolean =
        copyOrMove(source, targetDir, false, onProgress)

    override suspend fun move(source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit): Boolean =
        copyOrMove(source, targetDir, true, onProgress)

    private suspend fun copyOrMove(
        source: Uri, targetDir: Uri, isMove: Boolean, onProgress: (TransferProgress) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val name = getDisplayName(source)
            val mime = context.contentResolver.getType(source)
                ?: DocumentsContract.Document.MIME_TYPE_DIR
            val dest = DocumentsContract.createDocument(context.contentResolver, targetDir, mime, name)
                ?: return@runCatching false
            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                list(source).forEach { child ->
                    copyOrMove(child.uri, dest, isMove, onProgress)
                }
                if (isMove) delete(source)
            } else {
                context.contentResolver.openInputStream(source)?.use { input ->
                    context.contentResolver.openOutputStream(dest)?.use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            onProgress(TransferProgress(copied = n.toLong(), total = 0L, currentFileName = name, speed = 0L))
                        }
                    }
                } ?: return@runCatching false
                if (isMove) delete(source)
            }
            true
        }.getOrDefault(false)
    }

    override suspend fun readText(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
    }

    override suspend fun writeText(uri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(content.toByteArray(Charsets.UTF_8))
            } != null
        }.getOrDefault(false)
    }
}
