package com.noteai.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * 图片存储管理工具类
 *
 * 职责：
 * 1. 将剪贴板图片 / URI 图片保存到应用内部存储
 * 2. 生成 Markdown 可引用的本地路径
 * 3. 笔记删除时清理关联图片
 *
 * 存储结构：filesDir/images/notes/{uuid}.webp
 */
object ImageStorageHelper {

    private const val TAG = "ImageStorageHelper"
    private const val IMAGE_DIR = "images/notes"

    /**
     * 获取图片存储目录
     */
    private fun getImageDir(context: Context): File {
        val dir = File(context.filesDir, IMAGE_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * 保存 Bitmap 到内部存储，返回相对路径
     *
     * @return 成功返回 "images/notes/{uuid}.webp"，失败返回 null
     */
    suspend fun saveBitmap(context: Context, bitmap: Bitmap): String? {
        return withContext(Dispatchers.IO) {
            try {
                val fileName = "${UUID.randomUUID()}.webp"
                val file = File(getImageDir(context), fileName)
                FileOutputStream(file).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.WEBP, 85, fos)
                }
                "$IMAGE_DIR/$fileName"
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save bitmap", e)
                null
            }
        }
    }

    /**
     * 从 URI 读取图片并保存到内部存储，返回相对路径
     */
    suspend fun saveFromUri(context: Context, uri: Uri): String? {
        return withContext(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext null
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream.close()
                if (bitmap == null) {
                    Log.w(TAG, "Failed to decode bitmap from URI: $uri")
                    return@withContext null
                }
                saveBitmap(context, bitmap)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save image from URI: $uri", e)
                null
            }
        }
    }

    /**
     * 从 Markdown 内容中提取所有本地图片路径
     * 匹配格式：![xxx](images/notes/xxx.webp)
     */
    fun extractImagePaths(content: String): List<String> {
        val pattern = Regex("""!\[.*?]\((images/notes/[^)]+)\)""")
        return pattern.findAll(content).map { it.groupValues[1] }.toList()
    }

    /**
     * 删除笔记关联的所有图片文件
     * 在笔记被硬删除时调用
     */
    suspend fun deleteImagesForNote(context: Context, content: String) {
        withContext(Dispatchers.IO) {
            val paths = extractImagePaths(content)
            paths.forEach { path ->
                val file = File(context.filesDir, path)
                if (file.exists()) {
                    if (file.delete()) {
                        Log.d(TAG, "Deleted image: $path")
                    } else {
                        Log.w(TAG, "Failed to delete image: $path")
                    }
                }
            }
        }
    }

    /**
     * 将相对路径转换为绝对 File 对象
     */
    fun toFile(context: Context, relativePath: String): File {
        return File(context.filesDir, relativePath)
    }

    /**
     * 将相对路径转换为 file:// URI 字符串（供 Markwon 使用）
     */
    fun toFileUri(context: Context, relativePath: String): String {
        return toFile(context, relativePath).toURI().toString()
    }
}
