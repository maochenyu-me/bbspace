package com.naaammme.bbspace.core.video

import com.naaammme.bbspace.core.common.BiliConstants
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.common.media.httpsImageUrl
import com.naaammme.bbspace.core.model.PopularVideo
import com.naaammme.bbspace.infra.network.BiliRestClient
import com.naaammme.bbspace.infra.network.BiliRestProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

// 二改新增：热门视频仓库，调用 x/web-interface/popular 接口
// 参考实现：BiliPai VideoCatalogRepository.getPopularVideos
@Singleton
class PopularRepository @Inject constructor(
    private val restClient: BiliRestClient
) {
    companion object {
        private const val TAG = "PopularRepository"
        private const val POPULAR_ENDPOINT = "/x/web-interface/popular"
        private const val PAGE_SIZE = 30
    }

    suspend fun fetchPopularPage(page: Int): List<PopularVideo> = withContext(Dispatchers.IO) {
        try {
            val json = restClient.getPlain(
                url = "${BiliConstants.BASE_URL_API}$POPULAR_ENDPOINT",
                params = mapOf(
                    "pn" to page.toString(),
                    "ps" to PAGE_SIZE.toString()
                ),
                profile = BiliRestProfile.APP
            )
            parsePopularList(json)
        } catch (e: Exception) {
            Logger.e(TAG, e) { "加载热门视频失败" }
            throw e
        }
    }

    private fun parsePopularList(json: JSONObject): List<PopularVideo> {
        val data = json.optJSONObject("data") ?: return emptyList()
        val list = data.optJSONArray("list") ?: return emptyList()
        return buildList {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                parseItem(item)?.let(::add)
            }
        }
    }

    private fun parseItem(item: JSONObject): PopularVideo? {
        val aid = item.optLong("aid").takeIf { it > 0L }
            ?: item.optLong("cid").takeIf { it > 0L }
            ?: return null
        val bvid = item.optString("bvid").takeIf { it.isNotBlank() } ?: return null
        val cover = item.optString("pic").httpsImageUrl().takeIf { it.isNotBlank() } ?: return null

        val owner = item.optJSONObject("owner")
        val stat = item.optJSONObject("stat")

        return PopularVideo(
            aid = aid,
            bvid = bvid,
            cid = item.optLong("cid"),
            title = item.optString("title").takeIf { it.isNotBlank() } ?: return null,
            cover = cover,
            duration = item.optInt("duration"),
            pubdate = item.optLong("pubdate"),
            ownerMid = owner?.optLong("mid") ?: 0L,
            ownerName = owner?.optString("name")?.takeIf { it.isNotBlank() } ?: "",
            ownerFace = owner?.optString("face")?.httpsImageUrl()?.takeIf { it.isNotBlank() } ?: "",
            viewCount = stat?.optLong("view") ?: 0L,
            danmakuCount = stat?.optLong("danmaku") ?: 0L,
            tid = item.optInt("tid"),
            tname = item.optString("tname").takeIf { it.isNotBlank() } ?: ""
        )
    }
}
