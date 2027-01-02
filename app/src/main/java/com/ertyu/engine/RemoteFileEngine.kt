package com.ertyu.engine

import android.content.Context
import android.net.Uri
import com.ertyu.model.FileItem
import com.ertyu.model.SmbConfig
import com.ertyu.model.TransferProgress
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import java.util.EnumSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把「网络位置」（SMB / SFTP / FTP / WebDAV）作为虚拟文件系统接入主文件面板。
 *
 * URI 形式：remote://<endpointId>/<远程路径>
 * 端点配置在 RemoteEndpointStore 里，密码只存在内存里。
 */
class RemoteFileEngine(private val context: Context) : FileEngine {

    companion object {
        const val SCHEME = "remote"
        fun isRemote(uri: Uri?): Boolean = uri?.scheme == SCHEME

        fun uriOf(endpointId: String, path: String): Uri {
            val p = if (path.startsWith("/")) path else "/$path"
            return Uri.parse("$SCHEME://$endpointId$p")
        }
    }

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    private val sftpLock = Mutex()

    private fun endpointOrNull(uri: Uri): RemoteEndpoint? =
        RemoteEndpointStore.byId(uri.host ?: "")

    private fun pathOf(uri: Uri): String {
        val raw = uri.path ?: "/"
        return if (raw.isBlank()) "/" else if (raw.startsWith("/")) raw else "/$raw"
    }

    private fun nameOf(path: String): String {
        val trimmed = path.trimEnd('/')
        return if (trimmed.isEmpty()) "/" else trimmed.substringAfterLast('/').ifBlank { "/" }
    }

    private fun parentPath(path: String): String {
        val trimmed = path.trimEnd('/')
        if (trimmed.isEmpty() || trimmed == "/") return ""
        val idx = trimmed.lastIndexOf('/')
        return if (idx <= 0) "/" else trimmed.substring(0, idx)
    }

    private fun childPath(parent: String, name: String): String =
        if (parent == "/") "/$name" else "${parent.trimEnd('/')}/$name"

    private fun itemOf(
        id: String, name: String, isDir: Boolean, size: Long, modified: Long, path: String
    ): FileItem {
        val uri = uriOf(id, path)
        return FileItem(
            name = name,
            uriString = uri.toString(),
            uri = uri,
            isDirectory = isDir,
            path = path,
            size = if (isDir) 0L else size,
            lastModified = modified,
            sizeText = if (isDir) "" else ItemSizeEngine.format(size),
            lastModifiedText = if (modified > 0) dateFormat.format(Date(modified)) else "未知",
            typeText = if (isDir) "文件夹" else "文件",
            childCount = -1
        )
    }

    // ==================== 各协议小工具 ====================

    private fun smbConfig(ep: RemoteEndpoint): SmbConfig = SmbConfig(
        host = ep.host,
        shareName = ep.share,
        username = ep.user,
        password = RemoteEndpointStore.passwordOf(ep.id)
    )

    private fun smbPathUri(ep: RemoteEndpoint, path: String): Uri =
        Uri.parse("smb://${ep.host}/${ep.share}$path")

    private suspend fun sftpSession(ep: RemoteEndpoint): SftpSession? = sftpLock.withLock {
        val cached = RemoteEndpointStore.sftpSession(ep.id)
        if (cached != null) return@withLock cached
        val port = if (ep.port > 0) ep.port else 22
        val keyPath = ep.keyPath.trim().ifEmpty { null }
        val result = SftpEngine.connect(
            ep.host, port, ep.user,
            RemoteEndpointStore.passwordOf(ep.id),
            keyPath,
            RemoteEndpointStore.passphraseOf(ep.id).ifEmpty { null }
        )
        result.onSuccess { RemoteEndpointStore.putSftpSession(ep.id, it) }.getOrNull()
    }

    private suspend fun ensureFtp(ep: RemoteEndpoint): Boolean {
        if (RemoteEndpointStore.activeFtpId() == ep.id && FtpClientEngine.isConnected()) return true
        FtpClientEngine.disconnect()
        val port = if (ep.port > 0) ep.port else 21
        val r = FtpClientEngine.connect(ep.host, port, ep.user, RemoteEndpointStore.passwordOf(ep.id))
        if (r.isSuccess) {
            RemoteEndpointStore.setActiveFtpId(ep.id)
            return true
        }
        return false
    }

    private fun webDavBase(ep: RemoteEndpoint): String = WebDavClient.normalizeBase(ep.host)

    /** 直接连 SMB 共享执行操作（用于文件流读写） */
    private suspend fun <T> withSmbShare(ep: RemoteEndpoint, block: (DiskShare) -> T): T? =
        withContext(Dispatchers.IO) {
            try {
                val client = SMBClient()
                client.connect(ep.host).use { connection ->
                    val ac = AuthenticationContext(
                        ep.user,
                        RemoteEndpointStore.passwordOf(ep.id).toCharArray(),
                        null
                    )
                    val session = connection.authenticate(ac)
                    val share = session.connectShare(ep.share) as? DiskShare
                    share?.use { block(it) }
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun smbRead(share: DiskShare, path: String): java.io.InputStream? =
        try {
            share.openFile(
                path.trimStart('/'),
                EnumSet.of(AccessMask.GENERIC_READ), null,
                SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null
            ).inputStream
        } catch (_: Exception) {
            null
        }

    private fun smbWrite(share: DiskShare, path: String, write: (java.io.OutputStream) -> Unit): Boolean =
        try {
            share.openFile(
                path.trimStart('/'),
                EnumSet.of(AccessMask.GENERIC_WRITE), null,
                SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OVERWRITE_IF, null
            ).use { file -> file.outputStream.use(write) }
            true
        } catch (_: Exception) {
            false
        }

    /** 测试网络位置是否连通（用于打开前验证） */
    suspend fun testEndpoint(ep: RemoteEndpoint): Boolean = withContext(Dispatchers.IO) {
        try {
            when (ep.protocol) {
                RemoteEndpoint.RemoteProtocol.SMB ->
                    SmbFileEngine(smbConfig(ep)).testConnection()
                RemoteEndpoint.RemoteProtocol.SFTP ->
                    sftpSession(ep) != null
                RemoteEndpoint.RemoteProtocol.FTP ->
                    ensureFtp(ep)
                RemoteEndpoint.RemoteProtocol.WEBDAV ->
                    WebDavClient.list(
                        webDavBase(ep), "/", ep.user, RemoteEndpointStore.passwordOf(ep.id)
                    ).isSuccess
            }
        } catch (_: Exception) {
            false
        }
    }

    // ==================== FileEngine ====================

    override suspend fun list(uri: Uri): List<FileItem> = withContext(Dispatchers.IO) {
        val ep = endpointOrNull(uri) ?: return@withContext emptyList()
        val path = pathOf(uri)
        val result = ArrayList<FileItem>()
        when (ep.protocol) {
            RemoteEndpoint.RemoteProtocol.SMB -> {
                val smb = SmbFileEngine(smbConfig(ep))
                smb.list(smbPathUri(ep, if (path == "/") "" else path)).forEach { it ->
                    val child = childPath(path, it.name)
                    result.add(itemOf(ep.id, it.name, it.isDirectory, it.size, it.lastModified, child))
                }
            }
            RemoteEndpoint.RemoteProtocol.SFTP -> {
                val s = sftpSession(ep) ?: return@withContext emptyList()
                SftpEngine.list(s, path).onFailure { return@withContext emptyList() }.getOrNull()?.forEach { e ->
                    result.add(itemOf(ep.id, e.name, e.isDir, e.size, e.modified, e.path))
                }
            }
            RemoteEndpoint.RemoteProtocol.FTP -> {
                if (!ensureFtp(ep)) return@withContext emptyList()
                FtpClientEngine.list(path).onFailure { return@withContext emptyList() }.getOrNull()?.forEach { e ->
                    result.add(itemOf(ep.id, e.name, e.isDir, e.size, e.modified, e.path))
                }
            }
            RemoteEndpoint.RemoteProtocol.WEBDAV -> {
                WebDavClient.list(webDavBase(ep), path, ep.user, RemoteEndpointStore.passwordOf(ep.id))
                    .onFailure { return@withContext emptyList() }
                    .getOrNull()?.forEach { e ->
                        result.add(itemOf(ep.id, e.name, e.isDir, e.size, 0L, e.path))
                    }
            }
        }
        result.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }

    override suspend fun delete(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val ep = endpointOrNull(uri) ?: return@withContext false
        val path = pathOf(uri)
        when (ep.protocol) {
            RemoteEndpoint.RemoteProtocol.SMB ->
                SmbFileEngine(smbConfig(ep)).delete(smbPathUri(ep, path))
            RemoteEndpoint.RemoteProtocol.SFTP -> {
                val s = sftpSession(ep) ?: return@withContext false
                // 先判断是不是目录
                val isDirectory = SftpEngine.list(s, path.substringBeforeLast('/', "").ifBlank { "/" })
                    .getOrNull()?.firstOrNull { it.path == path }?.isDir == true
                SftpEngine.delete(s, path, isDirectory).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.FTP -> {
                if (!ensureFtp(ep)) return@withContext false
                val parent = parentPath(path).ifBlank { "/" }
                val isDirectory = FtpClientEngine.list(parent).getOrNull()
                    ?.firstOrNull { it.path.trimEnd('/') == path.trimEnd('/') }?.isDir == true
                FtpClientEngine.delete(path, isDirectory).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.WEBDAV ->
                WebDavClient.delete(webDavBase(ep), path, ep.user, RemoteEndpointStore.passwordOf(ep.id)).isSuccess
        }
    }

    override suspend fun createDirectory(parent: Uri, name: String): Uri? = withContext(Dispatchers.IO) {
        val ep = endpointOrNull(parent) ?: return@withContext null
        val parentPath = pathOf(parent)
        val newPath = childPath(parentPath, name)
        val ok = when (ep.protocol) {
            RemoteEndpoint.RemoteProtocol.SMB ->
                SmbFileEngine(smbConfig(ep)).createDirectory(smbPathUri(ep, if (parentPath == "/") "" else parentPath), name) != null
            RemoteEndpoint.RemoteProtocol.SFTP -> {
                val s = sftpSession(ep) ?: return@withContext null
                SftpEngine.mkdir(s, newPath).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.FTP -> {
                if (!ensureFtp(ep)) return@withContext null
                FtpClientEngine.mkdir(newPath).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.WEBDAV ->
                WebDavClient.mkcol(webDavBase(ep), newPath, ep.user, RemoteEndpointStore.passwordOf(ep.id)).isSuccess
        }
        if (ok) uriOf(ep.id, newPath) else null
    }

    override suspend fun rename(uri: Uri, newName: String): Uri? = withContext(Dispatchers.IO) {
        val ep = endpointOrNull(uri) ?: return@withContext null
        val oldPath = pathOf(uri)
        val newPath = childPath(parentPath(oldPath).ifBlank { "/" }, newName)
        val ok = when (ep.protocol) {
            RemoteEndpoint.RemoteProtocol.SMB ->
                SmbFileEngine(smbConfig(ep)).rename(smbPathUri(ep, oldPath), newName) != null
            RemoteEndpoint.RemoteProtocol.SFTP -> {
                val s = sftpSession(ep) ?: return@withContext null
                SftpEngine.rename(s, oldPath, newPath).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.FTP -> {
                if (!ensureFtp(ep)) return@withContext null
                FtpClientEngine.rename(oldPath, newPath).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.WEBDAV ->
                WebDavClient.move(webDavBase(ep), oldPath, newPath, ep.user, RemoteEndpointStore.passwordOf(ep.id)).isSuccess
        }
        if (ok) uriOf(ep.id, newPath) else null
    }

    override suspend fun copy(source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            transfer(source, targetDir, onProgress, move = false)
        }

    override suspend fun move(source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            transfer(source, targetDir, onProgress, move = true)
        }

    /** 复制/移动：支持 网络↔本地 与 网络↔网络 */
    private suspend fun transfer(
        source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit, move: Boolean
    ): Boolean {
        val srcRemote = isRemote(source)
        val dstRemote = isRemote(targetDir)
        val ok = when {
            srcRemote && dstRemote -> copyRemoteToRemote(source, targetDir, onProgress)
            srcRemote && !dstRemote -> copyRemoteToLocal(source, targetDir, onProgress)
            !srcRemote && dstRemote -> copyLocalToRemote(source, targetDir, onProgress)
            else -> false
        }
        if (ok && move && srcRemote) {
            delete(source)
        }
        return ok
    }

    // ---- 网络 → 网络 ----
    private suspend fun copyRemoteToRemote(
        source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit
    ): Boolean {
        val srcEp = endpointOrNull(source) ?: return false
        val dstEp = endpointOrNull(targetDir) ?: return false
        val srcPath = pathOf(source)
        val dstDirPath = pathOf(targetDir)
        val name = nameOf(srcPath)
        val dstPath = childPath(dstDirPath, name)

        val srcItem = stat(srcEp, srcPath) ?: return false
        if (srcItem.isDirectory) {
            if (!createDir(dstEp, dstPath)) return false
            val children = list(uriOf(srcEp.id, srcPath))
            return children.all { child ->
                copyRemoteToRemote(
                    uriOf(srcEp.id, child.path),
                    uriOf(dstEp.id, dstPath),
                    onProgress
                )
            }
        }
        val tmp = File(context.cacheDir, "remote_tmp/${System.nanoTime()}_$name")
        tmp.parentFile?.mkdirs()
        return try {
            if (!downloadToFile(srcEp, srcPath, tmp)) return false
            val ok = uploadFromFile(dstEp, dstPath, tmp) { p ->
                onProgress(TransferProgress((tmp.length() * p).toLong(), tmp.length(), name, 0))
            }
            ok
        } finally {
            tmp.delete()
        }
    }

    // ---- 网络 → 本地 ----
    private suspend fun copyRemoteToLocal(
        source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit
    ): Boolean {
        val ep = endpointOrNull(source) ?: return false
        val srcPath = pathOf(source)
        val localDir = targetDir.path?.let(::File) ?: return false
        val item = stat(ep, srcPath) ?: return false
        val name = nameOf(srcPath)
        if (item.isDirectory) {
            val destDir = File(localDir, name).apply { mkdirs() }
            return list(uriOf(ep.id, srcPath)).all { child ->
                copyRemoteToLocal(uriOf(ep.id, child.path), Uri.fromFile(destDir), onProgress)
            }
        }
        localDir.mkdirs()
        val destFile = File(localDir, name)
        return downloadToFile(ep, srcPath, destFile) { copied ->
            onProgress(TransferProgress(copied, item.size, name, 0))
        }
    }

    // ---- 本地 → 网络 ----
    private suspend fun copyLocalToRemote(
        source: Uri, targetDir: Uri, onProgress: (TransferProgress) -> Unit
    ): Boolean {
        val dstEp = endpointOrNull(targetDir) ?: return false
        val srcFile = source.path?.let(::File) ?: return false
        if (!srcFile.exists()) return false
        val dstDirPath = pathOf(targetDir)
        return uploadLocalFile(srcFile, dstEp, dstDirPath, onProgress)
    }

    private suspend fun uploadLocalFile(
        srcFile: File, dstEp: RemoteEndpoint, dstDirPath: String, onProgress: (TransferProgress) -> Unit
    ): Boolean {
        if (srcFile.isDirectory) {
            val destDir = childPath(dstDirPath, srcFile.name)
            if (!createDir(dstEp, destDir)) return false
            return (srcFile.listFiles() ?: emptyArray()).all { child ->
                uploadLocalFile(child, dstEp, destDir, onProgress)
            }
        }
        val dstPath = childPath(dstDirPath, srcFile.name)
        return uploadFromFile(dstEp, dstPath, srcFile) { p ->
            onProgress(TransferProgress((srcFile.length() * p).toLong(), srcFile.length(), srcFile.name, 0))
        }
    }

    private suspend fun createDir(ep: RemoteEndpoint, path: String): Boolean {
        return when (ep.protocol) {
            RemoteEndpoint.RemoteProtocol.SMB ->
                SmbFileEngine(smbConfig(ep)).createDirectory(
                    smbPathUri(ep, parentPath(path).ifBlank { "/" }.let { if (it == "/") "" else it }),
                    nameOf(path)
                ) != null
            RemoteEndpoint.RemoteProtocol.SFTP -> {
                val s = sftpSession(ep) ?: return false
                SftpEngine.mkdir(s, path).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.FTP -> {
                if (!ensureFtp(ep)) return false
                FtpClientEngine.mkdir(path).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.WEBDAV ->
                WebDavClient.mkcol(webDavBase(ep), path, ep.user, RemoteEndpointStore.passwordOf(ep.id)).isSuccess
        }
    }

    private suspend fun stat(ep: RemoteEndpoint, path: String): FileItem? {
        val parent = parentPath(path).ifBlank { "/" }
        val items = list(uriOf(ep.id, parent))
        return items.firstOrNull { it.path.trimEnd('/') == path.trimEnd('/') }
    }

    private suspend fun downloadToFile(
        ep: RemoteEndpoint, path: String, target: File, onProgress: (Long) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        when (ep.protocol) {
            RemoteEndpoint.RemoteProtocol.SMB -> {
                withSmbShare(ep) { share ->
                    val input = smbRead(share, path) ?: return@withSmbShare false
                    input.use { inp ->
                        target.outputStream().use { out -> inp.copyTo(out, 64 * 1024) }
                    }
                    true
                } ?: false
            }
            RemoteEndpoint.RemoteProtocol.SFTP -> {
                val s = sftpSession(ep) ?: return@withContext false
                SftpEngine.download(s, path, target, onProgress).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.FTP -> {
                if (!ensureFtp(ep)) return@withContext false
                FtpClientEngine.download(path, target, onProgress).isSuccess
            }
            RemoteEndpoint.RemoteProtocol.WEBDAV -> {
                val entry = WebDavClient.Entry(nameOf(path), path, false, 0L)
                WebDavClient.download(
                    webDavBase(ep), entry, target, ep.user, RemoteEndpointStore.passwordOf(ep.id)
                ) { p -> onProgress((target.length() * p).toLong()) }.isSuccess
            }
        }
    }

    private suspend fun uploadFromFile(
        ep: RemoteEndpoint, path: String, file: File, onProgress: (Float) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        val dir = parentPath(path).ifBlank { "/" }
        val name = nameOf(path)
        when (ep.protocol) {
            RemoteEndpoint.RemoteProtocol.SMB -> {
                withSmbShare(ep) { share ->
                    smbWrite(share, path) { out ->
                        file.inputStream().use { inp -> inp.copyTo(out, 64 * 1024) }
                        onProgress(1f)
                    }
                } ?: false
            }
            RemoteEndpoint.RemoteProtocol.SFTP -> {
                val s = sftpSession(ep) ?: return@withContext false
                SftpEngine.upload(s, file, path) { n ->
                    onProgress(if (file.length() > 0) n.toFloat() / file.length() else 1f)
                }.isSuccess
            }
            RemoteEndpoint.RemoteProtocol.FTP -> {
                if (!ensureFtp(ep)) return@withContext false
                FtpClientEngine.upload(file, dir, name) { n -> onProgress(if (file.length() > 0) n.toFloat() / file.length() else 1f) }.isSuccess
            }
            RemoteEndpoint.RemoteProtocol.WEBDAV ->
                WebDavClient.upload(webDavBase(ep), path, file, ep.user, RemoteEndpointStore.passwordOf(ep.id), onProgress).isSuccess
        }
    }

    override fun getParent(uri: Uri): Uri? {
        val ep = endpointOrNull(uri) ?: return null
        val path = pathOf(uri)
        val p = parentPath(path)
        return if (p.isEmpty()) null else uriOf(ep.id, p)
    }

    override fun getDisplayName(uri: Uri): String {
        val ep = endpointOrNull(uri)
        val path = pathOf(uri)
        return if (path == "/") ep?.name ?: "" else nameOf(path)
    }

    override suspend fun readText(uri: Uri): String? = withContext(Dispatchers.IO) {
        val ep = endpointOrNull(uri) ?: return@withContext null
        val tmp = File(context.cacheDir, "remote_tmp/read_${System.nanoTime()}.txt")
        try {
            if (!downloadToFile(ep, pathOf(uri), tmp)) return@withContext null
            tmp.readText(Charsets.UTF_8)
        } catch (_: Exception) {
            null
        } finally {
            tmp.delete()
        }
    }

    override suspend fun writeText(uri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
        val ep = endpointOrNull(uri) ?: return@withContext false
        val tmp = File(context.cacheDir, "remote_tmp/write_${System.nanoTime()}.txt")
        try {
            tmp.parentFile?.mkdirs()
            tmp.writeText(content, Charsets.UTF_8)
            uploadFromFile(ep, pathOf(uri), tmp).also { }
        } catch (_: Exception) {
            false
        } finally {
            tmp.delete()
        }
    }
}
