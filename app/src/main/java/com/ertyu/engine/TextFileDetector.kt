package com.ertyu.engine

import java.io.File

/**
 * 判断一个文件是否适合用文本编辑器打开。
 * 对无扩展名/点开头配置文件（如 Termux 的 ~/.termux/boot/start-sshd、.bashrc），
 * 用前 4KB 内容探测：无 NUL 字节且无过多控制字符即视为文本。
 */
object TextFileDetector {
    private const val SAMPLE = 4096
    private val BINARY_EXTS = setOf(
        "png", "jpg", "jpeg", "gif", "bmp", "webp", "heic", "ico", "pdf",
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst", "apk", "apks", "xapk",
        "mp3", "wav", "flac", "ogg", "m4a", "mp4", "mkv", "avi", "mov", "webm",
        "so", "o", "a", "dex", "odex", "vdex", "ttf", "otf", "woff", "woff2",
        "db", "sqlite", "sqlite3", "bin", "enc", "jar", "class", "pyc", "elf",
        "zst", "lz4", "br", "xz", "tgz", "tbz2", "txz", "tzst", "deb", "rpm"
    )

    private val TEXT_EXTS = setOf(
        "txt", "text", "md", "markdown", "json", "xml", "yaml", "yml", "toml", "csv",
        "html", "htm", "css", "js", "ts", "tsx", "jsx", "kt", "kts", "java", "py", "cpp",
        "c", "h", "hpp", "rs", "go", "sh", "bash", "zsh", "fish", "bat", "cmd", "ps1",
        "ini", "conf", "cfg", "properties", "log", "sql", "gradle", "gitignore",
        "dockerfile", "makefile", "rc", "list", "rules", "service", "desktop", "env",
        "num", "diff", "patch", "lock", "toml", "srt", "vtt", "lrc", "svg", "tex", "bib"
    )
    private val TEXT_NAMES = setOf(
        "README", "LICENSE", "MAKEFILE", "DOCKERFILE", "NOTICE", "AUTHORS", "CHANGELOG",
        "TERMUX.PROPERTIES", "COLORS.PROPERTIES", "APT.CONF", "SOURCES.LIST", "HOSTS",
        "RESOLV.CONF", "FSTAB", "CRONTAB", "PROFILE", "BASHRC", "INPUTRC", "VIMRC",
        "NANORC", "GITCONFIG", "CONFIG", "BUILD.GRADLE", "SETTINGS.GRADLE",
        ".BASHRC", ".BASH_PROFILE", ".BASH_LOGIN", ".BASH_LOGOUT", ".PROFILE",
        ".ZSHRC", ".ZPROFILE", ".ZLOGIN", ".INPUTRC", ".VIMRC", ".NANORC",
        ".TMUX.CONF", ".GITCONFIG", ".GITIGNORE", ".GITIGNORE_GLOBAL", ".GITATTRIBUTES",
        ".CURLRC", ".WGETRC", ".NETRC", ".EDITORCONFIG", ".ENV", ".ESLINTRC",
        ".PRETTIERRC", ".NPMRC", ".PYRC", ".XINITRC", ".XRESOURCES"
    )

    /** 快速判断是否明显适合文本编辑（不读盘） */
    fun knownText(name: String, isDirectory: Boolean): Boolean {
        if (isDirectory) return false
        val lower = name.lowercase()
        if (lower.endsWith(".enc") || lower.substringAfterLast('.', "") in BINARY_EXTS) return false
        return lower.substringAfterLast('.', "") in TEXT_EXTS || lower.uppercase() in TEXT_NAMES
    }

    /** 仅基于文件名/扩展名的快速判断（用于列表展示，不读磁盘） */
    fun looksLikeText(name: String, isDirectory: Boolean): Boolean {
        if (isDirectory) return false
        val lower = name.lowercase()
        val ext = lower.substringAfterLast('.', "")
        if (ext in BINARY_EXTS) return false
        if (lower.endsWith(".enc")) return false
        return true
    }

    /** 按扩展名判断网页类型：html / mhtml，null 表示不是网页 */
    fun webKindByName(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
        "html", "htm", "xhtml" -> "html"
        "mhtml", "mht" -> "mhtml"
        else -> null
    }

    /**
     * 判断是否网页文件（按扩展名，再按前 4KB 内容嗅探）。
     * 例：浏览器「网页，仅 HTML」保存出来没有扩展名的文件其实是 MHTML。
     * 返回值 "html" / "mhtml" / null（不是网页）。
     */
    fun webKind(file: File): String? {
        if (!file.isFile) return null
        webKindByName(file.name)?.let { return it }
        val ext = file.name.substringAfterLast('.', "").lowercase()
        // 已知文本/二进制扩展名不嗅探，避免把 .md/.json 里的 HTML 片段误判成网页
        if (ext.isNotEmpty() && (ext in BINARY_EXTS || ext in TEXT_EXTS)) return null
        val head = readPrefix(file, SAMPLE)
        if (head.isEmpty()) return null
        // 含 NUL 视为二进制
        for (b in head) if (b.toInt() == 0) return null
        val text = String(head, Charsets.ISO_8859_1).lowercase()
        if (text.contains("mime-version:") && text.contains("multipart/related") &&
            text.contains("text/html")
        ) return "mhtml"
        if (text.contains("<!doctype html") || text.contains("<html")) return "html"
        return null
    }

    /** 只读文件开头 max 字节（绝不整文件读入内存） */
    private fun readPrefix(file: File, max: Int): ByteArray {
        file.inputStream().use { input ->
            val buf = ByteArray(max)
            var off = 0
            while (off < max) {
                val n = input.read(buf, off, max - off)
                if (n < 0) break
                off += n
            }
            return buf.copyOf(off)
        }
    }

    /** 内容探测：只读前 4KB，无 NUL 字节且控制字符占比低即视为文本（大文件也只读这点） */
    fun isProbablyText(file: File): Boolean = try {
        if (!file.isFile) return false
        val bytes = readPrefix(file, SAMPLE)
        if (bytes.isEmpty()) return true
        var controls = 0
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            if (v == 0) return false
            if (v < 0x20 && v != 0x09 && v != 0x0A && v != 0x0D && v != 0x1B) controls++
        }
        controls * 100 / bytes.size < 5
    } catch (_: Exception) {
        false
    }
}
