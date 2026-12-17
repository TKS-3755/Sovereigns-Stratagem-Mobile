package com.example

import com.example.engine.RulesEngine
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class GameLogTest {

    @Test
    fun `moves generate structured game logs with accurate events and notations`() {
        val state = GameState.createInitial()

        // Make an initial move: White Pikeman at e3 (4,2) moves to e4 (4,3)
        val from = Coordinate(4, 2)
        val to = Coordinate(4, 3)
        val piece = state.board[from]!!
        val move = Move.StandardMove(from = from, to = to, piece = piece)

        val nextState = RulesEngine.applyMove(state, move)

        assertEquals(1, nextState.gameLogs.size)
        val log = nextState.gameLogs.first()
        assertEquals(1, log.moveNumber)
        assertEquals(Faction.WHITE, log.faction)
        assertEquals(GameLogEventType.MOVE, log.eventType)
        assertEquals("Fe4", log.notation)
        assertTrue(log.description.contains("moved from e3 to e4"))
    }

    @Test
    fun `capture moves log capture event with promoted info`() {
        // Set up White Pikeman at (10, 19) (k20) about to move to back rank (10, 20) (k21) to capture and promote
        val whitePikeman = Piece("wp1", PieceType.PIKEMAN, Faction.WHITE)
        val blackSentinel = Piece("bs1", PieceType.SENTINEL, Faction.BLACK)
        val testBoard = mapOf(
            Coordinate(10, 19) to whitePikeman,
            Coordinate(10, 20) to blackSentinel,
            Coordinate(10, 0) to Piece("ws", PieceType.SOVEREIGN, Faction.WHITE),
            Coordinate(8, 20) to Piece("bs", PieceType.SOVEREIGN, Faction.BLACK)
        )
        val state = GameState(
            board = testBoard,
            activeFaction = Faction.WHITE,
            barracksPool = mapOf(
                PieceType.CAVALRY to 4,
                PieceType.ARTILLERY to 4,
                PieceType.RANGER to 4,
                PieceType.COMMANDER to 4
            )
        )

        val captureMove = Move.CaptureMove(
            from = Coordinate(10, 19),
            to = Coordinate(10, 20),
            piece = whitePikeman,
            capturedPiece = blackSentinel,
            isPromotion = true
        )

        val nextState = RulesEngine.applyMove(state, captureMove)
        val lastLog = nextState.gameLogs.last()

        assertEquals(GameLogEventType.CAPTURE, lastLog.eventType)
        assertTrue(lastLog.description.contains("captured Sentinel"))
        assertTrue(lastLog.description.contains("Promoted to Veteran"))
    }
}
