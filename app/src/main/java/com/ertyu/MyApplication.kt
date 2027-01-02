package com.ertyu

import android.app.Application
import com.ertyu.engine.AppLogger
import com.ertyu.engine.CrashGuard
import com.ertyu.engine.CrashHandler
import com.ertyu.engine.HiddenExtPrefs
import com.ertyu.engine.SearchHistoryStore
import com.ertyu.engine.ItemSizePrefs
import com.ertyu.engine.ThumbnailDiskCache
import com.ertyu.engine.UpdateCacheCleaner
import com.ertyu.engine.LogcatCollector

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // zstd-jni 用自编译的 Android native so（必须在任何 zstd 使用前）
        com.ertyu.engine.ZstdNativeInit.init(this)

        // 1. 初始化日志系统
        AppLogger.init(this)
        // 读取“显示文件夹大小”开关
        ItemSizePrefs.init(this)
        // 隐藏文件类型设置
        HiddenExtPrefs.init(this)
        // 列表分组显示
        com.ertyu.engine.GroupPrefs.init(this)
        // 加密 7z 需要的 7zz 组件（没有就降级提示）
        com.ertyu.engine.SevenZipCli.init(this)
        // 文件星标
        com.ertyu.engine.FileTagStore.init(this)
        com.ertyu.engine.BackupStore.init(this)
        com.ertyu.engine.PinnedFolderStore.init(this)
        com.ertyu.engine.ColorLabelStore.init(this)
        com.ertyu.engine.RenameHistoryStore.init(this)
        com.ertyu.engine.ClipboardHistory.init(this)
        com.ertyu.engine.EditorAutoSavePrefs.init(this)
        com.ertyu.engine.SwipeNavPrefs.init(this)
        com.ertyu.engine.NaturalSortPrefs.init(this)
        com.ertyu.engine.SizeUnitPrefs.init(this)
        com.ertyu.engine.SystemFileFilter.init(this)
        com.ertyu.engine.NoteStore.init(this)
        com.ertyu.engine.RecentFilesStore.init(this)
        com.ertyu.engine.FolderTemplateStore.init(this)
        // 搜索历史
        SearchHistoryStore.init(this)
        com.ertyu.engine.SavedSearchStore.init(this)
        com.ertyu.engine.RenamePresetStore.init(this)
        com.ertyu.engine.RemoteConnectionStore.init(this)
        com.ertyu.engine.RemoteEndpointStore.init(this)
        com.ertyu.engine.BackupScheduler.ensure(this)
        com.ertyu.engine.LanguagePrefs.init(this)
        com.ertyu.engine.BackgroundPrefs.init(this)
        com.ertyu.engine.ThumbnailPrefs.init(this)
        com.ertyu.engine.MemoryOverlayPrefs.init(this)
        
        // 2. 初始化全局崩溃捕获（写入崩溃日志）
        CrashHandler.init(this)
        
        // 3. 👇 启动底层 Logcat 监听器，将系统报错混写进 app_xxx.log
        // 清理过期的更新包缓存（保留 24 小时内）
        UpdateCacheCleaner.clean(this)
        ThumbnailDiskCache.init(this)

        LogcatCollector.start()
        // 崩溃循环保护：记录本次启动（连续崩溃会提示安全模式）
        CrashGuard.onAppStart(this)
    }
}
