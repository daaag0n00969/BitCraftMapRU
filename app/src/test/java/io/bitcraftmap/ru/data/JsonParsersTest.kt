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
            """{"data":{"items":[{"id":"60000","name":"Argent Ore","tier":-1,"tag":"Precious Metal Ore","itemType":0,"hasSellOrders":true,"hasBuyOrders":true,"sellOrders":1,"buyOrders":1,"totalOrders":1}]}}""",
        )
        assertThat(search.single().sellOrders).isEqualTo(1)
        assertThat(search.single().itemType).isEqualTo(0)
        assertThat(search.single().name).isEqualTo("Argent Ore")
    }

    @Test
    fun parsesMarketItemOrderBook() {
        val book = JsonParsers.parseMarketOrderBook(
            """
            {
              "sellOrders":[
                {"entityId":"2","claimEntityId":"c2","claimName":"Aurora","regionId":12,"regionName":"Dalen","claimLocationX":10379,"claimLocationZ":19522,"priceThreshold":"5000","quantity":"3","ownerUsername":"balistafreak"},
                {"entityId":"1","claimEntityId":"c1","claimName":"Newsolis","regionId":14,"regionName":"Evara","claimLocationX":1,"claimLocationZ":2,"priceThreshold":"10","quantity":"8","ownerUsername":"ann"}
              ],
              "buyOrders":[
                {"entityId":"3","claimEntityId":"c3","claimName":"Moonlight Harbor","regionId":14,"regionName":"Evara","claimLocationX":27606,"claimLocationZ":20688,"priceThreshold":"1","quantity":"25","ownerUsername":"bob"},
                {"entityId":"4","claimEntityId":"c4","claimName":"Bloomwick","regionId":7,"regionName":"Talora","claimLocationX":11403,"claimLocationZ":9938,"priceThreshold":"7","quantity":"2","ownerUsername":"cid"}
              ],
              "stats":{"lowestSell":10,"highestBuy":7,"sellOrderCount":2,"buyOrderCount":2}
            }
            """.trimIndent(),
        )
        assertThat(book.sellOrders.map { it.price }).containsExactly("10", "5000").inOrder()
        assertThat(book.buyOrders.map { it.price }).containsExactly("7", "1").inOrder()
        assertThat(book.sellOrders.first().claimName).isEqualTo("Newsolis")
        assertThat(book.sellOrders.first().x).isEqualTo(1)
        assertThat(book.sellOrders.first().ownerUsername).isEqualTo("ann")
        assertThat(book.lowestSell).isEqualTo("10")
        assertThat(book.highestBuy).isEqualTo("7")
    }

    @Test
    fun parsesClaimCitizensAndInventories() {
        val overview = JsonParsers.parseClaimOverview(
            """{"claim":{"entityId":"1224979099632686395","name":"Mirniy Atom RU","regionId":17,"regionName":"Morven","ownerPlayerUsername":"Izyryg","numTiles":2118,"supplies":"9403","treasury":"133754","upkeepCost":24.86,"suppliesRunOut":1799845200000,"empireName":null,"locationX":14614,"locationZ":24836,"neutral":false,"tier":5}}""",
        )
        assertThat(overview).isNotNull()
        assertThat(overview!!.claim.name).isEqualTo("Mirniy Atom RU")
        assertThat(overview.ownerPlayerUsername).isEqualTo("Izyryg")
        assertThat(overview.treasury).isEqualTo("133754")
        assertThat(overview.suppliesRunOut).isEqualTo(1799845200000L)

        val citizens = JsonParsers.parseCitizens(
            """{"citizens":[{"entityId":"1","userName":"Tzar","skills":{"2":67,"10":65,"14":65},"totalLevel":878,"highestLevel":67}],"count":1,"skillNames":{"2":"Forestry","10":"Tailoring","14":"Foraging"}}""",
        )
        assertThat(citizens.citizens.single().userName).isEqualTo("Tzar")
        assertThat(citizens.citizens.single().skills[2]).isEqualTo(67)
        assertThat(citizens.skillNames[2]).isEqualTo("Forestry")

        val inventories = JsonParsers.parseInventories(
            """
            {
              "buildings":[
                {"entityId":"b1","buildingName":"Simple Large Chest","buildingNickname":null,
                 "inventory":[{"locked":false,"volume":1,"contents":{"item_id":11002,"quantity":20,"item_type":"item"}}]},
                {"entityId":"b2","buildingName":"Storage","buildingNickname":"Еда",
                 "inventory":[{"locked":false,"volume":1,"contents":{"item_id":11002,"quantity":5,"item_type":"item"}}]}
              ],
              "items":[{"id":11002,"name":"Stick","tier":1,"tag":"Stick","rarityStr":"Common"}],
              "cargos":[]
            }
            """.trimIndent(),
        )
        assertThat(inventories.summary.single().quantity).isEqualTo(25)
        assertThat(inventories.summary.single().name).isEqualTo("Stick")
        assertThat(inventories.summary.single().buildings).contains("Simple Large Chest")
        assertThat(inventories.buildings).hasSize(2)
    }

    @Test
    fun parsesPrismGeoJsonAndPandorumWorld() {
        val claims = JsonParsers.parseClaimsGeoJson(
            """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"entityId":"864691128777275978","name":"MATCHA Re","tier":7,"has_bank":1,"has_market":1,"has_waystone":1},"geometry":{"type":"Point","coordinates":[8993,19228]}}]}""",
        )
        assertThat(claims.single().name).isEqualTo("MATCHA Re")
        assertThat(claims.single().x).isEqualTo(8993)
        assertThat(claims.single().hasBank).isTrue()
        assertThat(claims.single().hasMarket).isTrue()
        assertThat(claims.single().hasWaystone).isTrue()
        val caves = JsonParsers.parseGeoJsonPoints(
            """[{"type":"Feature","properties":{"name":"Large Luminite Cave (N: 5200, E: 4487)","size":2,"tier":5},"geometry":{"type":"Point","coordinates":[13460,15600]}}]""",
            PoiKind.CAVE,
        )
        assertThat(caves.single().name).isEqualTo("Large Luminite Cave")
        assertThat(caves.single().tier).isEqualTo(5)
        assertThat(caves.single().size).isEqualTo(2)
        assertThat(caves.single().x).isEqualTo(13460.0)
        assertThat(caves.single().z).isEqualTo(15600.0)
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
