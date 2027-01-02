package com.github.mytv.box.tvbox.live

import com.github.mytv.box.tvbox.LocalFiles
import com.github.mytv.box.tvbox.UrlResolver

/**
 * 频道自己的台标（`tvg-logo` / `logo`）换成能直接加载的地址。用户自己整理的列表里，台标常常是本机文件：
 * `file:///storage/emulated/0/TV/logo/CCTV1.png`、`/sdcard/TV/logo/CCTV1.png`、`clan://localhost/TV/logo/CCTV1.png`，
 * 或者相对列表文件的 `logo/CCTV1.png`。
 */
object ChannelLogos {
    private val SCHEMES = listOf("http://", "https://", "file:", "content:", "clan://", "data:image/")
    private val IMAGE = Regex("""\.(png|jpe?g|webp|gif|bmp|svg|ico|avif|heic|heif)$""", RegexOption.IGNORE_CASE)

    /** 列表来自网络时，`/logo/1.png` 是那个网站上的路径，只有写成这几个目录的才是本机文件。 */
    private val DEVICE_PATH = Regex(
        """^/(sdcard|storage/(emulated|self|[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})|mnt/(sdcard|media_rw|usb[^/]*|sd[^/]*)|data/(data|user|media|local))/""",
    )

    /** 已经是完整地址（网址、本机文件、内嵌图片），不需要基准地址，也不该被源级 `logo` 模板盖掉。 */
    fun isAddress(logo: String?): Boolean {
        val t = logo?.trim().orEmpty()
        return SCHEMES.any { t.startsWith(it, ignoreCase = true) } || (t.startsWith("/") && !t.startsWith("//"))
    }

    /**
     * 明确写出来的台标地址，以列表地址 [base] 为基准补全；像 `cctv1`、`cctv1.png` 这种可能是给源级模板用的短值返回 null，
     * 由调用方决定先套模板还是按 [relative] 找文件。
     */
    fun explicit(base: String, logo: String?): String? {
        val t = logo?.trim()?.takeIf(String::isNotEmpty) ?: return null
        return when {
            SCHEMES.any { t.startsWith(it, ignoreCase = true) } -> t
            t.startsWith("//") -> if (isHttp(base)) UrlResolver.resolve(base, t) else "https:$t"
            t.startsWith("/") -> when {
                DEVICE_PATH.containsMatchIn(t) || LocalFiles.isLocal(base) -> LocalFiles.normalize(t)
                isHttp(base) -> UrlResolver.resolve(base, t)
                else -> null // 写在配置里的频道没有列表地址，看不出是网站路径还是本机路径
            }
            t.startsWith("./") || t.startsWith("../") -> resolve(base, t)
            else -> null
        }
    }

    /** `logo/CCTV1.png`、`logo\CCTV1.png`、`CCTV1.png`：相对列表文件自己的位置；不像文件名的返回 null。 */
    fun relative(base: String, logo: String?): String? {
        val t = logo?.trim()?.replace('\\', '/') ?: return null
        if (!IMAGE.containsMatchIn(t.substringBefore('?')) || ':' in t.substringBefore('/')) return null
        return resolve(base, "./$t")
    }

    private fun resolve(base: String, value: String): String? =
        UrlResolver.resolve(base, value).takeIf { it != value && isAddress(it) }

    private fun isHttp(address: String): Boolean =
        address.startsWith("http://", ignoreCase = true) || address.startsWith("https://", ignoreCase = true)
}
