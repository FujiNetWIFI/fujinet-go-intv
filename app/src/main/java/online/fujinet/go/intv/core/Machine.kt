package online.fujinet.go.intv.core

/** intvsession.h's numbers. */
object Machine {
    const val WIDTH = 160
    const val HEIGHT = 200
    /** The picture's width over its height, as a television shows it. */
    const val RATIO = 4f / 3f

    /** The left controller, the right one, and the ECS's two. */
    const val SIDES = 4
    val PLAYERS = listOf("Left: player 1", "Right: player 2", "ECS left: player 3", "ECS right: player 4")

    // a controller's keys; 0 to 9 are themselves
    const val CLEAR = 10
    const val ENTER = 11
    const val TOP = 12
    const val LOWER_LEFT = 13
    const val LOWER_RIGHT = 14
    const val KEYS = 15
    /** The disc's positions: 0 is right, and they go counter-clockwise. */
    const val WAYS = 16

    /** The keypad as it is printed. */
    val KEYPAD = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, CLEAR, 0, ENTER)
    fun legend(key: Int) = when (key) { CLEAR -> "clear"; ENTER -> "enter"; TOP -> "TOP"; LOWER_LEFT -> "LEFT"; LOWER_RIGHT -> "RIGHT"; else -> "$key" }

    // the targets that keys and gamepad buttons are given to
    private const val PER_SIDE = KEYS + WAYS
    const val RESET_GAME_TARGET = SIDES * PER_SIDE
    const val RESET_CONFIG_TARGET = RESET_GAME_TARGET + 1
    fun keyTarget(side: Int, key: Int) = side * PER_SIDE + key
    fun discTarget(side: Int, way: Int) = side * PER_SIDE + KEYS + way

    // system actions, as bits
    const val RESET_GAME = 1
    const val RESET_CONFIG = 2

    // the ECS and the Intellivoice
    val FITTED = listOf("Automatic", "Off", "On")
    const val AUTO = 0
    const val OFF = 1
    const val ON = 2

    // this game's overlay card
    const val CARD_AUTO = -1
    const val CARD_NONE = -2
}

/** What [Native.controls] fills in. */
class Controls {
    val v = IntArray(17)
    fun look() = apply { Native.controls(v) }

    /** What is held on a controller, a bit for each key. */
    fun keys(side: Int) = v[2 * side]
    /** Where its disc is pressed, or -1. */
    fun disc(side: Int) = v[2 * side + 1]
    fun typed(key: Int) = v[8 + key / 32] ushr (key % 32) and 1 != 0
    val running get() = v[11] != 0
    /** The running game's, however it was booted; 0 for CONFIG. */
    val crc get() = v[12]
    /** 1 up, 0 down, -1 not running. */
    val link get() = v[13]
    /** Moves when another card belongs on a controller. */
    val cards get() = v[14]
    val game get() = v[15] != 0
    val ecs get() = v[16] != 0
}
