package com.okbk.duallive

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteMetadataTest {
    @Test fun legacyLabelsRemainAndNeverBecomeStreamerNames() {
        val legacy = """[
            {"id":"DOUYIN:98765","platform":"DOUYIN","room":"98765","label":"旧主播：旧标题…"},
            {"id":"HUYA:12345","platform":"HUYA","room":"12345","label":"12345"}
        ]"""
        val rooms = FavoriteJson.decode(legacy)
        assertEquals("DOUYIN:98765", rooms.first().id)
        assertEquals("旧主播：旧标题…", rooms.first().label)
        assertEquals("旧主播：旧标题…", rooms.first().streamTitle)
        assertNull(rooms.first().streamerName)
        assertNull(rooms.last().streamTitle)
        assertEquals(rooms, FavoriteJson.decode(FavoriteJson.encode(rooms)))
    }

    @Test fun persistenceSeparatesStreamerNameAndTitleAndDoesNotLoseEitherOnMissingFields() {
        val favorite = FavoriteRoom("BILIBILI:42", "BILIBILI", "42", "42")
            .withMetadata(RoomMetadata("主播昵称", "某场直播的标题"))
            .withMetadata(RoomMetadata(streamTitle = "新的标题"))
            .withMetadata(RoomMetadata())
        val restored = FavoriteJson.decode(FavoriteJson.encode(listOf(favorite))).single()
        assertEquals("主播昵称", restored.streamerName)
        assertEquals("新的标题", restored.streamTitle)
        assertEquals("42", restored.label)
    }

    @Test fun douyuDecodesRoomOwnerFromFlightDataInsteadOfHtmlTitle() {
        val roomChunk = """c:{"room":{"room_id":42,"owner_name":"玩机器丶Machine","room_name":"直播间 42"}}"""
        val page = "<title>页面标题</title><script>self.__next_f.push([1," + JSONObject.quote(roomChunk) + "])</script>"
        assertEquals(RoomMetadata("玩机器丶Machine", "直播间 42"), PlatformResolvers.douyuPageMetadata(page))
        assertEquals(RoomMetadata(), PlatformResolvers.douyuPageMetadata("<title>页面标题</title>"))
    }

    @Test fun offlineHuyaPageCanStillHaveAStreamerProfile() {
        val page = """<script>var TT_ROOM_DATA = {"state":"OFF","introduction":"上次直播"}; var TT_PROFILE_INFO = {"nick":"虎牙主播"};</script>"""
        assertEquals(RoomMetadata("虎牙主播", "上次直播"), PlatformResolvers.huyaPageMetadata(page))
    }

    @Test fun douyinUsesRoomOwnerAndTitleAsSeparateFields() {
        val data = JSONObject("""{"user":{"nickname":"外围昵称"},"data":[{"owner":{"nickname":"直播间主播"},"title":"今天直播"}]}""")
        assertEquals(RoomMetadata("直播间主播", "今天直播"), PlatformResolvers.douyinMetadata(data))
        val offline = JSONObject("""{"user":{"nickname":"直播间主播"},"data":[]}""")
        assertEquals(RoomMetadata("直播间主播", null), PlatformResolvers.douyinMetadata(offline))
    }
}
