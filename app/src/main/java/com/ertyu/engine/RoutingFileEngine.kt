package com.ertyu.engine

import android.content.Context
import android.net.Uri
import com.ertyu.model.FileItem
import com.ertyu.model.TransferProgress

/**
 * 路由引擎：content:// URI 走 SAF 引擎（Termux Home 等），
 * 其余走原 FileEngine（Direct/Shizuku/Root）。只改 MainViewModel.engine 一行即可接入。
 */
class RoutingFileEngine(
    private val context: Context,
    private val base: FileEngine
) : FileEngine {
    private val saf = SafFileEngine(context)
    private val remote = RemoteFileEngine(context)

    private fun route(uri: Uri): FileEngine = if (uri.scheme == "content") saf else base
    private fun routeOrBase(uri: Uri?): FileEngine =
        if (uri?.scheme == "content") saf else base

    private fun isRemote(uri: Uri?): Boolean = uri?.scheme == RemoteFileEngine.SCHEME

    override suspend fun list(uri: Uri): List<FileItem> = when {
        uri.scheme == "content" -> saf.list(uri)
        isRemote(uri) -> remote.list(uri)
        else -> base.list(uri)
    }
    override suspend fun delete(uri: Uri): Boolean = when {
        uri.scheme == "content" -> saf.delete(uri)
        isRemote(uri) -> remote.delete(uri)
        else -> base.delete(uri)
    }
    override suspend fun createDirectory(parent: Uri, name: String): Uri? = when {
        parent.scheme == "content" -> saf.createDirectory(parent, name)
        isRemote(parent) -> remote.createDirectory(parent, name)
        else -> base.createDirectory(parent, name)
    }
    override suspend fun rename(uri: Uri, newName: String): Uri? = when {
        uri.scheme == "content" -> saf.rename(uri, newName)
        isRemote(uri) -> remote.rename(uri, newName)
        else -> base.rename(uri, newName)
    }
    override suspend fun copy(source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit): Boolean =
        if (source.scheme == "content" || targetDir.scheme == "content") saf.copy(source, targetDir, onProgress)
        else if (isRemote(source) || isRemote(targetDir)) remote.copy(source, targetDir, onProgress)
        else base.copy(source, targetDir, onProgress)
    override suspend fun move(source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit): Boolean =
        if (source.scheme == "content" || targetDir.scheme == "content") saf.move(source, targetDir, onProgress)
        else if (isRemote(source) || isRemote(targetDir)) remote.move(source, targetDir, onProgress)
        else base.move(source, targetDir, onProgress)
    override fun getParent(uri: Uri): Uri? = when {
        uri.scheme == "content" -> saf.getParent(uri)
        isRemote(uri) -> remote.getParent(uri)
        else -> base.getParent(uri)
    }
    override fun getDisplayName(uri: Uri): String = when {
        uri.scheme == "content" -> saf.getDisplayName(uri)
        isRemote(uri) -> remote.getDisplayName(uri)
        else -> base.getDisplayName(uri)
    }
    override suspend fun readText(uri: Uri): String? = when {
        uri.scheme == "content" -> saf.readText(uri)
        isRemote(uri) -> remote.readText(uri)
        else -> base.readText(uri)
    }
    override suspend fun writeText(uri: Uri, content: String): Boolean = when {
        uri.scheme == "content" -> saf.writeText(uri, content)
        isRemote(uri) -> remote.writeText(uri, content)
        else -> base.writeText(uri, content)
    }
}
