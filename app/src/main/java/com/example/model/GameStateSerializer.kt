package com.example.model

import org.json.JSONArray
import org.json.JSONObject

object GameStateSerializer {

    fun toJsonString(state: GameState): String {
        val root = JSONObject()
        root.put("activeFaction", state.activeFaction.name)
        root.put("whiteSeals", state.whiteSeals)
        root.put("blackSeals", state.blackSeals)
        root.put("isTournamentMimicMode", state.isTournamentMimicMode)
        root.put("halfMoveClock", state.halfMoveClock)
        root.put("lowMomentumHalfMoveClock", state.lowMomentumHalfMoveClock)
        root.put("fullMoveCount", state.fullMoveCount)
        root.put("status", state.status.name)
        root.put("winner", state.winner?.name ?: "")
        root.put("statusMessage", state.statusMessage)
        root.put("insufficientMaterialBountiesGiven", state.insufficientMaterialBountiesGiven)
        root.put("pendingBonusMoveCoord", state.pendingBonusMoveCoord?.notation ?: "")
        root.put("illusionistSmokeCoord", state.illusionistSmokeCoord?.notation ?: "")
        root.put("illusionistSmokeTurnsRemaining", state.illusionistSmokeTurnsRemaining)

        val barracksObj = JSONObject()
        state.barracksPool.forEach { (type, count) ->
            barracksObj.put(type.name, count)
        }
        root.put("barracksPool", barracksObj)

        val boardArr = JSONArray()
        state.board.forEach { (coord, piece) ->
            boardArr.put(JSONObject().apply {
                put("coord", coord.notation)
                put("piece", pieceToJson(piece))
            })
        }
        root.put("board", boardArr)

        root.put("capturedWhitePieces", JSONArray().apply {
            state.capturedWhitePieces.forEach { put(pieceToJson(it)) }
        })
        root.put("capturedBlackPieces", JSONArray().apply {
            state.capturedBlackPieces.forEach { put(pieceToJson(it)) }
        })

        root.put("condemnedPieceIds", JSONArray(state.condemnedPieceIds.toList()))

        val condemnedTimersObj = JSONObject()
        state.condemnedTimers.forEach { (k, v) -> condemnedTimersObj.put(k, v) }
        root.put("condemnedTimers", condemnedTimersObj)

        val inquisitorTimersObj = JSONObject()
        state.inquisitorCooldownTimers.forEach { (k, v) -> inquisitorTimersObj.put(k, v) }
        root.put("inquisitorCooldownTimers", inquisitorTimersObj)

        root.put("condemnedInquisitorCoords", JSONArray(state.condemnedInquisitorCoords.map { it.notation }))

        val posHistObj = JSONObject()
        state.positionHistory.entries.toList().takeLast(60).forEach { (k, v) ->
            posHistObj.put(k, v)
        }
        root.put("positionHistory", posHistObj)

        root.put("moveHistory", JSONArray().apply {
            state.moveHistory.forEach { put(moveToJson(it)) }
        })

        root.put("gameLogs", JSONArray().apply {
            state.gameLogs.takeLast(50).forEach { entry ->
                put(JSONObject().apply {
                    put("id", entry.id)
                    put("moveNumber", entry.moveNumber)
                    put("faction", entry.faction.name)
                    put("eventType", entry.eventType.name)
                    put("notation", entry.notation)
                    put("description", entry.description)
                    put("timestamp", entry.timestamp)
                })
            }
        })

        return root.toString()
    }

    fun fromJsonString(json: String): GameState? {
        return try {
            val root = JSONObject(json)
            val activeFaction = Faction.valueOf(root.getString("activeFaction"))
            val whiteSeals = root.optInt("whiteSeals", 5)
            val blackSeals = root.optInt("blackSeals", 5)
            val isTournamentMimicMode = root.optBoolean("isTournamentMimicMode", true)
            val halfMoveClock = root.optInt("halfMoveClock", 0)
            val lowMomentumHalfMoveClock = root.optInt("lowMomentumHalfMoveClock", 0)
            val fullMoveCount = root.optInt("fullMoveCount", 1)
            val status = GameStatus.valueOf(root.optString("status", GameStatus.IN_PROGRESS.name))
            val winnerStr = root.optString("winner", "")
            val winner = if (winnerStr.isNotBlank()) Faction.valueOf(winnerStr) else null
            val statusMessage = root.optString("statusMessage", "${activeFaction.displayName}'s turn.")
            val bounties = root.optInt("insufficientMaterialBountiesGiven", 0)
            val bonusCoord = root.optString("pendingBonusMoveCoord", "").let {
                if (it.isNotBlank()) Coordinate.fromNotation(it) else null
            }
            val smokeCoord = root.optString("illusionistSmokeCoord", "").let {
                if (it.isNotBlank()) Coordinate.fromNotation(it) else null
            }
            val smokeTurns = root.optInt("illusionistSmokeTurnsRemaining", 0)

            val barracksPool = mutableMapOf<PieceType, Int>()
            val barracksObj = root.optJSONObject("barracksPool")
            if (barracksObj != null) {
                val keys = barracksObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val type = PieceType.entries.find { it.name == key }
                    if (type != null) barracksPool[type] = barracksObj.optInt(key, 0)
                }
            }

            val board = mutableMapOf<Coordinate, Piece>()
            val boardArr = root.optJSONArray("board")
            if (boardArr != null) {
                for (i in 0 until boardArr.length()) {
                    val item = boardArr.getJSONObject(i)
                    val coord = Coordinate.fromNotation(item.getString("coord"))
                    val piece = jsonToPiece(item.getJSONObject("piece"))
                    if (coord != null) {
                        board[coord] = piece
                    }
                }
            }

            val capturedWhite = mutableListOf<Piece>()
            val cwArr = root.optJSONArray("capturedWhitePieces")
            if (cwArr != null) {
                for (i in 0 until cwArr.length()) {
                    capturedWhite.add(jsonToPiece(cwArr.getJSONObject(i)))
                }
            }

            val capturedBlack = mutableListOf<Piece>()
            val cbArr = root.optJSONArray("capturedBlackPieces")
            if (cbArr != null) {
                for (i in 0 until cbArr.length()) {
                    capturedBlack.add(jsonToPiece(cbArr.getJSONObject(i)))
                }
            }

            val condemnedIds = mutableSetOf<String>()
            val cArr = root.optJSONArray("condemnedPieceIds")
            if (cArr != null) {
                for (i in 0 until cArr.length()) condemnedIds.add(cArr.getString(i))
            }

            val condemnedTimers = mutableMapOf<String, Int>()
            val ctObj = root.optJSONObject("condemnedTimers")
            if (ctObj != null) {
                val keys = ctObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    condemnedTimers[k] = ctObj.getInt(k)
                }
            }

            val inquisitorTimers = mutableMapOf<String, Int>()
            val itObj = root.optJSONObject("inquisitorCooldownTimers")
            if (itObj != null) {
                val keys = itObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    inquisitorTimers[k] = itObj.getInt(k)
                }
            }

            val condemnedInqCoords = mutableSetOf<Coordinate>()
            val ciArr = root.optJSONArray("condemnedInquisitorCoords")
            if (ciArr != null) {
                for (i in 0 until ciArr.length()) {
                    Coordinate.fromNotation(ciArr.getString(i))?.let { condemnedInqCoords.add(it) }
                }
            }

            val posHist = mutableMapOf<String, Int>()
            val phObj = root.optJSONObject("positionHistory")
            if (phObj != null) {
                val keys = phObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    posHist[k] = phObj.getInt(k)
                }
            }

            val moves = mutableListOf<Move>()
            val movesArr = root.optJSONArray("moveHistory")
            if (movesArr != null) {
                for (i in 0 until movesArr.length()) {
                    jsonToMove(movesArr.getJSONObject(i))?.let { moves.add(it) }
                }
            }

            val logs = mutableListOf<GameLogEntry>()
            val logsArr = root.optJSONArray("gameLogs")
            if (logsArr != null) {
                for (i in 0 until logsArr.length()) {
                    val obj = logsArr.getJSONObject(i)
                    logs.add(
                        GameLogEntry(
                            id = obj.optString("id"),
                            moveNumber = obj.optInt("moveNumber", 1),
                            faction = Faction.valueOf(obj.optString("faction", Faction.WHITE.name)),
                            eventType = GameLogEventType.valueOf(obj.optString("eventType", GameLogEventType.MOVE.name)),
                            notation = obj.optString("notation", ""),
                            description = obj.optString("description", ""),
                            timestamp = obj.optLong("timestamp", 0L)
                        )
                    )
                }
            }

            GameState(
                board = board,
                activeFaction = activeFaction,
                whiteSeals = whiteSeals,
                blackSeals = blackSeals,
                barracksPool = barracksPool,
                capturedWhitePieces = capturedWhite,
                capturedBlackPieces = capturedBlack,
                condemnedPieceIds = condemnedIds,
                condemnedTimers = condemnedTimers,
                inquisitorCooldownTimers = inquisitorTimers,
                condemnedInquisitorCoords = condemnedInqCoords,
                pendingBonusMoveCoord = bonusCoord,
                illusionistSmokeCoord = smokeCoord,
                illusionistSmokeTurnsRemaining = smokeTurns,
                isTournamentMimicMode = isTournamentMimicMode,
                moveHistory = moves,
                halfMoveClock = halfMoveClock,
                lowMomentumHalfMoveClock = lowMomentumHalfMoveClock,
                fullMoveCount = fullMoveCount,
                positionHistory = posHist,
                status = status,
                winner = winner,
                statusMessage = statusMessage,
                insufficientMaterialBountiesGiven = bounties,
                gameLogs = logs
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun pieceToJson(piece: Piece): JSONObject = JSONObject().apply {
        put("id", piece.id)
        put("type", piece.type.name)
        put("faction", piece.faction.name)
        put("isPromoted", piece.isPromoted)
        put("isCondemned", piece.isCondemned)
        put("transformedType", piece.transformedType?.name ?: "")
        put("stationaryTurnsRemaining", piece.stationaryTurnsRemaining)
    }

    private fun jsonToPiece(obj: JSONObject): Piece {
        val tName = obj.optString("transformedType", "")
        val transformed = if (tName.isNotBlank()) PieceType.entries.find { it.name == tName } else null
        return Piece(
            id = obj.getString("id"),
            type = PieceType.valueOf(obj.getString("type")),
            faction = Faction.valueOf(obj.getString("faction")),
            isPromoted = obj.optBoolean("isPromoted", false),
            isCondemned = obj.optBoolean("isCondemned", false),
            transformedType = transformed,
            stationaryTurnsRemaining = obj.optInt("stationaryTurnsRemaining", 0)
        )
    }

    private fun moveToJson(move: Move): JSONObject = JSONObject().apply {
        put("isCheck", move.isCheck)
        put("isCheckmate", move.isCheckmate)
        when (move) {
            is Move.StandardMove -> {
                put("kind", "StandardMove")
                put("from", move.from.notation)
                put("to", move.to.notation)
                put("piece", pieceToJson(move.piece))
                put("isPromotion", move.isPromotion)
            }
            is Move.CaptureMove -> {
                put("kind", "CaptureMove")
                put("from", move.from.notation)
                put("to", move.to.notation)
                put("piece", pieceToJson(move.piece))
                put("capturedPiece", pieceToJson(move.capturedPiece))
                put("isPromotion", move.isPromotion)
            }
            is Move.DropMove -> {
                put("kind", "DropMove")
                put("to", move.to.notation)
                put("pieceType", move.pieceType.name)
                put("faction", move.faction.name)
            }
            is Move.IllusionistSwap -> {
                put("kind", "IllusionistSwap")
                put("from", move.from.notation)
                put("targetCoord", move.targetCoord.notation)
                put("illusionistPiece", pieceToJson(move.illusionistPiece))
                put("targetPiece", pieceToJson(move.targetPiece))
            }
            is Move.RangerVolley -> {
                put("kind", "RangerVolley")
                put("rangerCoord", move.rangerCoord.notation)
                put("targetCoord", move.targetCoord.notation)
                put("rangerPiece", pieceToJson(move.rangerPiece))
                put("capturedPiece", pieceToJson(move.capturedPiece))
            }
            is Move.ZealotBloodlust -> {
                put("kind", "ZealotBloodlust")
                put("from", move.from.notation)
                put("captureCoord", move.captureCoord.notation)
                put("bonusCoord", move.bonusCoord.notation)
                put("zealotPiece", pieceToJson(move.zealotPiece))
                put("capturedPiece", pieceToJson(move.capturedPiece))
                move.bonusVictim?.let { put("bonusVictim", pieceToJson(it)) }
            }
            is Move.GolemPush -> {
                put("kind", "GolemPush")
                put("from", move.from.notation)
                put("enemyCoord", move.enemyCoord.notation)
                put("pushedCoord", move.pushedCoord?.notation ?: "")
                put("golemPiece", pieceToJson(move.golemPiece))
                put("pushedPiece", pieceToJson(move.pushedPiece))
                put("isCrushCapture", move.isCrushCapture)
            }
            is Move.DervishCleave -> {
                put("kind", "DervishCleave")
                put("from", move.from.notation)
                put("to", move.to.notation)
                put("dervishPiece", pieceToJson(move.dervishPiece))
                put("cleavedPieces", JSONArray().apply {
                    move.cleavedPieces.forEach { (c, p) ->
                        put(JSONObject().apply {
                            put("coord", c.notation)
                            put("piece", pieceToJson(p))
                        })
                    }
                })
            }
            is Move.NecromancerRaise -> {
                put("kind", "NecromancerRaise")
                put("necromancerCoord", move.necromancerCoord.notation)
                put("spawnCoord", move.spawnCoord.notation)
                put("necromancerPiece", pieceToJson(move.necromancerPiece))
                put("spawnedPiece", pieceToJson(move.spawnedPiece))
            }
            is Move.DragoonImpale -> {
                put("kind", "DragoonImpale")
                put("from", move.from.notation)
                put("landingCoord", move.landingCoord.notation)
                put("dragoonPiece", pieceToJson(move.dragoonPiece))
                put("impaledPieces", JSONArray().apply {
                    move.impaledPieces.forEach { (c, p) ->
                        put(JSONObject().apply {
                            put("coord", c.notation)
                            put("piece", pieceToJson(p))
                        })
                    }
                })
            }
            is Move.AlmightyTransform -> {
                put("kind", "AlmightyTransform")
                put("coord", move.coord.notation)
                put("almightyPiece", pieceToJson(move.almightyPiece))
                put("targetType", move.targetType?.name ?: "")
            }
            is Move.PassBonusMove -> {
                put("kind", "PassBonusMove")
                put("coord", move.coord.notation)
                put("faction", move.faction.name)
            }
        }
    }

    private fun jsonToMove(obj: JSONObject): Move? {
        val isCheck = obj.optBoolean("isCheck", false)
        val isCheckmate = obj.optBoolean("isCheckmate", false)
        return when (obj.optString("kind")) {
            "StandardMove" -> Move.StandardMove(
                from = Coordinate.fromNotation(obj.getString("from")) ?: return null,
                to = Coordinate.fromNotation(obj.getString("to")) ?: return null,
                piece = jsonToPiece(obj.getJSONObject("piece")),
                isPromotion = obj.optBoolean("isPromotion", false),
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            "CaptureMove" -> Move.CaptureMove(
                from = Coordinate.fromNotation(obj.getString("from")) ?: return null,
                to = Coordinate.fromNotation(obj.getString("to")) ?: return null,
                piece = jsonToPiece(obj.getJSONObject("piece")),
                capturedPiece = jsonToPiece(obj.getJSONObject("capturedPiece")),
                isPromotion = obj.optBoolean("isPromotion", false),
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            "DropMove" -> Move.DropMove(
                to = Coordinate.fromNotation(obj.getString("to")) ?: return null,
                pieceType = PieceType.valueOf(obj.getString("pieceType")),
                faction = Faction.valueOf(obj.getString("faction")),
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            "IllusionistSwap" -> Move.IllusionistSwap(
                from = Coordinate.fromNotation(obj.getString("from")) ?: return null,
                targetCoord = Coordinate.fromNotation(obj.getString("targetCoord")) ?: return null,
                illusionistPiece = jsonToPiece(obj.getJSONObject("illusionistPiece")),
                targetPiece = jsonToPiece(obj.getJSONObject("targetPiece")),
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            "RangerVolley" -> Move.RangerVolley(
                rangerCoord = Coordinate.fromNotation(obj.getString("rangerCoord")) ?: return null,
                targetCoord = Coordinate.fromNotation(obj.getString("targetCoord")) ?: return null,
                rangerPiece = jsonToPiece(obj.getJSONObject("rangerPiece")),
                capturedPiece = jsonToPiece(obj.getJSONObject("capturedPiece")),
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            "ZealotBloodlust" -> Move.ZealotBloodlust(
                from = Coordinate.fromNotation(obj.getString("from")) ?: return null,
                captureCoord = Coordinate.fromNotation(obj.getString("captureCoord")) ?: return null,
                bonusCoord = Coordinate.fromNotation(obj.getString("bonusCoord")) ?: return null,
                zealotPiece = jsonToPiece(obj.getJSONObject("zealotPiece")),
                capturedPiece = jsonToPiece(obj.getJSONObject("capturedPiece")),
                bonusVictim = obj.optJSONObject("bonusVictim")?.let { jsonToPiece(it) },
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            "GolemPush" -> Move.GolemPush(
                from = Coordinate.fromNotation(obj.getString("from")) ?: return null,
                enemyCoord = Coordinate.fromNotation(obj.getString("enemyCoord")) ?: return null,
                pushedCoord = obj.optString("pushedCoord", "").let { if (it.isNotBlank()) Coordinate.fromNotation(it) else null },
                golemPiece = jsonToPiece(obj.getJSONObject("golemPiece")),
                pushedPiece = jsonToPiece(obj.getJSONObject("pushedPiece")),
                isCrushCapture = obj.optBoolean("isCrushCapture", false),
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            "DervishCleave" -> {
                val list = mutableListOf<Pair<Coordinate, Piece>>()
                val arr = obj.optJSONArray("cleavedPieces")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val el = arr.getJSONObject(i)
                        val c = Coordinate.fromNotation(el.getString("coord")) ?: continue
                        list.add(c to jsonToPiece(el.getJSONObject("piece")))
                    }
                }
                Move.DervishCleave(
                    from = Coordinate.fromNotation(obj.getString("from")) ?: return null,
                    to = Coordinate.fromNotation(obj.getString("to")) ?: return null,
                    dervishPiece = jsonToPiece(obj.getJSONObject("dervishPiece")),
                    cleavedPieces = list,
                    isCheck = isCheck,
                    isCheckmate = isCheckmate
                )
            }
            "NecromancerRaise" -> Move.NecromancerRaise(
                necromancerCoord = Coordinate.fromNotation(obj.getString("necromancerCoord")) ?: return null,
                spawnCoord = Coordinate.fromNotation(obj.getString("spawnCoord")) ?: return null,
                necromancerPiece = jsonToPiece(obj.getJSONObject("necromancerPiece")),
                spawnedPiece = jsonToPiece(obj.getJSONObject("spawnedPiece")),
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            "DragoonImpale" -> {
                val list = mutableListOf<Pair<Coordinate, Piece>>()
                val arr = obj.optJSONArray("impaledPieces")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val el = arr.getJSONObject(i)
                        val c = Coordinate.fromNotation(el.getString("coord")) ?: continue
                        list.add(c to jsonToPiece(el.getJSONObject("piece")))
                    }
                }
                Move.DragoonImpale(
                    from = Coordinate.fromNotation(obj.getString("from")) ?: return null,
                    landingCoord = Coordinate.fromNotation(obj.getString("landingCoord")) ?: return null,
                    dragoonPiece = jsonToPiece(obj.getJSONObject("dragoonPiece")),
                    impaledPieces = list,
                    isCheck = isCheck,
                    isCheckmate = isCheckmate
                )
            }
            "AlmightyTransform" -> {
                val targetName = obj.optString("targetType", "")
                val targetType = if (targetName.isNotBlank()) PieceType.entries.find { it.name == targetName } else null
                Move.AlmightyTransform(
                    coord = Coordinate.fromNotation(obj.getString("coord")) ?: return null,
                    almightyPiece = jsonToPiece(obj.getJSONObject("almightyPiece")),
                    targetType = targetType,
                    isCheck = isCheck,
                    isCheckmate = isCheckmate
                )
            }
            "PassBonusMove" -> Move.PassBonusMove(
                coord = Coordinate.fromNotation(obj.getString("coord")) ?: return null,
                faction = Faction.valueOf(obj.getString("faction")),
                isCheck = isCheck,
                isCheckmate = isCheckmate
            )
            else -> null
        }
    }
}
