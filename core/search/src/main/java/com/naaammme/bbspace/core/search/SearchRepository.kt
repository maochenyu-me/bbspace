package com.naaammme.bbspace.core.search

import android.content.Context
import androidx.room.Room
import com.bapis.bilibili.pagination.Pagination
import com.bapis.bilibili.polymer.app.search.v1.FilterEntries
import com.bapis.bilibili.polymer.app.search.v1.FeedbackItem
import com.bapis.bilibili.polymer.app.search.v1.FeedbackSection
import com.bapis.bilibili.polymer.app.search.v1.FilterValue
import com.bapis.bilibili.polymer.app.search.v1.Item
import com.bapis.bilibili.polymer.app.search.v1.SearchAllRequest
import com.bapis.bilibili.polymer.app.search.v1.SearchAllResponse
import com.bapis.bilibili.polymer.app.search.v1.Sort
import com.naaammme.bbspace.core.common.BiliConstants
import com.naaammme.bbspace.core.common.media.httpsImageUrl
import com.naaammme.bbspace.core.model.HotSearchItem
import com.naaammme.bbspace.core.model.SearchFeedbackItem as SearchFdItem
import com.naaammme.bbspace.core.model.SearchFeedbackSec
import com.naaammme.bbspace.core.model.SearchFilter
import com.naaammme.bbspace.core.model.SearchHistoryOrder
import com.naaammme.bbspace.core.model.SearchOp
import com.naaammme.bbspace.core.model.SearchOrder
import com.naaammme.bbspace.core.model.SearchPage
import com.naaammme.bbspace.core.model.SearchReq
import com.naaammme.bbspace.core.model.SearchAuthor
import com.naaammme.bbspace.core.model.SearchVideo
import com.naaammme.bbspace.core.model.VideoTarget
import com.naaammme.bbspace.core.model.VideoTargetTool
import com.naaammme.bbspace.infra.grpc.BiliGrpcClient
import com.naaammme.bbspace.infra.network.BiliRestClient
import com.naaammme.bbspace.infra.network.BiliRestProfile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class SearchRepository @Inject constructor(
    private val grpcClient: BiliGrpcClient,
    private val restClient: BiliRestClient,
    private val searchHistoryDao: SearchHistoryDao
) {

    suspend fun search(req: SearchReq): SearchPage {
        val reqBody = SearchAllRequest.newBuilder()
            .setKeyword(req.keyword)
            .setOrder(req.order.toProto())
            .setTidList(req.filterMap[CATEGORY_KEY].orEmpty())
            .setDurationList(req.filterMap[DURATION_KEY].orEmpty())
            .setFromSource(FROM_SOURCE)
            .setLocalTime(localTime())
            .setPagination(
                Pagination.newBuilder()
                    .setPageSize(PAGE_SIZE)
                    .setNext(req.next)
                    .build()
            )
            .setUserAct(USER_ACT)
            .setPubTimeBeginS(req.time.beginS)
            .setPubTimeEndS(req.time.endS)
            .build()
            .toBuilder()

        if (req.filterMap.isNotEmpty()) {
            reqBody.putAllFilterMap(req.filterMap)
        }

        val resp = grpcClient.call(
            endpoint = ENDPOINT,
            requestBytes = reqBody.build().toByteArray(),
            parser = SearchAllResponse.parser()
        )

        val authors = mutableListOf<SearchAuthor>()
        val videos = mutableListOf<SearchVideo>()
        for (item in resp.itemList) {
            mapAuthor(item)?.let(authors::add)
            mapVideo(item, resp.trackid)?.let(videos::add)
        }

        return SearchPage(
            keyword = resp.keyword.ifBlank { req.keyword },
            authors = authors,
            videos = videos,
            next = resp.pagination.next,
            filters = resp.searchFilter.filterEntriesList.mapNotNull(::mapFilter)
        )
    }

    suspend fun recordHistory(keyword: String) {
        val query = keyword.trim()
        if (query.isBlank()) return
        searchHistoryDao.record(
            keyword = query,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteHistory(keyword: String) {
        val query = keyword.trim()
        if (query.isBlank()) return
        searchHistoryDao.deleteByKeyword(query)
    }

    /**
     * 清空全部搜索历史
     */
    suspend fun clearHistory() {
        searchHistoryDao.clearAll()
    }

    /**
     * 获取 B 站热搜榜单
     *
     * 走公开 hotword 接口，无需 WBI 签名
     * 返回按接口顺序排列的词条，[HotSearchItem.rank] 从 1 开始
     */
    suspend fun fetchHotSearch(limit: Int = DEFAULT_HOT_LIMIT): List<HotSearchItem> =
        withContext(Dispatchers.IO) {
            val json = restClient.getPlain(
                url = "${BiliConstants.BASE_URL_API}$HOTWORD_ENDPOINT",
                params = buildMap { put("limit", limit.toString()) },
                profile = BiliRestProfile.APP
            )
            parseHotSearch(json)
        }

    private fun parseHotSearch(json: JSONObject): List<HotSearchItem> {
        // hotword 接口的 list 字段直接在顶层，兼容部分版本包一层 data 的写法
        val list = json.optJSONArray("list")
            ?: json.optJSONObject("data")?.optJSONArray("list")
            ?: return emptyList()
        return parseHotList(list)
    }

    private fun parseHotList(arr: JSONArray): List<HotSearchItem> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val keyword = obj.optString("keyword").trim()
                if (keyword.isBlank()) continue
                add(
                    HotSearchItem(
                        keyword = keyword,
                        showName = obj.optString("show_name").trim(),
                        icon = obj.optString("icon").trim(),
                        showLiveIcon = obj.optBoolean("show_live_icon", false),
                        recommendReason = obj.optString("recommend_reason").trim(),
                        rank = i + 1
                    )
                )
            }
        }
    }

    fun observeHistory(
        order: SearchHistoryOrder
    ): Flow<List<String>> {
        val source = when (order) {
            SearchHistoryOrder.TIME -> searchHistoryDao.observeTopKeywordsByTime()
            SearchHistoryOrder.HOT -> searchHistoryDao.observeTopKeywordsByHot()
        }
        return source.map { list -> list.filter { it.isNotBlank() } }
    }

    private fun mapVideo(
        item: Item,
        pageTrackId: String
    ): SearchVideo? {
        if (item.cardItemCase != Item.CardItemCase.AV) return null
        val av = item.av
        val aid = item.param.toLongOrNull() ?: VideoTargetTool.aid(item.uri) ?: return null
        val cid = VideoTargetTool.cid(item.uri)
            ?: av.share.video.cid.takeIf { it > 0L }
            ?: return null
        val target = VideoTarget.Ugc(
            aid = aid,
            cid = cid,
            bvid = VideoTargetTool.bvid(item.uri),
            src = VideoTargetTool.search(
                uri = item.uri,
                fallbackTrackId = pageTrackId
            )
        )
        return SearchVideo(
            aid = aid,
            cid = cid,
            target = target,
            title = av.title,
            cover = av.cover.httpsImageUrl(),
            author = av.author,
            duration = av.duration,
            viewText = av.viewContent.ifBlank { av.play.toString() },
            danmakuText = av.danmaku.toString(),
            publishTimeText = av.showCardDesc2.removePrefix("· ").takeIf(String::isNotBlank),
            reason = av.takeIf { it.hasRcmdReason() }?.rcmdReason?.content?.takeIf(String::isNotBlank),
            feedbacks = av.feedback.sectionsList.mapNotNull(::mapFeedbackSec)
        )
    }

    private fun mapAuthor(item: Item): SearchAuthor? {
        if (item.cardItemCase != Item.CardItemCase.AUTHOR_NEW) return null
        val author = item.authorNew
        val mid = author.mid.takeIf { it > 0L }
            ?: item.param.toLongOrNull()
            ?: return null
        val name = author.title.ifBlank { return null }
        return SearchAuthor(
            mid = mid,
            name = name.replace("<em class=\"keyword\">", "").replace("</em>", ""),
            avatar = author.cover.httpsImageUrl().takeIf(String::isNotBlank),
            sign = author.sign.takeIf(String::isNotBlank),
            fansText = author.fans.toString(),
            archivesText = author.archives.toString(),
            level = author.level
        )
    }

    private fun mapFeedbackSec(sec: FeedbackSection): SearchFeedbackSec? {
        val items = sec.itemsList.mapNotNull(::mapFeedbackItem)
        if (items.isEmpty()) return null
        return SearchFeedbackSec(
            title = sec.title,
            type = sec.type,
            items = items
        )
    }

    private fun mapFeedbackItem(item: FeedbackItem): SearchFdItem? {
        val text = item.text.ifBlank { return null }
        return SearchFdItem(
            id = item.id,
            text = text
        )
    }

    private fun mapFilter(entry: FilterEntries): SearchFilter? {
        val key = entry.filterType.ifBlank { return null }
        val ops = entry.valuesList.mapNotNull(::mapOp)
        if (ops.isEmpty()) return null
        return SearchFilter(
            key = key,
            title = entry.title.ifBlank { key },
            ops = ops,
            single = entry.singleSelect
        )
    }

    private fun mapOp(value: FilterValue): SearchOp? {
        val param = when (value.filterParamCase) {
            FilterValue.FilterParamCase.PARAM -> value.param
            FilterValue.FilterParamCase.SORT -> value.sort.toString()
            FilterValue.FilterParamCase.USER_SORT -> value.userSort.toString()
            FilterValue.FilterParamCase.CATEGORY_SORT -> value.categorySort.toString()
            else -> ""
        }
        if (param.isBlank()) return null
        return SearchOp(
            label = value.value.ifBlank { param },
            param = param,
            isDefault = value.subModuleForNeuron.equals(DEFAULT_SUB, ignoreCase = true)
        )
    }

    private fun SearchOrder.toProto(): Sort {
        return when (this) {
            SearchOrder.DEFAULT -> Sort.SORT_DEFAULT
            SearchOrder.VIEW -> Sort.SORT_VIEW_COUNT
            SearchOrder.PUBDATE -> Sort.SORT_PUBLISH_TIME
            SearchOrder.DANMAKU -> Sort.SORT_DANMAKU_COUNT
        }
    }

    private fun localTime(): Int {
        return TimeZone.getDefault().rawOffset / 3_600_000
    }

    private companion object {
        const val ENDPOINT = "bilibili.polymer.app.search.v1.Search/SearchAll"
        const val FROM_SOURCE = "app_search"
        const val PAGE_SIZE = 20
        const val USER_ACT = "{\"act_seq\":[]}"
        const val DEFAULT_SUB = "default"
        const val CATEGORY_KEY = "category"
        const val DURATION_KEY = "duration"

        // 二改新增：热搜接口端点与默认数量
        const val HOTWORD_ENDPOINT = "/main/hotword"
        const val DEFAULT_HOT_LIMIT = 30
    }
}

@Module
@InstallIn(SingletonComponent::class)
object SearchModule {
    @Provides
    @Singleton
    fun provideSearchHistoryDb(
        @ApplicationContext context: Context
    ): SearchHistoryDb {
        return Room.databaseBuilder(
            context,
            SearchHistoryDb::class.java,
            "search_history.db"
        ).build()
    }

    @Provides
    fun provideSearchHistoryDao(db: SearchHistoryDb): SearchHistoryDao {
        return db.dao()
    }
}
