package com.github.mytv.box

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.map.Mapper
import coil3.request.Options
import com.github.mytv.box.spider.AndroidLocalContentReader
import com.github.mytv.box.tvbox.LocalFiles
import okio.Buffer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * 按路径写的本机图片。Coil 自带的 `file://` 支持把地址当标准 URI 拆，文件名里有 `#`、`?`、`%` 就找不到文件，
 * 也不认 `clan://localhost/…` 和从共享存储根目录写起的地址；这里用和配置、直播列表同一套规则找文件，
 * 直接读不了时再到用户授权过的文件夹里找。
 */
data class LocalImage(val path: String) {

    object FromAddress : Mapper<String, LocalImage> {
        override fun map(data: String, options: Options): LocalImage? {
            // 应用自带的资源交回给 Coil
            if (data.startsWith("file:///android_asset/", ignoreCase = true)) return null
            return LocalFiles.pathOf(data)?.let(::LocalImage)
        }
    }

    /** 带上修改时间：换了同名的图，刷新后看到的是新图。 */
    object CacheKey : Keyer<LocalImage> {
        override fun key(data: LocalImage, options: Options): String = "local:${data.path}:${File(data.path).lastModified()}"
    }

    class Factory(private val reader: AndroidLocalContentReader) : Fetcher.Factory<LocalImage> {
        override fun create(data: LocalImage, options: Options, imageLoader: ImageLoader): Fetcher = Fetcher { fetch(data) }

        private fun fetch(image: LocalImage): FetchResult {
            val file = File(image.path)
            val source = if (file.isFile && file.canRead()) {
                ImageSource(file.toOkioPath(), FileSystem.SYSTEM)
            } else {
                ImageSource(Buffer().write(reader.read(image.path)), FileSystem.SYSTEM)
            }
            return SourceFetchResult(source, mimeType = null, DataSource.DISK)
        }
    }
}
