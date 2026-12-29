package com.qingmiao.jxau.data

/**
 * 智能空教室 2.0（纯 Kotlin，可直接 JVM 单测）：
 * 1. 下课连续空教室推荐：基于已缓存的空教室占用快照，结合当前课表的下一个上课时间点，
 *    推荐「从下课/下节起连续空闲」的教室，优先常用教室、常用楼栋与当前上课同楼栋；
 * 2. 楼栋热力图：按大节（默认 1-2 / 3-4 ... 11-12 节）聚合每个楼栋的空教室比例，
 *    一眼看出哪栋楼哪个时段最空。
 */
data class ContinuousFreeRoom(
    val room: String,
    val building: String,
    val fromPeriod: Int,
    val toPeriod: Int,
    val freePeriods: Int,
    val sameBuildingAsCurrent: Boolean = false,
    val favorite: Boolean = false,
    val reason: String = "",
)

data class HeatmapCell(
    val startPeriod: Int,
    val endPeriod: Int,
    val freeRooms: Int,
    val totalRooms: Int,
) {
    val freeRatio: Double get() = if (totalRooms <= 0) 0.0 else freeRooms.toDouble() / totalRooms
}

data class BuildingHeatmapRow(
    val building: String,
    val totalRooms: Int,
    val cells: List<HeatmapCell>,
) {
    val peakCell: HeatmapCell? get() = cells.maxByOrNull { it.freeRooms }?.takeIf { it.freeRooms > 0 }
}

object SmartClassroom {
    private val naturalRegex = Regex("\\d+")

    private fun naturalCompare(a: String, b: String): Int {
        val ra = naturalRegex.findAll(a).toList()
        val rb = naturalRegex.findAll(b).toList()
        var i = 0
        var j = 0
        var ai = 0
        var bi = 0
        while (i < ra.size && j < rb.size) {
            val preA = a.substring(ai, ra[i].range.first)
            val preB = b.substring(bi, rb[j].range.first)
            if (preA != preB) return preA.compareTo(preB)
            val nA = ra[i].value.toIntOrNull() ?: Int.MAX_VALUE
            val nB = rb[j].value.toIntOrNull() ?: Int.MAX_VALUE
            if (nA != nB) return nA.compareTo(nB)
            ai = ra[i].range.last + 1
            bi = rb[j].range.last + 1
            i++
            j++
        }
        val tailA = a.substring(ai)
        val tailB = b.substring(bi)
        return if (tailA != tailB) tailA.compareTo(tailB) else a.compareTo(b)
    }

    private fun isRoomFree(roomSlots: Map<String, List<ClassroomSlot>>, room: String, day: Int, period: Int, week: Int): Boolean {
        val slots = roomSlots[room] ?: return false
        return slots.none { it.day == day && it.start <= period && it.end >= period && week in it.weeks }
    }

    /** 返回从 [startPeriod] 起连续空闲到第几节；若 startPeriod 本就有课返回 startPeriod - 1；未知教室返回 startPeriod - 1。 */
    fun contiguousFreeEnd(
        roomSlots: Map<String, List<ClassroomSlot>>,
        room: String,
        day: Int,
        startPeriod: Int,
        week: Int,
        maxEnd: Int = 12,
    ): Int {
        if (day !in 1..7 || startPeriod !in 1..12) return startPeriod - 1
        val slots = roomSlots[room] ?: return startPeriod - 1
        var end = startPeriod - 1
        for (p in startPeriod..maxEnd.coerceIn(startPeriod, 12)) {
            val free = slots.none { it.day == day && it.start <= p && it.end >= p && week in it.weeks }
            if (!free) break
            end = p
        }
        return end
    }

    /**
     * 推荐从目标起始节次（PeriodState.targetStartPeriod）起连续空闲的教室。
     * @param state 当前周期状态（含 effectiveDay / week / targetStartPeriod / currentCourses / nextCourses）
     * @param roomSlots 已缓存的全量教室占用（ClassroomCacheStore.roomSlots）
     * @param roomBuildings 教室 -> 楼栋映射
     */
    fun recommendContinuous(
        state: CurrentClassEngine.PeriodState,
        roomSlots: Map<String, List<ClassroomSlot>>,
        roomBuildings: Map<String, String>,
        favoriteBuildings: List<String> = emptyList(),
        favoriteRooms: List<String> = emptyList(),
        allCourses: List<Course> = emptyList(),
        maxEnd: Int = 12,
        limit: Int = 12,
    ): List<ContinuousFreeRoom> {
        if (roomSlots.isEmpty() || state.effectiveDay !in 1..7) return emptyList()
        val start = state.targetStartPeriod.coerceIn(1, 12)
        val day = state.effectiveDay
        val week = state.week
        val treeNodes = roomBuildings.values.distinct()
        // 个人课表上从 start 起的下一节有课时间点，避免推荐到上课时间
        val sourceCourses = if (allCourses.isNotEmpty()) allCourses else (state.currentCourses + state.nextCourses)
        val dayCourses = sourceCourses
            .distinctBy { it.id }
            .filter { it.day == day && it.activeIn(week) }
        val nextCourseStart = dayCourses.filter { it.start >= start }.minOfOrNull { it.start }
        val windowEnd = if (nextCourseStart != null) minOf(nextCourseStart - 1, maxEnd) else minOf(start + 5, maxEnd)
        if (windowEnd < start) return emptyList()

        val favSet = favoriteRooms.map { it.trim() }.toSet()
        val currentBuilding = state.currentCourses.firstOrNull()?.room
            ?.let { ClassroomLogic.buildingOf(it, treeNodes, roomBuildings) }
            ?.takeIf { it.isNotBlank() }
        val favBuildingRank = favoriteBuildings.withIndex().associate { it.value to it.index }

        val candidates = roomSlots.keys.asSequence()
            .filter { room -> room.isNotBlank() && !(room in treeNodes && room !in roomBuildings) }
            .mapNotNull { room ->
                val end = contiguousFreeEnd(roomSlots, room, day, start, week, windowEnd)
                if (end < start) return@mapNotNull null
                val building = ClassroomLogic.buildingOf(room, treeNodes, roomBuildings)
                val freePeriods = end - start + 1
                val sameBuilding = currentBuilding != null && building == currentBuilding
                val fav = room in favSet
                ContinuousFreeRoom(
                    room = room,
                    building = building,
                    fromPeriod = start,
                    toPeriod = end,
                    freePeriods = freePeriods,
                    sameBuildingAsCurrent = sameBuilding,
                    favorite = fav,
                    reason = buildString {
                        append("第").append(start).append("-").append(end).append("节连续空闲（共").append(freePeriods).append("节）")
                        if (sameBuilding) append(" · 同楼直达")
                        if (fav) append(" · 常用教室")
                    },
                )
            }
            .sortedWith { a, b ->
                when {
                    a.favorite != b.favorite -> if (a.favorite) -1 else 1
                    a.sameBuildingAsCurrent != b.sameBuildingAsCurrent -> if (a.sameBuildingAsCurrent) -1 else 1
                    a.freePeriods.coerceAtMost(4) != b.freePeriods.coerceAtMost(4) -> b.freePeriods.coerceAtMost(4).compareTo(a.freePeriods.coerceAtMost(4))
                    a.freePeriods != b.freePeriods -> b.freePeriods.compareTo(a.freePeriods)
                    else -> {
                        val ra = favBuildingRank[a.building] ?: Int.MAX_VALUE
                        val rb = favBuildingRank[b.building] ?: Int.MAX_VALUE
                        if (ra != rb) ra.compareTo(rb) else naturalCompare(a.room, b.room)
                    }
                }
            }
            .take(limit)
            .toList()
        return candidates
    }

    /**
     * 按楼栋聚合空教室热力图：行 = 楼栋，列 = 大节（默认每 2 节一格）。
     * 每格统计该楼栋在指定周/星期/节次区间完全空闲的教室数。
     */
    fun heatmap(
        roomSlots: Map<String, List<ClassroomSlot>>,
        roomBuildings: Map<String, String>,
        treeNodes: List<String>,
        day: Int,
        week: Int,
        blockSize: Int = 2,
        maxPeriod: Int = 12,
    ): List<BuildingHeatmapRow> {
        if (roomSlots.isEmpty() || day !in 1..7) return emptyList()
        val size = blockSize.coerceIn(1, 4)
        val treeSet = treeNodes.map { it.trim() }.toSet()
        val byBuilding = roomSlots.keys.asSequence()
            .filter { room -> room.isNotBlank() && !(room in treeSet && room !in roomBuildings) }
            .groupBy { room -> ClassroomLogic.buildingOf(room, treeSet + roomBuildings.values, roomBuildings) }
        val blocks = (1..maxPeriod step size).map { s -> s to minOf(s + size - 1, maxPeriod) }
        return byBuilding.map { (building, rooms) ->
            val total = rooms.size
            val cells = blocks.map { (s, e) ->
                val free = rooms.count { room ->
                    (s..e).all { p ->
                        roomSlots[room].orEmpty().none { slot -> slot.day == day && slot.start <= p && slot.end >= p && week in slot.weeks }
                    }
                }
                HeatmapCell(startPeriod = s, endPeriod = e, freeRooms = free, totalRooms = total)
            }
            BuildingHeatmapRow(building = building, totalRooms = total, cells = cells)
        }.sortedWith { a, b -> naturalCompare(a.building, b.building) }
    }

    /** 楼栋内各时段空闲率摘要：找出今天剩余时段中最空的 2 个大节，用于提示文案。 */
    fun bestBlocks(row: BuildingHeatmapRow, fromPeriod: Int = 1, limit: Int = 2): List<HeatmapCell> =
        row.cells.filter { it.endPeriod >= fromPeriod && it.freeRooms > 0 }
            .sortedWith(compareByDescending<HeatmapCell> { it.freeRatio }.thenByDescending { it.freeRooms })
            .take(limit)
}
