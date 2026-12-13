package com.ertyu.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

data class FolderTemplate(val name: String, val children: List<String>)

/** 新建文件夹模板 */
object FolderTemplateStore {
    private const val PREF = "eyu_folder_templates"
    private const val KEY = "templates"
    private const val SEP = "\n"

    val templates = MutableStateFlow<List<FolderTemplate>>(emptyList())
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return
            templates.value = raw.split("||").mapNotNull { part ->
                val p = part.split("::", limit = 2)
                if (p.size == 2) FolderTemplate(p[0], p[1].split(SEP).filter { it.isNotBlank() }) else null
            }
        } catch (_: Exception) {
        }
    }

    fun save(list: List<FolderTemplate>) {
        templates.value = list
        try {
            val raw = list.joinToString("||") { "${it.name}::${it.children.joinToString(SEP)}" }
            appContext?.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                ?.edit()?.putString(KEY, raw)?.apply()
        } catch (_: Exception) {
        }
    }

    fun defaultTemplates(): List<FolderTemplate> = listOf(
        FolderTemplate("照片整理", listOf("原图", "选中", "导出")),
        FolderTemplate("项目资料", listOf("文档", "图片", "视频", "备份")),
        FolderTemplate("学习资料", listOf("课件", "笔记", "习题", "参考"))
    )
}
