package navcore

enum class Maneuver(val code: Int) {
    STRAIGHT(0), LEFT(1), RIGHT(2), SLIGHT_LEFT(3), SLIGHT_RIGHT(4),
    SHARP_LEFT(5), SHARP_RIGHT(6), UTURN(7), ROUNDABOUT(8), MERGE(9), ARRIVE(10);
    companion object { fun of(c: Int) = values().firstOrNull { it.code == c } ?: STRAIGHT }
}

/** Một bước chỉ đường: ngã rẽ nằm ở điểm [pointIndex] của polyline. */
data class Step(val pointIndex: Int, val maneuver: Maneuver, val street: String, val speedLimit: Int = 0)

data class Route(val points: List<LatLng>, val steps: List<Step>)

enum class Cue(val code: Int) { NONE(0), FAR(1), NEAR(2), NOW(3) }  // rung 1/2/3 nhịp

data class NavState(
    val stepIndex: Int,
    val maneuver: Maneuver,
    val street: String,
    val metersToTurn: Int,
    val segIndex: Int,
    val lateralM: Double,
    val headingDeg: Double,
    val speedKmh: Int,
    val offRoute: Boolean,
    val cue: Cue,
    val remainingM: Int,
)
