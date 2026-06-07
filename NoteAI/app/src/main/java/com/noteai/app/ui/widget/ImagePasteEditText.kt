package com.noteai.app.ui.widget

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.AttributeSet
import android.util.Log
import com.google.android.material.textfield.TextInputEditText

/**
 * 支持图片粘贴的 EditText
 *
 * 工作原理：
 * 1. 重写 onTextContextMenuItem，拦截 "粘贴" 和 "粘贴为纯文本" 菜单项
 * 2. 检查剪贴板中是否有图片数据（ClipData.Item.getUri / coerceToText）
 * 3. 如果有图片，回调 onImagePasted 让外部处理保存和 Markdown 插入
 * 4. 如果没有图片，走系统默认粘贴行为
 */
class ImagePasteEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = com.google.android.material.R.attr.editTextStyle
) : TextInputEditText(context, attrs, defStyleAttr) {

    companion object {
        private const val TAG = "ImagePasteEditText"
    }

    /**
     * 图片粘贴回调
     * 参数：图片来源（URI 或 Bitmap）
     */
    var onImagePasted: ((ImageSource) -> Unit)? = null

    sealed class ImageSource {
        data class FromUri(val uri: Uri) : ImageSource()
        data class FromBitmap(val bitmap: Bitmap) : ImageSource()
    }

    override fun onTextContextMenuItem(id: Int): Boolean {
        when (id) {
            android.R.id.paste,
            android.R.id.pasteAsPlainText -> {
                if (tryHandleImagePaste()) {
                    return true
                }
            }
        }
        return super.onTextContextMenuItem(id)
    }

    /**
     * 尝试处理图片粘贴
     * @return true 表示剪贴板有图片且已处理，false 表示无图片走默认粘贴
     */
    private fun tryHandleImagePaste(): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false

        val clip = clipboard.primaryClip ?: return false

        // 遍历 ClipData 中的 item，优先查找 URI（截图/相册复制），其次查找 Bitmap
        for (i in 0 until clip.itemCount) {
            val item = clip.getItemAt(i)

            // 优先：URI（从文件管理器/相册复制的图片）
            val uri = item.uri
            if (uri != null && isImageUri(uri)) {
                Log.d(TAG, "Image paste detected: URI=$uri")
                onImagePasted?.invoke(ImageSource.FromUri(uri))
                return true
            }
        }

        // 降级：检查 text/coerceToText 中是否包含 content:// URI
        for (i in 0 until clip.itemCount) {
            val item = clip.getItemAt(i)
            val text = item.coerceToText(context)?.toString() ?: continue
            if (text.startsWith("content://") || text.startsWith("file://")) {
                try {
                    val textUri = Uri.parse(text)
                    Log.d(TAG, "Image paste from text coercion: URI=$textUri")
                    onImagePasted?.invoke(ImageSource.FromUri(textUri))
                    return true
                } catch (_: Exception) {
                    // 不是合法 URI，跳过
                }
            }
        }

        return false
    }

    /**
     * 判断 URI 是否指向图片
     */
    private fun isImageUri(uri: Uri): Boolean {
        val mimeType = context.contentResolver.getType(uri) ?: return false
        return mimeType.startsWith("image/")
    }
}
