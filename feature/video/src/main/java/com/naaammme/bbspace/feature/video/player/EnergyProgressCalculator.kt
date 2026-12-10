package com.naaammme.bbspace.feature.video.player

// 二改新增：高能进度条（弹幕密度山脊）核心计算
// 参照 BiliPai PbpProgressPolicy 兜底逻辑：把弹幕出现时间按秒桶聚合，归一化后分级，
// 输出供 Canvas 渲染层直接使用的 ridge 采样点列表。

/** 弹幕密度分级：安静 / 普通 / 高能 */
enum class EnergyDensity {
    QUIET,
    NORMAL,
    HOT
}

/** 山脊采样点：fraction=在视频时间轴上的位置(0..1)，intensity=归一化热度(0..1) */
data class EnergyRidgeSample(
    val fraction: Float,
    val intensity: Float,
    val density: EnergyDensity
)

/**
 * 把弹幕出现时间（毫秒）聚合为按 [stepSeconds] 秒分桶的计数曲线。
 * 桶大小按视频时长自适应，目标约 240 个采样点（2-10 秒一桶）。
 */
fun buildDanmakuDensityCounts(
    progressMsList: List<Int>,
    durationMs: Long,
    stepSeconds: Int = ((durationMs / 1000L / 240).coerceIn(2L, 10L)).toInt()
): List<Float> {
    if (durationMs <= 0L || stepSeconds <= 0 || progressMsList.isEmpty()) return emptyList()
    val bucketCount = ((durationMs / 1000L + stepSeconds - 1L) / stepSeconds).toInt().coerceAtLeast(1)
    val counts = FloatArray(bucketCount)
    for (progressMs in progressMsList) {
        if (progressMs < 0) continue
        val index = (progressMs / 1000L / stepSeconds).toInt()
        if (index < bucketCount) counts[index] += 1f
    }
    return counts.toList()
}

/** 按峰值归一化到 0..1，全零时返回全零列表 */
fun normalizeDensityCounts(counts: List<Float>): List<Float> {
    if (counts.isEmpty()) return emptyList()
    val peak = counts.maxOrNull()?.takeIf { it > 0f } ?: return counts.map { 0f }
    return counts.map { (it / peak).coerceIn(0f, 1f) }
}

/** 按归一化热度分级：0.30 以下安静，0.70 以上高能，中间普通 */
fun resolveEnergyDensity(normalizedIntensity: Float): EnergyDensity {
    val value = normalizedIntensity.coerceIn(0f, 1f)
    return when {
        value < 0.30f -> EnergyDensity.QUIET
        value < 0.70f -> EnergyDensity.NORMAL
        else -> EnergyDensity.HOT
    }
}

/**
 * 把归一化后的计数列表转换为 [EnergyRidgeSample] 列表，
 * fraction 按视频总时长映射到 0..1，供渲染层画山脊路径。
 */
fun buildEnergyRidgeSamples(
    normalizedValues: List<Float>,
    durationMs: Long,
    stepSeconds: Int
): List<EnergyRidgeSample> {
    if (durationMs <= 0L || stepSeconds <= 0 || normalizedValues.isEmpty()) return emptyList()
    val stepMs = stepSeconds * 1000L
    return normalizedValues.mapIndexed { index, intensity ->
        EnergyRidgeSample(
            fraction = ((index * stepMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
            intensity = intensity.coerceIn(0f, 1f),
            density = resolveEnergyDensity(intensity)
        )
    }
}
