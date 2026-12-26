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

    /** 内容探测：读前 4KB，无 NUL 字节且控制字符占比低即视为文本 */
    fun isProbablyText(file: File): Boolean = try {
        if (!file.isFile || file.length() > 64L * 1024 * 1024) return false
        val bytes = file.readBytes().take(SAMPLE).toByteArray()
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
