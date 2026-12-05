package com.mokidown.novelaiv5.parser

object NaturalSort {
    private val chunkRegex = Regex("""(\d+|\D+)""")

    fun compare(a: String, b: String): Int {
        val partsA = chunkRegex.findAll(a).map { it.value }.toList()
        val partsB = chunkRegex.findAll(b).map { it.value }.toList()
        val count = minOf(partsA.size, partsB.size)
        for (i in 0 until count) {
            val pa = partsA[i]
            val pb = partsB[i]
            val numA = pa.toBigIntegerOrNull()
            val numB = pb.toBigIntegerOrNull()
            val cmp = if (numA != null && numB != null) {
                numA.compareTo(numB)
            } else {
                pa.compareTo(pb, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return partsA.size.compareTo(partsB.size)
    }
}
