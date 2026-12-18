package app.aloyplan.rules

data class RepRange(val min: Int, val max: Int)

data class ExerciseSpec(
    val id: ExerciseId,
    val name: String,
    val range: RepRange,
    val startTarget: Int,
    val ladder: List<String>,
    val startRung: Int,
    val perSide: Boolean,
)

/** The fixed numbers of the training plan. Source: aloy-calisthenics-plan.md. */
object Plan {
    const val SECOND_SET_FROM_DAY = 8
    const val SECOND_BATCH_GAP_DAYS = 7
    const val FIRST_BATCH_SIZE = 3
    const val BALANCE_START = 15
    const val BALANCE_STEP = 5
    const val BALANCE_MAX = 30
    const val WALK_START = 15
    const val WALK_STEP = 5

    val exercises: List<ExerciseSpec> = listOf(
        ExerciseSpec(
            ExerciseId.CHAIR_SQUAT, "Chair squat", RepRange(6, 10), 8,
            listOf("with hands if needed", "without hands", "free squat"), 0, false,
        ),
        ExerciseSpec(
            ExerciseId.WALL_PUSH_UP, "Wall push-up", RepRange(6, 10), 8,
            listOf("at the wall", "high fixed counter", "lower surface"), 0, false,
        ),
        ExerciseSpec(ExerciseId.ROW, "Row", RepRange(8, 12), 10, listOf("standard"), 0, false),
        ExerciseSpec(ExerciseId.GLUTE_BRIDGE, "Glute bridge", RepRange(8, 12), 10, listOf("standard"), 0, false),
        ExerciseSpec(
            ExerciseId.DEAD_BUG, "Simplified dead bug", RepRange(4, 6), 5,
            listOf("feet on floor", "lower heels", "with opposite arm"), 1, true,
        ),
    )

    private val byId = exercises.associateBy { it.id }

    fun spec(id: ExerciseId): ExerciseSpec = byId.getValue(id)

    fun label(id: ExerciseId, rung: Int, rungLabel: String?): String =
        rungLabel ?: spec(id).ladder.getOrNull(rung) ?: "custom"

    fun label(state: ExerciseState): String = label(state.id, state.rung, state.rungLabel)

    fun initialState(): PlanState = PlanState(
        exercises.associate { it.id to ExerciseState(it.id, it.startRung, null, 1, it.startTarget) },
        BALANCE_START,
        WALK_START,
    )
}
