package com.example

import com.example.data.model.BroadcastProgram
import com.example.data.model.BroadcastSource
import com.example.data.model.MergedBroadcastGame
import com.example.data.network.SportsRepository
import com.example.ui.viewmodel.BroadcastUiState
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CrmTest {
    @Test fun serverMatchesBothOrdersAndSwitchHidesBroadcast() {
        val today = SportsRepository.currentTehranIsoDate()
        val feed = JSONObject("""{"games":[{"id":"71","host":"استقلال","guest":"پرسپولیس",
          "time":"20:00","date":"$today","enabled":true}],"servers":[{"matchId":"71","priority":30,
          "quality":"HD","url":"https://example.org/a.m3u8","title":"سوم","id":"a"}]}""")
        val program = BroadcastProgram("upstream","پرسپولیس - استقلال","20:00",true,BroadcastSource.ANTEN)
        val auto = MergedBroadcastGame("auto",program.title,program.time,true,sources=mapOf(program.source to program))
        val state = BroadcastUiState(mergedGames=listOf(auto))
        val merged = Crm.broadcast(state,feed).mergedGames.single()
        assertEquals(auto.key,merged.key)
        assertEquals(program,merged.sources[BroadcastSource.ANTEN])
        assertEquals("HD",Crm.servers(merged,feed).single().s("quality"))
        assertTrue(Crm.servers(auto.copy(isTomorrow=true),feed).isEmpty())
        assertEquals("crm-71",Crm.broadcast(BroadcastUiState(),feed).mergedGames.single().key)
        feed.getJSONArray("games").getJSONObject(0).put("enabled",false)
        assertTrue(Crm.broadcast(state,feed).mergedGames.isEmpty())
    }
}
