package com.ertyu.engine

/** 内置新建文件模板（名称 + 初始内容），只读常量，无需持久化 */
object FileTemplateStore {
    data class Template(val name: String, val fileName: String, val content: String)

    val templates = listOf(
        Template("空白文本文件", "新建文本.txt", ""),
        Template("Markdown 文档", "README.md", "# 标题\n\n在这里写内容。\n"),
        Template("Git 忽略文件", ".gitignore", "# 忽略规则\n*.tmp\n.cache/\n"),
        Template("Kotlin 源文件", "Main.kt", "fun main() {\n    println(\"Hello\")\n}\n"),
        Template("Python 脚本", "main.py", "#!/usr/bin/env python3\n\nif __name__ == \"__main__\":\n    pass\n"),
        Template("HTML 页面", "index.html", "<!DOCTYPE html>\n<html>\n<head><meta charset=\"utf-8\"><title>标题</title></head>\n<body>\n</body>\n</html>\n"),
        Template("JSON 配置", "config.json", "{\n  \"key\": \"value\"\n}\n")
    )
}
