package com.ertyu.engine

data class ManifestDiff(
    val onlyInA: List<String>,
    val onlyInB: List<String>,
    val different: List<String>,
    val same: Int
)

/** 两份 SHA-256 清单对比 */
object ManifestDiffEngine {
    fun compare(a: List<ManifestEntry>, b: List<ManifestEntry>): ManifestDiff {
        val mapA = a.associateBy { it.path }
        val mapB = b.associateBy { it.path }
        val onlyA = mapA.keys - mapB.keys
        val onlyB = mapB.keys - mapA.keys
        val common = mapA.keys.intersect(mapB.keys)
        val different = common.filter { !mapA[it]!!.hash.equals(mapB[it]!!.hash, true) }.toList()
        return ManifestDiff(onlyA.toList(), onlyB.toList(), different, common.size - different.size)
    }
}
