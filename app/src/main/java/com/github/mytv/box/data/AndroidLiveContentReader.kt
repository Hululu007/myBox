package com.github.mytv.box.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.github.mytv.box.spider.AndroidLocalContentReader
import com.github.mytv.box.tvbox.live.LiveContentReader

/**
 * 本机直播列表：系统文件选择器授权的 `content://` 经 ContentResolver 读，不需要共享存储权限；
 * 手填的 `file://` / 绝对路径先按路径直读，读不到再到已经授权的文件夹里找同一个文件（与点播配置共用同一套）。
 */
internal class AndroidLiveContentReader(context: Context) : LiveContentReader {
    private val local = AndroidLocalContentReader(context)

    override fun read(address: String): ByteArray = local.read(address)

    /** 授权的是整个文件夹时，旁边的文件也能经 `content://` 读，保持原样；只选了一个文件时换成它的真实路径。 */
    override fun baseOf(address: String): String {
        val uri = Uri.parse(address)
        if (DocumentsContract.isTreeUri(uri)) return address
        return LocalFileAccess.sharedStoragePath(uri)?.let { "file://$it" } ?: address
    }
}
