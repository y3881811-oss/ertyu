package com.ertyu.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPFile
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * FTP 客户端引擎（独立新文件）。基于 Apache Commons Net 的 FTPClient，
 * 单连接串行化（FTPClient 非线程安全），所有阻塞操作在 IO 线程执行。
 */
object FtpClientEngine {
    private var client: FTPClient? = null
    private val mutex = Mutex()

    private fun requireClient(): FTPClient = client ?: error("未连接 FTP 服务器")

    fun isConnected(): Boolean = try {
        client?.isConnected == true
    } catch (_: Exception) {
        false
    }

    suspend fun connect(host: String, port: Int, user: String, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val c = FTPClient().apply {
                        connectTimeout = 15_000
                        defaultTimeout = 20_000
                        controlEncoding = "UTF-8"
                    }
                    c.connect(host, port)
                    val ok = if (user.isBlank()) c.login("anonymous", "anonymous@")
                    else c.login(user, password)
                    if (!ok) {
                        c.disconnect()
                        return@withContext Result.failure(Exception("登录失败：用户名或密码错误"))
                    }
                    c.enterLocalPassiveMode()
                    c.setFileType(FTP.BINARY_FILE_TYPE)
                    client = c
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    suspend fun list(path: String): Result<List<RemoteEntry>> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val c = requireClient()
                if (!c.changeWorkingDirectory(path)) return@withLock Result.failure(Exception("目录不存在：$path"))
                val entries = c.listFiles().mapNotNull { f: FTPFile ->
                    if (f.name == "." || f.name == "..") null
                    else RemoteEntry(
                        name = f.name,
                        path = if (path.endsWith("/")) path + f.name else "$path/${f.name}",
                        isDir = f.isDirectory,
                        size = if (f.isFile) f.size else 0L,
                        modified = f.timestamp?.timeInMillis ?: 0L
                    )
                }.sortedWith(compareBy({ !it.isDir }, { it.name.lowercase() }))
                Result.success(entries)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun download(remotePath: String, localFile: File, onProgress: (Long) -> Unit): Result<Long> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val c = requireClient()
                    var total = 0L
                    BufferedInputStream(c.retrieveFileStream(remotePath)).use { input ->
                        BufferedOutputStream(FileOutputStream(localFile)).use { out ->
                            val buf = ByteArray(64 * 1024)
                            var n: Int
                            while (input.read(buf).also { n = it } != -1) {
                                out.write(buf, 0, n)
                                total += n
                                onProgress(total)
                            }
                        }
                    }
                    if (!c.completePendingCommand()) return@withLock Result.failure(Exception("下载未完成"))
                    Result.success(total)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    suspend fun upload(localFile: File, remoteDir: String, remoteName: String, onProgress: (Long) -> Unit): Result<Long> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val c = requireClient()
                    c.changeWorkingDirectory(remoteDir)
                    var total = 0L
                    BufferedInputStream(FileInputStream(localFile)).use { input ->
                        val ok = c.storeFile(remoteName, input)
                        if (!ok) return@withLock Result.failure(Exception("上传失败"))
                    }
                    total = localFile.length()
                    onProgress(total)
                    Result.success(total)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    suspend fun mkdir(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val c = requireClient()
                val ok = c.makeDirectory(path)
                if (ok) Result.success(Unit) else Result.failure(Exception("创建目录失败"))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /** 删除文件或目录（目录递归删除） */
    suspend fun delete(path: String, isDir: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val c = requireClient()
                if (!isDir) {
                    return@withLock if (c.deleteFile(path)) Result.success(Unit)
                    else Result.failure(Exception("删除失败"))
                }
                deleteDirRecursive(c, path)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun deleteDirRecursive(c: FTPClient, path: String) {
        val prev = c.printWorkingDirectory()
        if (!c.changeWorkingDirectory(path)) throw IllegalStateException("目录不存在：$path")
        val entries = c.listFiles()
        for (f in entries) {
            if (f.name == "." || f.name == "..") continue
            if (f.isDirectory) {
                deleteDirRecursive(c, "$path/${f.name}")
            } else {
                c.deleteFile("$path/${f.name}")
            }
        }
        c.changeWorkingDirectory(prev ?: "/")
        c.removeDirectory(path)
    }

    suspend fun rename(oldPath: String, newPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val c = requireClient()
                if (c.rename(oldPath, newPath)) Result.success(Unit)
                else Result.failure(Exception("重命名失败"))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    fun disconnect() {
        try { client?.disconnect() } catch (_: Exception) { }
        client = null
    }
}
