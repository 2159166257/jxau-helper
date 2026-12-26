package com.qingmiao.jxau.data

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryContractTest {

    private fun <T> withServer(block: suspend (MockWebServer) -> T): T {
        val server = MockWebServer()
        server.start()
        try {
            return runBlocking { block(server) }
        } finally {
            server.shutdown()
        }
    }

    private fun json(body: String, code: Int = 200): MockResponse =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json; charset=utf-8").setBody(body)

    @Test
    fun search_sendsGroupCodeHeaderAndParsesRealShapedResult() = withServer { server ->
        server.enqueue(
            json(
                """
                {"success":true,"errCode":200,"data":{"numFound":41,"searchResult":[
                  {"recordId":725179,"title":"活着 : 余华作品","author":"<b>余华</b>","publisher":"作家出版社","publishYear":"2012",
                   "isbn":"978-7-5063-6543-1","callNo":["I247.57/6788"],"callNoOne":"I247.57/6788","physicalCount":5,"onShelfCountI":3,
                   "adstract":"这是一本<em>经典</em>小说&nbsp;","docName":"图书"},
                  {"recordId":725180,"title":"无索书号书目","author":"某作者","callNo":null,"callNoOne":"TP312/123",
                   "physicalCount":0,"onShelfCountI":null,"docName":"图书"}
                ]}}
                """.trimIndent()
            )
        )
        val api = LibraryApi(baseUrl = server.url("/").toString().trimEnd('/'))
        val result = api.search("活着", LibraryBookQuery.FIELD_KEYWORD, page = 1, rows = 20)

        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/find/unify/search", req.path)
        assertEquals("200446", req.getHeader("groupCode"))
        assertEquals("", req.getHeader("mappingPath"))
        val body = JSONObject(req.body.readUtf8())
        assertEquals("keyWord", body.getString("searchField"))
        assertEquals("活着", body.getString("searchFieldContent"))
        assertEquals(1, body.getInt("page"))
        assertEquals(20, body.getInt("rows"))

        assertEquals(41, result.numFound)
        assertEquals(2, result.books.size)
        val first = result.books[0]
        assertEquals("725179", first.recordId)
        assertEquals("余华", first.author)
        assertEquals(listOf("I247.57/6788"), first.callNos)
        assertEquals(5, first.totalCount)
        assertEquals(3, first.onShelfCount)
        assertEquals("这是一本经典小说", first.summary)
        assertTrue(first.hasCopies)
        assertEquals("TP312/123", result.books[1].callNo)
        assertFalse(result.books[1].hasCopies)
    }

    @Test
    fun search_throwsReadableErrorWhenUpstreamReturnsFailureEnvelope() = withServer { server ->
        server.enqueue(json("""{"success":false,"message":"系统访问中断，请稍后再试！","errCode":9999,"data":null}"""))
        val api = LibraryApi(baseUrl = server.url("/").toString().trimEnd('/'))
        try {
            api.search("测试")
            throw AssertionError("expected LibraryApiException")
        } catch (e: LibraryApiException) {
            assertTrue(e.message!!.contains("系统访问中断"))
        }
    }

    @Test
    fun holdings_parsesCurrentLocationAndDueDate_andHandlesNoCopyRecordGracefully() = withServer { server ->
        server.enqueue(
            json(
                """
                {"success":true,"errCode":200,"data":{"totalCount":2,"list":[
                  {"itemId":"101","callNo":"I247.57/6788","locationName":"三楼A区(I类)","curLocationName":"一楼C区(密集书库)",
                   "processType":"在架","processTypeCode":"411","itemPolicyName":"普通"},
                  {"itemId":"102","callNo":"I247.57/6788","locationName":"三楼A区(I类)","curLocationName":null,
                   "processType":"借出-应还日期:2027-02-16","processTypeCode":"412","itemPolicyName":"普通"}
                ]}}
                """.trimIndent()
            )
        )
        val api = LibraryApi(baseUrl = server.url("/").toString().trimEnd('/'))
        val list = api.holdings("773094")
        assertEquals(2, list.size)
        assertEquals("一楼C区(密集书库)", list[0].effectiveLocation)
        assertTrue(list[0].isAvailable)
        assertEquals("三楼A区(I类)", list[1].effectiveLocation)
        assertFalse(list[1].isAvailable)
        assertEquals("2027-02-16", list[1].dueDate)

        val summaries = LibraryLogic.summarizeLocations(list)
        assertEquals(2, summaries.size)
        assertTrue(summaries[0].available >= summaries[1].available)

        // 无纸本复本的上游返回 errCode=9999 + data:null，应视为空馆藏而不是报错
        server.enqueue(json("""{"success":false,"message":"系统访问中断，请稍后再试！","errCode":9999,"data":null}"""))
        assertTrue(api.holdings("999999").isEmpty())
        server.enqueue(json("""{"success":false,"message":"系统访问中断，请稍后再试！","errCode":9999,"data":null}"""))
        assertTrue(api.holdings("999999", expectedTotal = 0).isEmpty())
    }

    @Test
    fun detail_combinesHoldingsAndBibliographicMeta() = withServer { server ->
        server.enqueue(
            json(
                """
                {"success":true,"errCode":200,"data":{"totalCount":1,"list":[
                  {"itemId":"201","callNo":"O13/45","locationName":"三楼B区(O类)","processType":"在架","processTypeCode":"411","itemPolicyName":"普通"}
                ]}}
                """.trimIndent()
            )
        )
        server.enqueue(
            json(
                """
                {"success":true,"errCode":200,"data":{
                  "baseMarcInfoDto":{"title":"高等数学","cleanAuthor":"同济大学数学系","publisher":"高等教育出版社","publishYear":"2014","isbn":"9787040396638"},
                  "bean2List":[
                    {"key":"cnb04","description":"出版发行项","fieldVal":"北京:<a>高等教育出版社</a>,2014"},
                    {"key":"cnb17","description":"载体形态项","fieldVal":"500页;26cm"},
                    {"key":"cnb29","description":"主题词","fieldVal":"高等数学; 微积分"}
                  ]
                }}
                """.trimIndent()
            )
        )
        val api = LibraryApi(baseUrl = server.url("/").toString().trimEnd('/'))
        val seed = LibraryBook(recordId = "12345", title = "高等数学", callNo = "O13/45")
        val d = api.detail(seed)

        assertEquals(2, server.requestCount)
        val holdingsReq = server.takeRequest()
        assertEquals("/find/physical/groupitems", holdingsReq.path)
        val detailReq = server.takeRequest()
        assertEquals("GET", detailReq.method)
        assertTrue(detailReq.path!!.startsWith("/find/searchResultDetail/getDetail?recordId=12345"))

        assertEquals("同济大学数学系", d.book.author)
        assertEquals("高等教育出版社", d.book.publisher)
        assertEquals("2014", d.book.publishYear)
        assertEquals(1, d.totalCount)
        assertEquals(1, d.onShelfCount)
        assertEquals(1, d.locationSummaries.size)
        assertEquals("三楼B区(O类)", d.locationSummaries[0].location)
        assertEquals("北京:高等教育出版社,2014", d.publisherInfo)
        assertEquals("500页;26cm", d.physicalDesc)
        assertEquals(listOf("高等数学", "微积分"), d.subjects)

        val todoTitle = LibraryLogic.buildFindTodoTitle(d.book, d.holdings.first())
        assertTrue(todoTitle.contains("高等数学"))
        assertTrue(todoTitle.contains("O13/45"))

        val restored = LibraryBook.fromJson(d.book.toJson())
        assertEquals(d.book, restored)
    }

    @Test
    fun search_rejectsHttpServerFailure() = withServer { server ->
        server.enqueue(MockResponse().setResponseCode(503).setBody("Service Unavailable"))
        val api = LibraryApi(baseUrl = server.url("/").toString().trimEnd('/'))
        try {
            api.search("活着")
            throw AssertionError("expected LibraryApiException")
        } catch (e: LibraryApiException) {
            assertTrue(e.message!!.contains("503"))
        }
    }
}
