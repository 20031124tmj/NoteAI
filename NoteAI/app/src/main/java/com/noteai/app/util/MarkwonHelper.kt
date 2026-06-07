package com.noteai.app.util

import android.content.Context
import android.graphics.Color
import android.text.Spannable
import android.text.style.BackgroundColorSpan
import android.widget.TextView
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.tasklist.TaskListPlugin
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.coil.CoilImagesPlugin
import io.noties.markwon.linkify.LinkifyPlugin

/**
 * Markwon 共享配置工具类
 *
 * 设计原则：
 * 1. 全局单例 Markwon 实例，避免重复创建
 * 2. 统一配置所有插件（表格、任务列表、图片等）
 * 3. 长文档优化：异步解析 + 图片异步加载
 * 4. 支持本地图片：Markdown 中的相对路径自动转为 file:// URI
 */
object MarkwonHelper {

    @Volatile
    private var INSTANCE: Markwon? = null

    fun getInstance(context: Context): Markwon {
        return INSTANCE ?: synchronized(this) {
            val appContext = context.applicationContext
            val instance = buildMarkwon(appContext)
            INSTANCE = instance
            instance
        }
    }

    private fun buildMarkwon(context: Context): Markwon {
        return Markwon.builder(context)
            .usePlugin(TablePlugin.create(context))
            .usePlugin(TaskListPlugin.create(context))
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(HtmlPlugin.create())
            .usePlugin(LinkifyPlugin.create())
            .usePlugin(CoilImagesPlugin.create(context))
            .build()
    }

    /**
     * 将 Markdown 内容中的相对图片路径转为绝对 file:// URI
     * 使 CoilImagesPlugin 能正确加载本地图片
     *
     * 转换示例：
     *   ![](images/notes/abc.webp) → ![](file:///data/.../images/notes/abc.webp)
     */
    fun resolveImagePaths(context: Context, markdown: String): String {
        val imageDir = context.filesDir.absolutePath
        return markdown.replace(
            Regex("""(!\[[^\]]*]\()images/notes/"""),
            "$1$imageDir/images/notes/"
        )
    }

    /**
     * 异步渲染 Markdown 到 TextView
     *
     * 长文档优化：
     * 1. Markwon.setMarkdown() 内部已做异步优化
     * 2. 图片通过 Coil 异步加载，不阻塞文本渲染
     * 3. 代码块由 Markwon core 渲染，带等宽字体
     * 4. 本地图片路径自动解析为 file:// URI
     */
    fun renderAsync(
        textView: TextView,
        markdown: String,
        onRenderComplete: (() -> Unit)? = null
    ) {
        val markwon = getInstance(textView.context)
        val resolved = resolveImagePaths(textView.context, markdown)
        markwon.setMarkdown(textView, resolved)
        onRenderComplete?.invoke()
    }

    /**
     * 在搜索结果中高亮关键词
     * 使用 BackgroundColorSpan 标记匹配位置
     */
    fun highlightSearchQuery(textView: TextView, text: String, query: String) {
        if (query.isBlank()) {
            textView.text = text
            return
        }

        val markwon = getInstance(textView.context)
        val spannable = markwon.toMarkdown(text) as? Spannable ?: return

        val lowerText = spannable.toString().lowercase()
        val lowerQuery = query.lowercase()
        var startIndex = 0

        while (startIndex < lowerText.length) {
            val index = lowerText.indexOf(lowerQuery, startIndex)
            if (index == -1) break

            spannable.setSpan(
                BackgroundColorSpan(Color.parseColor("#40FFEB3B")),
                index,
                index + query.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            startIndex = index + query.length
        }

        textView.text = spannable
    }
}
