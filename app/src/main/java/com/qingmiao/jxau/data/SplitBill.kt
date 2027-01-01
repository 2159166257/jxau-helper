package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * 宿舍 AA 分摊（v2.33.0，纯 Kotlin，可单测、可离线）：
 * - 金额全程用「分」（Long）结算，最大余数法保证各人应付之和 100% 等于总额，永不丢分/多分；
 * - 支持均摊、按份数权重（如 A 两份 B 一份）、自定义金额；
 * - 输出最小笔数的清账方案（谁转给谁多少），可一键复制发宿舍群；
 * - 生成 `jxau://split?d=` 分享口令，好友打开直接带入账单草稿。
 */
data class SplitParticipant(
    val name: String,
    /** 权重/份数：均摊时为 1.0；按份数时分摊可用 1.0/2.0/3.0…（正数，上限 999） */
    val weight: Double = 1.0,
) {
    fun toJson(): JSONObject = JSONObject().put("n", name).put("w", weight)

    companion object {
        fun fromJson(o: JSONObject): SplitParticipant? {
            val n = o.optString("n").trim()
            if (n.isEmpty()) return null
            val w = o.optDouble("w", 1.0)
            return SplitParticipant(n.take(20), if (w.isFinite() && w >= 0.1 && w <= 999.0) w else 1.0)
        }
    }
}

data class SplitBill(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    /** 总金额（元），> 0 且 <= 1_000_000 */
    val totalAmount: Double = 0.0,
    /** 付款人姓名（必须出现在 participants 中） */
    val payer: String = "",
    val participants: List<SplitParticipant> = emptyList(),
    /** 可选：自定义每人金额（姓名 → 元）；null/空表示按 weight 自动分摊 */
    val customShares: Map<String, Double>? = null,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val settled: Boolean = false,
) {
    /** 输入合法性校验；返回中文错误信息或 null 表示合法。 */
    fun validate(): String? {
        if (title.trim().length > 60) return "标题最多 60 个字"
        if (!totalAmount.isFinite() || totalAmount <= 0.0) return "总金额需大于 0"
        if (totalAmount > 1_000_000.0) return "总金额过大（上限 100 万元）"
        val names = participants.map { it.name.trim() }
        if (names.any { it.isEmpty() }) return "参与者姓名不能为空"
        if (names.any { it.length > 20 }) return "参与者姓名最多 20 个字"
        if (names.distinct().size != names.size) return "存在重名的参与者，请先区分"
        if (participants.size < 2) return "至少需要 2 位参与者"
        if (participants.size > 50) return "参与者最多 50 位"
        if (participants.any { !it.weight.isFinite() || it.weight < 0.1 || it.weight > 999.0 }) return "分摊份数需在 0.1 ~ 999 之间"
        if (payer.trim().isEmpty() || payer.trim() !in names) return "付款人必须在参与者名单中"
        val custom = customShares
        if (!custom.isNullOrEmpty()) {
            for (name in names) {
                val v = custom[name] ?: return "自定义金额缺少「$name」"
                if (!v.isFinite() || v < 0.0) return "自定义金额需为非负数字"
            }
            val totalCents = toCents(totalAmount)
            val sum = names.sumOf { toCents(custom[it] ?: 0.0) }
            if (abs(sum - totalCents) > 1) return "自定义金额之和需等于总金额（当前差 ${"%.2f".format(abs(sum - totalCents) / 100.0)} 元）"
        }
        return null
    }

    /**
     * 各人应承担金额（分）。优先使用合法 customShares，否则按 weight 用最大余数法分配。
     * 返回列表与 participants 顺序一致，sum == toCents(totalAmount)。
     */
    fun shareCents(): List<Long> {
        val totalCents = toCents(totalAmount).coerceAtLeast(0L)
        val custom = customShares
        if (!custom.isNullOrEmpty()) {
            val cents = participants.map { toCents(custom[it.name] ?: 0.0).coerceAtLeast(0L) }
            val diff = totalCents - cents.sum()
            if (diff == 0L) return cents
            if (diff > 0L) {
                val idx = cents.indices.maxByOrNull { cents[it] } ?: return cents
                return cents.mapIndexed { i, c -> if (i == idx) c + diff else c }
            }
            // diff < 0：从金额最大的依次扣减，兜底精确合计
            val out = cents.toMutableList()
            var remain = -diff
            while (remain > 0L) {
                val idx = out.indices.filter { out[it] > 0L }.maxByOrNull { out[it] } ?: break
                val cut = minOf(out[idx], remain)
                out[idx] -= cut
                remain -= cut
            }
            return out
        }
        val weights = participants.map { it.weight.coerceAtLeast(0.0001) }
        return largestRemainder(totalCents, weights)
    }

    /** 每人应付（元），与 participants 顺序一致。 */
    fun perPerson(): List<Pair<String, Double>> {
        val cents = shareCents()
        return participants.mapIndexed { i, p -> p.name to cents[i] / 100.0 }
    }

    /** 净余额（元）：正数=垫付后应收回，负数=应补给他人；sum 恒等于 0。 */
    fun balancesYuan(): Map<String, Double> {
        val cents = shareCents()
        val paid = toCents(totalAmount)
        val map = LinkedHashMap<String, Long>()
        participants.forEachIndexed { i, p -> map[p.name] = -(cents[i]) }
        map[payer] = (map[payer] ?: 0L) + paid
        return map.mapValues { it.value / 100.0 }
    }

    /** 最小笔数清账方案（元，四舍五入到分）。 */
    fun settlePlan(): List<SplitTransfer> {
        val balances = LinkedHashMap<String, Long>()
        balancesYuan().forEach { (k, v) -> balances[k] = (v * 100).roundToLong() }
        return greedyTransfers(balances)
    }

    /** 复制到宿舍群的清账文本。 */
    fun shareText(): String {
        val sb = StringBuilder()
        sb.append("【宿舍 AA】${title.ifBlank { "共同开销" }} · 共 ${"%.2f".format(totalAmount)} 元（${payer} 垫付）\n")
        perPerson().forEach { (n, v) -> sb.append("· $n 应付 ${"%.2f".format(v)} 元\n") }
        val plan = settlePlan()
        if (plan.isNotEmpty()) {
            sb.append("清账方案（共 ${plan.size} 笔）：\n")
            plan.forEach { sb.append("  ${it.from} → ${it.to} ${"%.2f".format(it.amount)} 元\n") }
        } else {
            sb.append("账目已平，无需转账。\n")
        }
        if (note.isNotBlank()) sb.append("备注：$note\n")
        return sb.toString().trimEnd()
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("totalAmount", totalAmount)
        .put("payer", payer)
        .put("participants", JSONArray().also { arr -> participants.forEach { arr.put(it.toJson()) } })
        .put("note", note)
        .put("timestamp", timestamp)
        .put("settled", settled)
        .also { o ->
            val custom = customShares
            if (!custom.isNullOrEmpty()) {
                val co = JSONObject()
                custom.forEach { (k, v) -> co.put(k, v) }
                o.put("customShares", co)
            }
        }

    /** 生成轻量分享口令：jxau://split?d=<urlencoded base64(json)> */
    fun encodeShareLink(): String {
        val mini = JSONObject()
            .put("t", title.take(60))
            .put("a", totalAmount)
            .put("p", payer)
            .put("n", note.take(120))
            .put("u", JSONArray().also { arr -> participants.forEach { arr.put(it.toJson()) } })
            .apply {
                val cs = customShares
                if (!cs.isNullOrEmpty()) {
                    val co = JSONObject()
                    cs.forEach { (k, v) -> co.put(k, v) }
                    put("c", co)
                }
            }
        val json = mini.toString()
        val b64 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray(Charsets.UTF_8))
        return "$SHARE_PREFIX$b64"
    }

    companion object {
        const val SHARE_PREFIX = "jxau://split?d="
        const val SHARE_PREFIX_SHORT = "HMSPLIT:"

        fun toCents(yuan: Double): Long = (yuan * 100.0).roundToLong()

        /**
         * 最大余数法（Hamilton）：totalCents 按 weights 比例分配为整数分，
         * 每个先取 floor，再把剩余分按小数部分从大到小各 +1（并列按下标稳定排序）。
         * 前提 totalCents >= 0、weights 非空且全为有限正数；不满足时安全返回零或均值。
         */
        fun largestRemainder(totalCents: Long, weights: List<Double>): List<Long> {
            if (weights.isEmpty()) return emptyList()
            val total = totalCents.coerceAtLeast(0L)
            val clean = weights.map { if (it.isFinite() && it > 0.0) it else 0.0 }
            val sum = clean.sum()
            if (sum <= 0.0) {
                // 理论上不会走到（前置校验保证正权重），兜底让首人承担全部，保证总额一致。
                return List(weights.size) { i -> if (i == 0) total else 0L }
            }
            val exact = clean.map { total.toDouble() * it / sum }
            val floors = exact.map { floor(it).toLong().coerceAtLeast(0L) }
            var remainder = total - floors.sum()
            if (remainder <= 0L) return floors
            val order = exact.indices.sortedWith(
                compareByDescending<Int> { exact[it] - floors[it] }.thenBy { it }
            )
            val out = floors.toMutableList()
            var idx = 0
            while (remainder > 0L) {
                out[order[idx % order.size]] += 1L
                remainder -= 1L
                idx += 1
            }
            return out
        }

        /** 贪心最小转账笔数：每次取最大债务人与最大债权人撮合，最多 n-1 笔。 */
        fun greedyTransfers(balancesCents: Map<String, Long>): List<SplitTransfer> {
            val debtors = balancesCents.filter { it.value < 0L }.map { it.key to -it.value }.toMutableList()
            val creditors = balancesCents.filter { it.value > 0L }.map { it.key to it.value }.toMutableList()
            val out = mutableListOf<SplitTransfer>()
            // 过滤掉四舍五入产生的极小残差（<1 分）不会再产生任何转账
            while (debtors.isNotEmpty() && creditors.isNotEmpty()) {
                debtors.sortByDescending { it.second }
                creditors.sortByDescending { it.second }
                val (from, owe) = debtors[0]
                val (to, get) = creditors[0]
                if (owe <= 0L || get <= 0L) break
                val amt = minOf(owe, get)
                out += SplitTransfer(from, to, amt / 100.0)
                if (owe - amt <= 0L) debtors.removeAt(0) else debtors[0] = from to (owe - amt)
                if (get - amt <= 0L) creditors.removeAt(0) else creditors[0] = to to (get - amt)
            }
            return out
        }

        /** 解析 jxau://split?d= 链接或 HMSPLIT: 口令。 */
        fun decodeShare(text: String): SplitBill? {
            val raw = text.trim()
            if (raw.isEmpty()) return null
            var payload = ""
            when {
                raw.contains("jxau://split?") -> {
                    val query = raw.substringAfter("?", "")
                    query.split("&").forEach { kv ->
                        val k = kv.substringBefore("=", "")
                        if (k == "d") payload = kv.substringAfter("=", "")
                    }
                }
                raw.startsWith(SHARE_PREFIX_SHORT) -> payload = raw.removePrefix(SHARE_PREFIX_SHORT)
            }
            if (payload.isBlank()) return null
            return runCatching {
                val decodedUrl = runCatching { URLDecoder.decode(payload, "UTF-8") }.getOrDefault(payload)
                val b64 = decodedUrl.replace(' ', '+')
                val bytes = runCatching { java.util.Base64.getUrlDecoder().decode(b64) }.recoverCatching { java.util.Base64.getDecoder().decode(b64) }.getOrThrow()
                val o = JSONObject(String(bytes, Charsets.UTF_8))
                val arr = o.optJSONArray("u") ?: return null
                val parts = (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { SplitParticipant.fromJson(it) } }
                val customObj = o.optJSONObject("c")
                val customMap = if (customObj != null) {
                    val m = LinkedHashMap<String, Double>()
                    customObj.keys().forEach { k -> m[k] = customObj.optDouble(k, 0.0) }
                    m.toMap()
                } else null
                val bill = SplitBill(
                    title = o.optString("t"),
                    totalAmount = o.optDouble("a", 0.0),
                    payer = o.optString("p"),
                    participants = parts,
                    customShares = customMap,
                    note = o.optString("n"),
                )
                if (bill.validate() != null) null else bill
            }.getOrNull()
        }
    }
}

data class SplitTransfer(val from: String, val to: String, val amount: Double)

/** 独立存储宿舍分摊账单（不进入 PersistedState，避免影响云端合并逻辑）。 */
class SplitBillStore(context: android.content.Context) {
    private val prefs = context.applicationContext.getSharedPreferences("split_bills_v233", android.content.Context.MODE_PRIVATE)

    fun list(): List<SplitBill> {
        val arr = runCatching { JSONArray(prefs.getString("bills", "[]")) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { o ->
                runCatching {
                    val pa = o.optJSONArray("participants") ?: JSONArray()
                    val parts = (0 until pa.length()).mapNotNull { j -> pa.optJSONObject(j)?.let { SplitParticipant.fromJson(it) } }
                    val customObj = o.optJSONObject("customShares")
                    val custom = customObj?.let { co ->
                        if (co.length() == 0) null else co.keys().asSequence().associateWith { k -> co.optDouble(k, 0.0) }
                    }
                    SplitBill(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        title = o.optString("title"),
                        totalAmount = o.optDouble("totalAmount", 0.0),
                        payer = o.optString("payer"),
                        participants = parts,
                        customShares = custom,
                        note = o.optString("note"),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                        settled = o.optBoolean("settled", false),
                    )
                }.getOrNull()
            }
        }.sortedByDescending { it.timestamp }
    }

    fun save(bill: SplitBill): List<SplitBill> {
        val all = list().filterNot { it.id == bill.id } + bill
        val arr = JSONArray()
        all.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("bills", arr.toString()).apply()
        return all.sortedByDescending { it.timestamp }
    }

    fun delete(id: String): List<SplitBill> {
        val all = list().filterNot { it.id == id }
        val arr = JSONArray()
        all.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("bills", arr.toString()).apply()
        return all
    }
}
