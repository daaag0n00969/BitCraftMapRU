package io.bitcraftmap.ru.data

import com.google.common.truth.Truth.assertThat
import io.bitcraftmap.ru.domain.SearchQuery
import org.junit.Test

class JsonParsersTest {
    @Test
    fun parsesBitjitaClaimsPage() {
        val raw = """
            {"claims":[{"entityId":"1369094288588192010","name":"West Dock","neutral":false,"regionId":19,"regionName":"Veska","numTiles":1261,"locationX":24348,"locationZ":26826,"tier":1,"memberCount":3,"empireEntityId":null,"empireName":null,"supplies":"4649"}],"count":1351}
        """.trimIndent()
        val (claims, count) = JsonParsers.parseClaimsResponse(raw)
        assertThat(count).isEqualTo(1351)
        assertThat(claims).hasSize(1)
        assertThat(claims[0].name).isEqualTo("West Dock")
        assertThat(claims[0].x).isEqualTo(24348)
        assertThat(claims[0].z).isEqualTo(26826)
        assertThat(claims[0].regionId).isEqualTo(19)
    }

    @Test
    fun parsesEmpiresAndResources() {
        val empires = JsonParsers.parseEmpires(
            """{"empires":[{"entityId":"122684","name":"Moonlight","numClaims":2,"locationX":27606,"locationZ":20688,"capitalClaimName":"Moonlight Harbor","capitalRegionId":14,"leader":"Kaplosion","memberCount":"259"}]}""",
        )
        assertThat(empires.single().name).isEqualTo("Moonlight")
        val bcc = JsonParsers.parseBccResources(
            """{"resources":[{"id":1,"name":"Sticks","icon_path":"/assets/GeneratedIcons/Other/Sticks.webp","tier":1,"tag":"Stick"}]}""",
        )
        assertThat(bcc.single().tag).isEqualTo("Stick")
        val bitjita = JsonParsers.parseBitjitaResources(
            """{"resources":[{"id":6110004,"name":"Abyssal Oyster","tier":6,"tag":"Mollusks","icon_asset_name":"GeneratedIcons/Other/AbyssalOyster"}]}""",
        )
        assertThat(bitjita.single().tier).isEqualTo(6)
    }

    @Test
    fun parsesCreaturesMarketAndTimers() {
        val creatures = JsonParsers.parseCreatures(
            """{"creatures":[{"enemyType":18,"name":"Alpha Jakyl","tier":1,"tag":"Monster","huntable":false,"maxHealth":280}]}""",
        )
        assertThat(creatures.single().name).isEqualTo("Alpha Jakyl")
        val hubs = JsonParsers.parseMarketHubs(
            """{"hubs":[{"claimId":"1","claimName":"Newsolis","regionId":14,"regionName":"Evara","tradedValue":10}]}""",
        )
        assertThat(hubs.single().claimName).isEqualTo("Newsolis")
        val timers = JsonParsers.parseTimers(
            """[{"endTimestamp":"2026-12-28T22:22:15+00:00","entityId":"1","regionId":9,"resourceId":1978029892,"x":26313,"z":10260}]""",
        )
        assertThat(timers.single().x).isEqualTo(26313)
        val search = JsonParsers.parseMarketSearch(
            """{"data":{"items":[{"id":"2020083741","name":"Ambrosial Deluxe Ocean Fish Sticks","tier":6,"tag":"Meal","sellOrders":1,"buyOrders":1}]}}""",
        )
        assertThat(search.single().sellOrders).isEqualTo(1)
    }

    @Test
    fun parsesPrismGeoJsonAndPandorumWorld() {
        val claims = JsonParsers.parseClaimsGeoJson(
            """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"entityId":"864691128777275978","name":"MATCHA Re","tier":7},"geometry":{"type":"Point","coordinates":[8993,19228]}}]}""",
        )
        assertThat(claims.single().name).isEqualTo("MATCHA Re")
        assertThat(claims.single().x).isEqualTo(8993)
        val caves = JsonParsers.parseGeoJsonPoints(
            """[{"type":"Feature","properties":{"name":"Large Luminite Cave (N: 5200, E: 4487)","size":2,"tier":5},"geometry":{"type":"Point","coordinates":[13460,15600]}}]""",
            PoiKind.CAVE,
        )
        assertThat(caves.single().name).isEqualTo("Large Luminite Cave")
        val (shapes, resources) = JsonParsers.parseWorldMap(
            """{"width":2400,"height":2400,"shapes":[{"biome":"Calm Forest","cell":[0,0],"points":[[534,34],[10,10],[20,20]]}],"resources":[["Briny Guppi",1,"Bait Fish",["Calm Forest","Meadows"]]]}""",
        )
        assertThat(shapes.single().biome).isEqualTo("Calm Forest")
        assertThat(resources.single().biomes).contains("Meadows")
        val ru = JsonParsers.parseRuDictionary("""{"Stick":"Палка","Evara":"Эвара"}""")
        assertThat(ru["Stick"]).isEqualTo("Палка")
    }

    @Test
    fun parsesCoordinatesFromSearch() {
        assertThat(SearchQuery.parseCoordinates("8993, 19228")).isEqualTo(8993.0 to 19228.0)
        assertThat(SearchQuery.parseCoordinates("X: 100 Z: 200")).isEqualTo(100.0 to 200.0)
        assertThat(SearchQuery.parseCoordinates("West Dock")).isNull()
    }
}
