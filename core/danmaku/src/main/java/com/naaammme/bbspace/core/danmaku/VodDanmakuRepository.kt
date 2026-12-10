package com.naaammme.bbspace.core.danmaku

import com.bapis.bilibili.community.service.dm.v1.DmSegMobileReply
import com.bapis.bilibili.community.service.dm.v1.DmSegMobileReq
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.settings.DanmakuPrefs
import com.naaammme.bbspace.core.model.DanmakuItem
import com.naaammme.bbspace.core.model.ResolvedVideoIds
import com.naaammme.bbspace.core.model.VodDanmakuRequest
import com.naaammme.bbspace.core.model.VodDanmakuSegment
import com.naaammme.bbspace.core.model.danmakuWindowStartMs
import com.naaammme.bbspace.core.model.toDanmakuWindowId
import com.naaammme.bbspace.infra.grpc.BiliGrpcClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

@Singleton
class VodDanmakuRepository @Inject constructor(
    private val grpcClient: BiliGrpcClient,
    private val danmakuPrefs: DanmakuPrefs
) {

    suspend fun fetchSegment(request: VodDanmakuRequest): VodDanmakuSegment {
        val reply = withContext(Dispatchers.IO) {
            grpcClient.call(
                endpoint = ENDPOINT,
                requestBytes = buildRequest(request).toByteArray(),
                parser = DmSegMobileReply.parser()
            )
        }
        val weightFilterLevel = danmakuPrefs.weightFilterLevel.get()
        return withContext(Dispatchers.Default) {
            mapReply(request, reply, weightFilterLevel)
        }
    }

    private fun buildRequest(request: VodDanmakuRequest): DmSegMobileReq {
        return DmSegMobileReq.newBuilder()
            .setPid(request.ids.aid)
            .setOid(request.ids.cid)
            .setType(TYPE_VIDEO)
            .setSegmentIndex(request.segmentIndex)
            .setTeenagersMode(0)
            .setPs(request.positionMs.coerceAtLeast(0L))
            .setPe(0L)
            .setPullMode(PULL_MODE)
            .setFromScene(FROM_SCENE)
            .setSpmid(SPMID)
            .setContextExt("""{"duration":${request.durationMs.coerceAtLeast(0L)}}""")
            .build()
    }

    // 二改新增：拉取整支视频所有分段弹幕的出现时间（毫秒），供高能进度条构建弹幕密度曲线。
    // 按 6 分钟窗口并发请求，单个分段失败仅跳过该段（不影响其它段），全部为空时返回空列表。
    suspend fun fetchAllProgressMs(
        ids: ResolvedVideoIds,
        durationMs: Long
    ): List<Int> {
        if (!ids.danmakuReady || durationMs <= 0L) return emptyList()
        val windowCount = durationMs.toDanmakuWindowId()
        if (windowCount <= 0L) return emptyList()
        return withContext(Dispatchers.IO) {
            coroutineScope {
                (1L..windowCount).map { windowId ->
                    async {
                        val startMs = danmakuWindowStartMs(windowId)
                        val positionMs = startMs.coerceAtMost((durationMs - 1L).coerceAtLeast(0L))
                        val request = VodDanmakuRequest(
                            ids = ids,
                            positionMs = positionMs,
                            durationMs = durationMs
                        )
                        runCatching { fetchSegment(request) }
                            .getOrNull()
                            ?.items
                            ?.map { it.progressMs }
                            .orEmpty()
                    }
                }.awaitAll().flatten()
            }
        }
    }

    private fun mapReply(
        request: VodDanmakuRequest,
        reply: DmSegMobileReply,
        weightFilterLevel: Int
    ): VodDanmakuSegment {
        val elems = reply.elemsList.asSequence()
            .filter { elem -> elem.weight >= weightFilterLevel }
            .map { elem ->
            DanmakuItem(
                id = elem.id,
                idStr = elem.idStr,
                progressMs = elem.progress,
                mode = elem.mode,
                fontSize = elem.fontsize,
                color = elem.color,
                midHash = elem.midHash,
                content = elem.content,
                createdAtEpochSecond = elem.ctime,
                weight = elem.weight,
                action = elem.action,
                pool = elem.pool,
                attr = elem.attr,
                likeCount = elem.likeCount,
                animation = elem.animation,
                extra = elem.extra,
                colorfulType = elem.colorfulValue,
                type = elem.type,
                oid = elem.oid,
                dmFromType = elem.dmFromValue
            )
        }.toList()

        Logger.d(TAG) {
            "Loaded danmaku segment aid=${request.ids.aid}, cid=${request.ids.cid}, segment=${request.segmentIndex}, elems=${elems.size}"
        }

        return VodDanmakuSegment(
            request = request,
            items = elems,
            state = reply.state,
            segmentRules = reply.segmentRulesList,
            colorfulSources = reply.colorfulSrcList.associate { colorful ->
                colorful.typeValue to colorful.src
            },
            contextSrc = reply.contextSrc
        )
    }

    private companion object {
        const val TAG = "VodDanmakuRepo"
        const val ENDPOINT = "bilibili.community.service.dm.v1.DM/DmSegMobile"
        const val TYPE_VIDEO = 1
        const val PULL_MODE = 1
        const val FROM_SCENE = 11
        const val SPMID = "united.player-video-detail.0.0"
    }
}
