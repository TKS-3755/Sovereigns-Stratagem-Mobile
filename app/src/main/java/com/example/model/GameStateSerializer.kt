package com.example.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Robust JSON serializer for full [GameState] persistence (Room DB & Cloud Firestore).
 * Preserves moveHistory, gameLogs, activeMines, Frontier Tides state, timers, and draws.
 */
object GameStateSerializer {

    fun toJsonString(state: GameState): String = serialize(state)

    fun fromJsonString(json: String?): GameState? =
        if (json.isNullOrBlank()) null else deserialize(json)

    fun serialize(state: GameState): String {
        val root = JSONObject()

        // Board
        val boardArr = JSONArray()
        state.board.forEach { (coord, piece) ->
            val obj = JSONObject()
            obj.put("f", coord.file)
            obj.put("r", coord.rank)
            obj.put("p", serializePiece(piece))
            boardArr.put(obj)
        }
        root.put("board", boardArr)

        root.put("activeFaction", state.activeFaction.name)
        root.put("whiteSeals", state.whiteSeals)
        root.put("blackSeals", state.blackSeals)

        // Barracks Pool
        val poolObj = JSONObject()
        state.barracksPool.forEach { (type, count) ->
            poolObj.put(type.name, count)
        }
        root.put("barracksPool", poolObj)

        // Move History
        val movesArr = JSONArray()
        state.moveHistory.forEach { movesArr.put(serializeMove(it)) }
        root.put("moveHistory", movesArr)

        // Game Logs
        val logsArr = JSONArray()
        state.gameLogs.forEach { logsArr.put(serializeLog(it)) }
        root.put("gameLogs", logsArr)

        // Captured pieces
        val capW = JSONArray()
        state.capturedWhitePieces.forEach { capW.put(serializePiece(it)) }
        root.put("capturedWhitePieces", capW)

        val capB = JSONArray()
        state.capturedBlackPieces.forEach { capB.put(serializePiece(it)) }
        root.put("capturedBlackPieces", capB)

        // Timers & Flags
        val condObj = JSONObject()
        state.condemnedTimers.forEach { (k, v) -> condObj.put(k, v) }
        root.put("condemnedTimers", condObj)

        val inqObj = JSONObject()
        state.inquisitorCooldownTimers.forEach { (k, v) -> inqObj.put(k, v) }
        root.put("inquisitorCooldownTimers", inqObj)

        state.pendingBonusMoveCoord?.let {
            root.put("pendingBonusMoveCoord", serializeCoord(it))
        }
        state.illusionistSmokeCoord?.let {
            root.put("illusionistSmokeCoord", serializeCoord(it))
        }
        root.put("illusionistSmokeTurnsRemaining", state.illusionistSmokeTurnsRemaining)

        root.put("status", state.status.name)
        state.winner?.let { root.put("winner", it.name) }
        root.put("statusMessage", state.statusMessage)
        root.put("isTournamentMimicMode", state.isTournamentMimicMode)
        root.put("halfMoveClock", state.halfMoveClock)
        root.put("lowMomentumHalfMoveClock", state.lowMomentumHalfMoveClock)

        val posObj = JSONObject()
        state.positionHistory.forEach { (k, v) -> posObj.put(k, v) }
        root.put("positionHistory", posObj)

        root.put("insufficientMaterialBountiesGiven", state.insufficientMaterialBountiesGiven)
        state.lastMove?.let { root.put("lastMove", serializeMove(it)) }

        // Mines & Frontier Tides
        val minesArr = JSONArray()
        state.activeMines.forEach { mine ->
            minesArr.put(JSONObject().apply {
                put("coord", serializeCoord(mine.coord))
                put("faction", mine.faction.name)
            })
        }
        root.put("activeMines", minesArr)
        root.put("frontierTidesEnabled", state.frontierTidesEnabled)

        val claimsArr = JSONArray()
        state.goldenTideClaimedCycles.forEach { claimsArr.put(it) }
        root.put("goldenTideClaimedCycles", claimsArr)

        return root.toString()
    }

    fun deserialize(jsonStr: String): GameState {
        val root = JSONObject(jsonStr)

        val board = mutableMapOf<Coordinate, Piece>()
        val boardArr = root.getJSONArray("board")
        for (i in 0 until boardArr.length()) {
            val item = boardArr.getJSONObject(i)
            val coord = Coordinate(item.getInt("f"), item.getInt("r"))
            val piece = deserializePiece(item.getJSONObject("p"))
            board[coord] = piece
        }

        val activeFaction = Faction.valueOf(root.getString("activeFaction"))
        val whiteSeals = root.optInt("whiteSeals", Coordinate.MAX_SEALS)
        val blackSeals = root.optInt("blackSeals", Coordinate.MAX_SEALS)

        val barracksPool = mutableMapOf<PieceType, Int>()
        val poolObj = root.getJSONObject("barracksPool")
        poolObj.keys().forEach { key ->
            barracksPool[PieceType.valueOf(key)] = poolObj.getInt(key)
        }

        val moveHistory = mutableListOf<Move>()
        val movesArr = root.optJSONArray("moveHistory")
        if (movesArr != null) {
            for (i in 0 until movesArr.length()) {
                moveHistory.add(deserializeMove(movesArr.getJSONObject(i)))
            }
        }

        val gameLogs = mutableListOf<GameLogEntry>()
        val logsArr = root.optJSONArray("gameLogs")
        if (logsArr != null) {
            for (i in 0 until logsArr.length()) {
                gameLogs.add(deserializeLog(logsArr.getJSONObject(i)))
            }
        }

        val capW = mutableListOf<Piece>()
        val capWArr = root.optJSONArray("capturedWhitePieces")
        if (capWArr != null) {
            for (i in 0 until capWArr.length()) capW.add(deserializePiece(capWArr.getJSONObject(i)))
        }

        val capB = mutableListOf<Piece>()
        val capBArr = root.optJSONArray("capturedBlackPieces")
        if (capBArr != null) {
            for (i in 0 until capBArr.length()) capB.add(deserializePiece(capBArr.getJSONObject(i)))
        }

        val condemnedTimers = mutableMapOf<String, Int>()
        root.optJSONObject("condemnedTimers")?.let { obj ->
            obj.keys().forEach { k -> condemnedTimers[k] = obj.getInt(k) }
        }

        val inqTimers = mutableMapOf<String, Int>()
        root.optJSONObject("inquisitorCooldownTimers")?.let { obj ->
            obj.keys().forEach { k -> inqTimers[k] = obj.getInt(k) }
        }

        val pendingBonus = if (root.has("pendingBonusMoveCoord")) deserializeCoord(root.getJSONObject("pendingBonusMoveCoord")) else null
        val smokeCoord = if (root.has("illusionistSmokeCoord")) deserializeCoord(root.getJSONObject("illusionistSmokeCoord")) else null
        val smokeTurns = root.optInt("illusionistSmokeTurnsRemaining", 0)

        val status = GameStatus.valueOf(root.optString("status", GameStatus.IN_PROGRESS.name))
        val winner = if (root.has("winner")) Faction.valueOf(root.getString("winner")) else null
        val statusMsg = root.optString("statusMessage", "${activeFaction.displayName}'s Turn")
        val mimicMode = root.optBoolean("isTournamentMimicMode", true)
        val halfMove = root.optInt("halfMoveClock", 0)
        val lowMom = root.optInt("lowMomentumHalfMoveClock", 0)

        val posHist = mutableMapOf<String, Int>()
        root.optJSONObject("positionHistory")?.let { obj ->
            obj.keys().forEach { k -> posHist[k] = obj.getInt(k) }
        }

        val bounties = root.optInt("insufficientMaterialBountiesGiven", 0)
        val lastMove = if (root.has("lastMove")) deserializeMove(root.getJSONObject("lastMove")) else null

        val activeMines = mutableListOf<FrontierMine>()
        root.optJSONArray("activeMines")?.let { arr ->
            for (i in 0 until arr.length()) {
                val mObj = arr.getJSONObject(i)
                activeMines.add(
                    FrontierMine(
                        coord = deserializeCoord(mObj.getJSONObject("coord")),
                        faction = Faction.valueOf(mObj.getString("faction"))
                    )
                )
            }
        }
        val frontierTidesEnabled = root.optBoolean("frontierTidesEnabled", true)
        val goldenTideClaimedCycles = mutableSetOf<String>()
        root.optJSONArray("goldenTideClaimedCycles")?.let { arr ->
            for (i in 0 until arr.length()) {
                goldenTideClaimedCycles.add(arr.getString(i))
            }
        }

        return GameState(
            board = board,
            activeFaction = activeFaction,
            whiteSeals = whiteSeals,
            blackSeals = blackSeals,
            barracksPool = barracksPool,
            moveHistory = moveHistory,
            gameLogs = gameLogs,
            capturedWhitePieces = capW,
            capturedBlackPieces = capB,
            condemnedTimers = condemnedTimers,
            inquisitorCooldownTimers = inqTimers,
            pendingBonusMoveCoord = pendingBonus,
            illusionistSmokeCoord = smokeCoord,
            illusionistSmokeTurnsRemaining = smokeTurns,
            status = status,
            winner = winner,
            statusMessage = statusMsg,
            isTournamentMimicMode = mimicMode,
            halfMoveClock = halfMove,
            lowMomentumHalfMoveClock = lowMom,
            positionHistory = posHist,
            insufficientMaterialBountiesGiven = bounties,
            lastMove = lastMove,
            activeMines = activeMines,
            frontierTidesEnabled = frontierTidesEnabled,
            goldenTideClaimedCycles = goldenTideClaimedCycles
        )
    }

    private fun serializeCoord(c: Coordinate): JSONObject = JSONObject().apply {
        put("f", c.file)
        put("r", c.rank)
    }

    private fun deserializeCoord(obj: JSONObject): Coordinate = Coordinate(obj.getInt("f"), obj.getInt("r"))

    private fun serializePiece(p: Piece): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("type", p.type.name)
        put("faction", p.faction.name)
        put("isPromoted", p.isPromoted)
        p.transformedType?.let { put("transformedType", it.name) }
        put("stationaryTurns", p.stationaryTurnsRemaining)
        put("isCondemned", p.isCondemned)
    }

    private fun deserializePiece(obj: JSONObject): Piece = Piece(
        id = obj.getString("id"),
        type = PieceType.valueOf(obj.getString("type")),
        faction = Faction.valueOf(obj.getString("faction")),
        isPromoted = obj.optBoolean("isPromoted", false),
        transformedType = if (obj.has("transformedType")) PieceType.valueOf(obj.getString("transformedType")) else null,
        stationaryTurnsRemaining = obj.optInt("stationaryTurns", 0),
        isCondemned = obj.optBoolean("isCondemned", false)
    )

    private fun serializeMove(m: Move): JSONObject {
        val obj = JSONObject()
        when (m) {
            is Move.StandardMove -> {
                obj.put("kind", "StandardMove")
                obj.put("from", serializeCoord(m.from))
                obj.put("to", serializeCoord(m.to))
                obj.put("piece", serializePiece(m.piece))
                obj.put("isPromo", m.isPromotion)
            }
            is Move.CaptureMove -> {
                obj.put("kind", "CaptureMove")
                obj.put("from", serializeCoord(m.from))
                obj.put("to", serializeCoord(m.to))
                obj.put("piece", serializePiece(m.piece))
                obj.put("captured", serializePiece(m.capturedPiece))
                obj.put("isPromo", m.isPromotion)
            }
            is Move.DropMove -> {
                obj.put("kind", "DropMove")
                obj.put("to", serializeCoord(m.to))
                obj.put("pieceType", m.pieceType.name)
                obj.put("faction", m.faction.name)
            }
            is Move.RangerVolley -> {
                obj.put("kind", "RangerVolley")
                obj.put("rangerCoord", serializeCoord(m.rangerCoord))
                obj.put("targetCoord", serializeCoord(m.targetCoord))
                obj.put("rangerPiece", serializePiece(m.rangerPiece))
                obj.put("capturedPiece", serializePiece(m.capturedPiece))
            }
            is Move.ZealotBloodlust -> {
                obj.put("kind", "ZealotBloodlust")
                obj.put("from", serializeCoord(m.from))
                obj.put("captureCoord", serializeCoord(m.captureCoord))
                obj.put("bonusCoord", serializeCoord(m.bonusCoord))
                obj.put("zealotPiece", serializePiece(m.zealotPiece))
                obj.put("capturedPiece", serializePiece(m.capturedPiece))
                m.bonusVictim?.let { obj.put("bonusVictim", serializePiece(it)) }
            }
            is Move.TrebuchetBombard -> {
                obj.put("kind", "TrebuchetBombard")
                obj.put("trebCoord", serializeCoord(m.trebuchetCoord))
                val zArr = JSONArray()
                m.targetZoneCoords.forEach { zArr.put(serializeCoord(it)) }
                obj.put("zone", zArr)
                obj.put("trebPiece", serializePiece(m.trebuchetPiece))
                val cArr = JSONArray()
                m.capturedPieces.forEach { cArr.put(serializePiece(it)) }
                obj.put("captured", cArr)
            }
            is Move.IllusionistSwap -> {
                obj.put("kind", "IllusionistSwap")
                obj.put("from", serializeCoord(m.from))
                obj.put("targetCoord", serializeCoord(m.targetCoord))
                obj.put("ilPiece", serializePiece(m.illusionistPiece))
                obj.put("targetPiece", serializePiece(m.targetPiece))
            }
            is Move.GolemPush -> {
                obj.put("kind", "GolemPush")
                obj.put("from", serializeCoord(m.from))
                obj.put("enemyCoord", serializeCoord(m.enemyCoord))
                m.pushedCoord?.let { obj.put("pushedCoord", serializeCoord(it)) }
                obj.put("golemPiece", serializePiece(m.golemPiece))
                obj.put("pushedPiece", serializePiece(m.pushedPiece))
                obj.put("isCrush", m.isCrushCapture)
            }
            is Move.DervishCleave -> {
                obj.put("kind", "DervishCleave")
                obj.put("from", serializeCoord(m.from))
                obj.put("to", serializeCoord(m.to))
                obj.put("dervishPiece", serializePiece(m.dervishPiece))
                val cArr = JSONArray()
                m.cleavedPieces.forEach { (coord, p) ->
                    cArr.put(JSONObject().apply {
                        put("c", serializeCoord(coord))
                        put("p", serializePiece(p))
                    })
                }
                obj.put("cleavedPieces", cArr)
            }
            is Move.NecromancerRaise -> {
                obj.put("kind", "NecromancerRaise")
                obj.put("necroCoord", serializeCoord(m.necromancerCoord))
                obj.put("spawnCoord", serializeCoord(m.spawnCoord))
                obj.put("necroPiece", serializePiece(m.necromancerPiece))
                obj.put("spawnedPiece", serializePiece(m.spawnedPiece))
            }
            is Move.DragoonImpale -> {
                obj.put("kind", "DragoonImpale")
                obj.put("from", serializeCoord(m.from))
                obj.put("landingCoord", serializeCoord(m.landingCoord))
                obj.put("dragoonPiece", serializePiece(m.dragoonPiece))
                val iArr = JSONArray()
                m.impaledPieces.forEach { (coord, p) ->
                    iArr.put(JSONObject().apply {
                        put("c", serializeCoord(coord))
                        put("p", serializePiece(p))
                    })
                }
                obj.put("impaledPieces", iArr)
            }
            is Move.AlmightyTransform -> {
                obj.put("kind", "AlmightyTransform")
                obj.put("coord", serializeCoord(m.coord))
                obj.put("almightyPiece", serializePiece(m.almightyPiece))
                m.targetType?.let { obj.put("targetType", it.name) }
            }
            is Move.PassBonusMove -> {
                obj.put("kind", "PassBonusMove")
                obj.put("coord", serializeCoord(m.coord))
                obj.put("faction", m.faction.name)
            }
            is Move.PlantMine -> {
                obj.put("kind", "PlantMine")
                obj.put("sapperCoord", serializeCoord(m.sapperCoord))
                obj.put("mineCoord", serializeCoord(m.mineCoord))
                obj.put("sapperPiece", serializePiece(m.sapperPiece))
            }
            is Move.DetonateMine -> {
                obj.put("kind", "DetonateMine")
                obj.put("sapperCoord", serializeCoord(m.sapperCoord))
                obj.put("mineCoord", serializeCoord(m.mineCoord))
                obj.put("sapperPiece", serializePiece(m.sapperPiece))
                val dArr = JSONArray()
                m.detonatedPieces.forEach { (coord, p) ->
                    dArr.put(JSONObject().apply {
                        put("c", serializeCoord(coord))
                        put("p", serializePiece(p))
                    })
                }
                obj.put("detonatedPieces", dArr)
            }
            is Move.CommandReposition -> {
                obj.put("kind", "CommandReposition")
                obj.put("commanderCoord", serializeCoord(m.commanderCoord))
                obj.put("targetCoord", serializeCoord(m.targetCoord))
                obj.put("destinationCoord", serializeCoord(m.destinationCoord))
                obj.put("commanderPiece", serializePiece(m.commanderPiece))
                obj.put("targetPiece", serializePiece(m.targetPiece))
            }
        }
        return obj
    }

    private fun deserializeMove(obj: JSONObject): Move {
        return when (obj.getString("kind")) {
            "StandardMove" -> Move.StandardMove(
                from = deserializeCoord(obj.getJSONObject("from")),
                to = deserializeCoord(obj.getJSONObject("to")),
                piece = deserializePiece(obj.getJSONObject("piece")),
                isPromotion = obj.optBoolean("isPromo", false)
            )
            "CaptureMove" -> Move.CaptureMove(
                from = deserializeCoord(obj.getJSONObject("from")),
                to = deserializeCoord(obj.getJSONObject("to")),
                piece = deserializePiece(obj.getJSONObject("piece")),
                capturedPiece = deserializePiece(obj.getJSONObject("captured")),
                isPromotion = obj.optBoolean("isPromo", false)
            )
            "DropMove" -> Move.DropMove(
                to = deserializeCoord(obj.getJSONObject("to")),
                pieceType = PieceType.valueOf(obj.getString("pieceType")),
                faction = Faction.valueOf(obj.getString("faction"))
            )
            "RangerVolley" -> Move.RangerVolley(
                rangerCoord = deserializeCoord(obj.getJSONObject("rangerCoord")),
                targetCoord = deserializeCoord(obj.getJSONObject("targetCoord")),
                rangerPiece = deserializePiece(obj.getJSONObject("rangerPiece")),
                capturedPiece = deserializePiece(obj.getJSONObject("capturedPiece"))
            )
            "ZealotBloodlust" -> Move.ZealotBloodlust(
                from = deserializeCoord(obj.getJSONObject("from")),
                captureCoord = deserializeCoord(obj.getJSONObject("captureCoord")),
                bonusCoord = deserializeCoord(obj.getJSONObject("bonusCoord")),
                zealotPiece = deserializePiece(obj.getJSONObject("zealotPiece")),
                capturedPiece = deserializePiece(obj.getJSONObject("capturedPiece")),
                bonusVictim = if (obj.has("bonusVictim")) deserializePiece(obj.getJSONObject("bonusVictim")) else null
            )
            "TrebuchetBombard" -> {
                val zArr = obj.getJSONArray("zone")
                val zones = (0 until zArr.length()).map { deserializeCoord(zArr.getJSONObject(it)) }
                val cArr = obj.getJSONArray("captured")
                val caps = (0 until cArr.length()).map { deserializePiece(cArr.getJSONObject(it)) }
                Move.TrebuchetBombard(
                    trebuchetCoord = deserializeCoord(obj.getJSONObject("trebCoord")),
                    targetZoneCoords = zones,
                    trebuchetPiece = deserializePiece(obj.getJSONObject("trebPiece")),
                    capturedPieces = caps
                )
            }
            "IllusionistSwap" -> Move.IllusionistSwap(
                from = deserializeCoord(obj.getJSONObject("from")),
                targetCoord = deserializeCoord(obj.getJSONObject("targetCoord")),
                illusionistPiece = deserializePiece(obj.getJSONObject("ilPiece")),
                targetPiece = deserializePiece(obj.getJSONObject("targetPiece"))
            )
            "GolemPush" -> Move.GolemPush(
                from = deserializeCoord(obj.getJSONObject("from")),
                enemyCoord = deserializeCoord(obj.getJSONObject("enemyCoord")),
                pushedCoord = if (obj.has("pushedCoord")) deserializeCoord(obj.getJSONObject("pushedCoord")) else null,
                golemPiece = deserializePiece(obj.getJSONObject("golemPiece")),
                pushedPiece = deserializePiece(obj.getJSONObject("pushedPiece")),
                isCrushCapture = obj.optBoolean("isCrush", false)
            )
            "DervishCleave" -> {
                val cArr = obj.getJSONArray("cleavedPieces")
                val cleaved = (0 until cArr.length()).map { idx ->
                    val item = cArr.getJSONObject(idx)
                    deserializeCoord(item.getJSONObject("c")) to deserializePiece(item.getJSONObject("p"))
                }
                Move.DervishCleave(
                    from = deserializeCoord(obj.getJSONObject("from")),
                    to = deserializeCoord(obj.getJSONObject("to")),
                    dervishPiece = deserializePiece(obj.getJSONObject("dervishPiece")),
                    cleavedPieces = cleaved
                )
            }
            "NecromancerRaise" -> Move.NecromancerRaise(
                necromancerCoord = deserializeCoord(obj.getJSONObject("necroCoord")),
                spawnCoord = deserializeCoord(obj.getJSONObject("spawnCoord")),
                necromancerPiece = deserializePiece(obj.getJSONObject("necroPiece")),
                spawnedPiece = deserializePiece(obj.getJSONObject("spawnedPiece"))
            )
            "DragoonImpale" -> {
                val iArr = obj.getJSONArray("impaledPieces")
                val impaled = (0 until iArr.length()).map { idx ->
                    val item = iArr.getJSONObject(idx)
                    deserializeCoord(item.getJSONObject("c")) to deserializePiece(item.getJSONObject("p"))
                }
                Move.DragoonImpale(
                    from = deserializeCoord(obj.getJSONObject("from")),
                    landingCoord = deserializeCoord(obj.getJSONObject("landingCoord")),
                    dragoonPiece = deserializePiece(obj.getJSONObject("dragoonPiece")),
                    impaledPieces = impaled
                )
            }
            "AlmightyTransform" -> Move.AlmightyTransform(
                coord = deserializeCoord(obj.getJSONObject("coord")),
                almightyPiece = deserializePiece(obj.getJSONObject("almightyPiece")),
                targetType = if (obj.has("targetType")) PieceType.valueOf(obj.getString("targetType")) else null
            )
            "PassBonusMove" -> Move.PassBonusMove(
                coord = deserializeCoord(obj.getJSONObject("coord")),
                faction = Faction.valueOf(obj.getString("faction"))
            )
            "PlantMine" -> Move.PlantMine(
                sapperCoord = deserializeCoord(obj.getJSONObject("sapperCoord")),
                mineCoord = deserializeCoord(obj.getJSONObject("mineCoord")),
                sapperPiece = deserializePiece(obj.getJSONObject("sapperPiece"))
            )
            "DetonateMine" -> {
                val dArr = obj.getJSONArray("detonatedPieces")
                val dets = (0 until dArr.length()).map { idx ->
                    val item = dArr.getJSONObject(idx)
                    deserializeCoord(item.getJSONObject("c")) to deserializePiece(item.getJSONObject("p"))
                }
                Move.DetonateMine(
                    sapperCoord = deserializeCoord(obj.getJSONObject("sapperCoord")),
                    mineCoord = deserializeCoord(obj.getJSONObject("mineCoord")),
                    sapperPiece = deserializePiece(obj.getJSONObject("sapperPiece")),
                    detonatedPieces = dets
                )
            }
            "CommandReposition" -> Move.CommandReposition(
                commanderCoord = deserializeCoord(obj.getJSONObject("commanderCoord")),
                targetCoord = deserializeCoord(obj.getJSONObject("targetCoord")),
                destinationCoord = deserializeCoord(obj.getJSONObject("destinationCoord")),
                commanderPiece = deserializePiece(obj.getJSONObject("commanderPiece")),
                targetPiece = deserializePiece(obj.getJSONObject("targetPiece"))
            )
            else -> throw IllegalArgumentException("Unknown move kind")
        }
    }

    private fun serializeLog(log: GameLogEntry): JSONObject = JSONObject().apply {
        put("id", log.id)
        put("moveNumber", log.moveNumber)
        put("faction", log.faction.name)
        put("eventType", log.eventType.name)
        put("notation", log.notation)
        put("description", log.description)
        put("timestamp", log.timestamp)
    }

    private fun deserializeLog(obj: JSONObject): GameLogEntry = GameLogEntry(
        id = obj.getString("id"),
        moveNumber = obj.getInt("moveNumber"),
        faction = Faction.valueOf(obj.getString("faction")),
        eventType = GameLogEventType.valueOf(obj.getString("eventType")),
        notation = obj.getString("notation"),
        description = obj.getString("description"),
        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
    )
}
