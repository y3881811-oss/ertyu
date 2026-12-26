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

    private fun route(uri: Uri): FileEngine = if (uri.scheme == "content") saf else base
    private fun routeOrBase(uri: Uri?): FileEngine =
        if (uri?.scheme == "content") saf else base

    override suspend fun list(uri: Uri): List<FileItem> = route(uri).list(uri)
    override suspend fun delete(uri: Uri): Boolean = route(uri).delete(uri)
    override suspend fun createDirectory(parent: Uri, name: String): Uri? = route(parent).createDirectory(parent, name)
    override suspend fun rename(uri: Uri, newName: String): Uri? = route(uri).rename(uri, newName)
    override suspend fun copy(source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit): Boolean =
        if (source.scheme == "content" || targetDir.scheme == "content") saf.copy(source, targetDir, onProgress)
        else base.copy(source, targetDir, onProgress)
    override suspend fun move(source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit): Boolean =
        if (source.scheme == "content" || targetDir.scheme == "content") saf.move(source, targetDir, onProgress)
        else base.move(source, targetDir, onProgress)
    override fun getParent(uri: Uri): Uri? = routeOrBase(uri).getParent(uri)
    override fun getDisplayName(uri: Uri): String = routeOrBase(uri).getDisplayName(uri)
    override suspend fun readText(uri: Uri): String? = route(uri).readText(uri)
    override suspend fun writeText(uri: Uri, content: String): Boolean = route(uri).writeText(uri, content)
}
