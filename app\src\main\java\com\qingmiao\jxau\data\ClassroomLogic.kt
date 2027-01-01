package com.qingmiao.jxau.data

/** 空教室纯函数逻辑：楼栋归并、周次区间校验与目标周占用判断（不依赖 Android API，可直接 JVM 单测）。 */
data class ClassroomEvaluation(
    val checked: Int,
    val rooms: List<ClassroomRoom>,
    val truncated: Boolean,
    val buildings: List<String>,
    val totalMatched: Int = rooms.size,
)

/** v2.33.0：多天连看的一间教室行，freeFlags 与查询日期序列一一对应。 */
data class CrossDayRoomRow(
    val room: String,
    val building: String,
    val freeFlags: List<Boolean>,
    val freeCount: Int,
) {
    val allDaysFree: Boolean get() = freeFlags.isNotEmpty() && freeFlags.all { it }
}

object ClassroomLogic {
    const val MAX_WEEKS = 30

    /**
     * 解析用户输入的周次表达式，严格校验每个片段，避免 "abc" 被静默当成空集而误判全学期无课。
     * 支持：空字符串（null，表示不限制周次）、"6"、"6-10"、"1,3,5-8"、"第6周"。
     * 非法格式返回 null 由调用方用 [parseWeekExpressionResult] 区分；这里用 sealed 结果更明确。
     */
    sealed class WeekParse {
        data class Ok(val weeks: Set<Int>?): WeekParse() // null = 未限制周次（按目标周查询，不在 API 层限制）
        data class Error(val message: String): WeekParse()
    }

    fun parseWeekExpression(raw: String, maxWeek: Int = MAX_WEEKS): WeekParse {
        val cap = maxWeek.coerceIn(1, MAX_WEEKS)
        val t = raw.trim()
        if (t.isEmpty()) return WeekParse.Ok(null)
        val normalized = t.replace('，', ',').replace('、', ',').replace('；', ',').replace(';', ',')
            .replace('－', '-').replace('—', '-').replace('–', '-').replace('~', '-').replace('～', '-')
            .replace("至", "-").replace("第", "").replace("周", "")
            .replace(" ", "").replace("\t", "")
        if (normalized.contains('.')) return WeekParse.Error("周次不能包含小数点，请使用整数周次，例如 6 或 6-10")
        val cleaned = normalized
        if (cleaned.isEmpty()) return WeekParse.Error("周次格式不正确，例如 6 或 6-10")
        val parts = cleaned.split(',')
        if (parts.any { it.isBlank() }) return WeekParse.Error("周次之间请用逗号分隔，不要留空项")
        val out = sortedSetOf<Int>()
        for (rawPart in parts) {
            val odd = rawPart.contains("单")
            val even = rawPart.contains("双")
            if (odd && even) return WeekParse.Error("周次「$rawPart」不能同时指定单周和双周")
            val part = rawPart.replace("单", "").replace("双", "")
            val single = Regex("^\\d{1,2}$").matchEntire(part)
            val range = Regex("^(\\d{1,2})-(\\d{1,2})$").matchEntire(part)
            val step = if (odd || even) 2 else 1
            when {
                single != null -> {
                    val w = part.toInt()
                    if (w !in 1..cap) return WeekParse.Error("周次 $w 超出范围（1–$cap 周）")
                    out += w
                }
                range != null -> {
                    var a = range.groupValues[1].toInt()
                    val b = range.groupValues[2].toInt()
                    if (a !in 1..cap || b !in 1..cap || a > b) {
                        return WeekParse.Error("周次区间 $a-$b 无效（需在 1–$cap 内且起始不大于结束）")
                    }
                    if (odd && a % 2 == 0) a += 1
                    if (even && a % 2 == 1) a += 1
                    var w = a
                    while (w <= b) {
                        if (w in 1..cap) out += w
                        w += step
                    }
                }
                else -> return WeekParse.Error("无法识别周次「$rawPart」，示例：6、6-10、1-16单周、1,3,5-8")
            }
        }
        return WeekParse.Ok(out)
    }

    /** 计算连续周区间：从 startWeek 起连续 span 周，返回起止闭区间（自动限制在学期总周数内）。 */
    fun weekSpanRange(startWeek: Int, span: Int, totalWeeks: Int): Pair<Int, Int> {
        val total = totalWeeks.coerceIn(1, MAX_WEEKS)
        val start = startWeek.coerceIn(1, total)
        val last = (start + span.coerceAtLeast(1) - 1).coerceAtMost(total)
        return start to last
    }

    /**
     * 判断周次设置是否有效并给出提示文案。
     * @param sourceLabel 周次来源描述（如「校历日期推算」「手动指定」）。
     */
    fun weekCheckMessage(startWeek: Int, endWeek: Int, totalWeeks: Int, sourceLabel: String): String {
        val total = totalWeeks.coerceIn(1, MAX_WEEKS)
        return if (startWeek == endWeek) {
            "第 $startWeek 周 · $sourceLabel"
        } else {
            "第 $startWeek–$endWeek 周均空闲 · $sourceLabel（需整段无课才列入）"
        }
    }

    /**
     * 推断教室所属楼栋：优先匹配教室树叶子/节点中最长的名称前缀，其次取教室号前的非数字前缀。
     * 例如 教一楼101 -> 教一楼；A101 -> A；北区1栋302 若无树节点则 -> 北区。
     */
    private fun isCjk(c: Char): Boolean = c.code in 0x4E00..0x9FFF

    private val buildingSuffixes = listOf("中心", "楼", "馆", "栋", "区", "厅", "场")

    fun buildingOf(roomName: String, treeNodes: Collection<String> = emptyList(), roomBuildings: Map<String, String> = emptyMap()): String {
        val name = roomName.trim()
        if (name.isEmpty()) return ""
        roomBuildings[name]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        // 「北区1栋302」这类带栋号的名称，优先保留到「栋」
        Regex("^(.+?\\d+栋)").find(name)?.let { return it.groupValues[1].trim() }
        // 匹配完整树节点前缀：其后紧跟数字/字母，或节点本身以楼栋后缀结尾
        val prefix = treeNodes
            .asSequence()
            .map { it.trim() }
            .filter { t ->
                t.isNotEmpty() && name.startsWith(t) && (
                    t == name || buildingSuffixes.any { t.endsWith(it) } ||
                        (name.length > t.length && !isCjk(name[t.length]))
                )
            }
            .maxByOrNull { it.length }
        if (prefix != null) return prefix
        val m = Regex("^(.+?)(?=\\d)").find(name)
        val cleanHead = m?.groupValues?.get(1)?.trim()?.trimEnd('-', '－', '#', '号')?.trim().orEmpty()
        return cleanHead.ifEmpty { name }
    }

    fun matchesBuilding(roomName: String, treeNodes: Collection<String>, building: String, roomBuildings: Map<String, String> = emptyMap()): Boolean {
        if (building.isBlank()) return true
        return buildingOf(roomName, treeNodes, roomBuildings) == building || roomName.startsWith(building)
    }

    /** 根据用户选择的楼栋过滤教室树节点；若无节点匹配则回退全部，避免漏查。 */
    fun selectTreeNodes(treeNodes: List<String>, selectedBuildings: Set<String>, roomBuildings: Map<String, String> = emptyMap()): List<String> {
        val wanted = selectedBuildings.filter { it.isNotBlank() }.toSet()
        if (wanted.isEmpty()) return treeNodes
        val matched = treeNodes.filter { node ->
            node in wanted || wanted.any { b -> matchesBuilding(node, treeNodes, b, roomBuildings) || node.startsWith(b) || b.startsWith(node) }
        }
        return matched.ifEmpty { treeNodes }
    }

    /** 自然排序（数字按数值比较，"A2" 排在 "A10" 前）。 */
    private fun naturalCompare(a: String, b: String): Int {
        val ra = Regex("\\d+").findAll(a).toList()
        val rb = Regex("\\d+").findAll(b).toList()
        var i = 0
        var j = 0
        var ai = 0
        var bi = 0
        while (i < ra.size && j < rb.size) {
            val preA = a.substring(ai, ra[i].range.first)
            val preB = b.substring(bi, rb[j].range.first)
            if (preA != preB) return preA.compareTo(preB)
            val nA = ra[i].value.toLongOrNull() ?: Long.MAX_VALUE
            val nB = rb[j].value.toLongOrNull() ?: Long.MAX_VALUE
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

    fun sortBuildings(buildings: Collection<String>, favorites: List<String>): List<String> {
        val set = LinkedHashSet(buildings.filter { it.isNotBlank() })
        val favOrdered = favorites.filter { it in set }
        val rest = set.filterNot { it in favorites.toSet() }.sortedWith(::naturalCompare)
        return favOrdered + rest
    }

    /**
     * 汇总教室占用并计算目标周/周区间是否空闲。
     * 规则：仅当目标星期、节次在 targetWeeks 的每一周都没有课程时才算空教室（宁缺毋滥）。
     * maxRooms 只限制最终输出数量，绝不在楼栋筛选前截断导致漏楼。
     */
    fun evaluate(
        roomSlots: Map<String, List<ClassroomSlot>>,
        treeNodes: List<String>,
        day: Int,
        start: Int,
        end: Int,
        targetWeeks: Set<Int>,
        selectedBuildings: Set<String> = emptySet(),
        favoritesBuildings: List<String> = emptyList(),
        maxRooms: Int = 500,
        naturalSorter: Comparator<String> = Comparator { a, b -> naturalCompare(a, b) },
        roomBuildings: Map<String, String> = emptyMap(),
        allBuildings: Collection<String> = emptyList(),
    ): ClassroomEvaluation {
        require(day in 1..7) { "星期需在 1–7 之间" }
        require(start in 1..12 && end in start..12) { "节次范围无效" }
        val treeSet = treeNodes.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val relevant = roomSlots.filterKeys { name ->
            val clean = name.trim()
            val isTreeParent = clean in treeSet && clean !in roomBuildings
            clean.isNotEmpty() && !isTreeParent &&
                (selectedBuildings.isEmpty() || selectedBuildings.any { b -> matchesBuilding(clean, treeNodes, b, roomBuildings) })
        }
        val ordered = relevant.keys.sortedWith(naturalSorter)
        // 占用判定覆盖全部匹配教室，maxRooms 只用于界面展示截断标记，防止收藏教室因排序靠后被漏算
        val rooms = ordered.map { name ->
            val slots = roomSlots[name].orEmpty()
            val occupied = slots.any { slot ->
                slot.day == day && slot.start <= end && slot.end >= start &&
                    (targetWeeks.isEmpty() || slot.weeks.any { it in targetWeeks })
            }
            ClassroomRoom(name, occupied, buildingOf(name, treeNodes, roomBuildings))
        }
        val derivedBuildings = roomSlots.keys
            .filter { name -> val c = name.trim(); c.isNotEmpty() && !(c in treeSet && c !in roomBuildings) }
            .map { buildingOf(it, treeNodes, roomBuildings) }
        val allBuildingsUnion = (allBuildings + derivedBuildings).filter { it.isNotBlank() }
        return ClassroomEvaluation(
            checked = rooms.size,
            rooms = rooms,
            truncated = rooms.size > maxRooms.coerceAtLeast(1),
            buildings = sortBuildings(allBuildingsUnion, favoritesBuildings),
            totalMatched = rooms.size,
        )
    }

    /** 对空教室列表排序：收藏教室置顶（按收藏顺序），其次按收藏楼栋顺序归组，其余保持传入顺序。 */
    fun orderEmptyRooms(empty: List<String>, favoriteRooms: List<String>, favoriteBuildings: List<String>, roomBuildings: Map<String, String> = emptyMap()): List<String> {
        val favSet = favoriteRooms.toSet()
        val used = HashSet<String>()
        val out = ArrayList<String>(empty.size)
        for (r in favoriteRooms) if (r in empty && used.add(r)) out += r
        for (b in favoriteBuildings) {
            for (r in empty) {
                val belongs = r.startsWith(b) || roomBuildings[r] == b
                if (r !in favSet && r !in used && belongs) {
                    used.add(r)
                    out += r
                }
            }
        }
        for (r in empty) if (used.add(r)) out += r
        return out
    }

    /**
     * 把每天各自的空教室列表合成「教室 × 日期」矩阵：
     * 空闲天数多的排前面；同空闲天数时按 orderEmptyRooms（收藏教室/收藏楼栋优先、自然排序）排列。
     */
    fun crossDayRoomRows(
        perDayEmptyRooms: List<List<String>>,
        roomBuildings: Map<String, String> = emptyMap(),
        favoriteRooms: List<String> = emptyList(),
        favoriteBuildings: List<String> = emptyList(),
    ): List<CrossDayRoomRow> {
        val days = perDayEmptyRooms.size
        if (days == 0) return emptyList()
        val cols: List<Set<String>> = perDayEmptyRooms.map { it.toSet() }
        val allRooms = LinkedHashSet<String>()
        perDayEmptyRooms.forEach { allRooms.addAll(it) }
        val preferredOrder = orderEmptyRooms(allRooms.toList(), favoriteRooms, favoriteBuildings, roomBuildings)
        val rank = HashMap<String, Int>(preferredOrder.size * 2)
        preferredOrder.forEachIndexed { idx, r -> rank[r] = idx }
        val rows = ArrayList<CrossDayRoomRow>(allRooms.size)
        for (r in allRooms) {
            val flags = cols.map { r in it }
            val free = flags.count { it }
            rows += CrossDayRoomRow(r, roomBuildings[r].orEmpty(), flags, free)
        }
        return rows.sortedWith(compareByDescending<CrossDayRoomRow> { it.freeCount }.thenBy { rank[it.room] ?: Int.MAX_VALUE })
    }

    /** 多天连看的「交集」：所选所有日期该时段都无课的教室，按 orderEmptyRooms 排序。 */
    fun crossDayIntersection(rows: List<CrossDayRoomRow>, favoriteRooms: List<String> = emptyList(), favoriteBuildings: List<String> = emptyList(), roomBuildings: Map<String, String> = emptyMap()): List<String> {
        if (rows.isEmpty()) return emptyList()
        val days = rows.first().freeFlags.size
        if (days == 0) return emptyList()
        return orderEmptyRooms(rows.filter { it.allDaysFree }.map { it.room }, favoriteRooms, favoriteBuildings, roomBuildings)
    }
}
