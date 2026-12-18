package app.aloyplan.content

import app.aloyplan.data.RowType
import app.aloyplan.rules.ExerciseId

data class ExerciseText(val steps: List<String>, val easier: String, val harderLater: String, val notes: List<String>)

/** Texts copied from aloy-calisthenics-plan.md. Nothing here is written for the app alone. */
object PlanContent {
    val warmUp: List<String> = listOf(
        "Walk on the spot.",
        "Move shoulders and wrists.",
        "Five easy stand-ups.",
        "Three easy wall push-ups.",
    )

    const val warmUpNote = "Three to four minutes in total."

    const val stopNote =
        "Stabbing pain, joint pain, dizziness or feeling unwell: stop the exercise. " +
            "Persistent complaints need to be checked."

    private val chairSquat = ExerciseText(
        steps = listOf(
            "Put a firm, non-slip chair without wheels against a wall.",
            "Sit so both feet are flat on the floor, about hip-width apart.",
            "Lean the upper body slightly forward and stand up over the feet.",
            "Sit back down with control. The knees move roughly in the direction of the toes.",
            "Use the hands for light support if needed.",
        ),
        easier = "Support with the hands.",
        harderLater = "Without hands, then free squats. Extra weight only with safe technique.",
        notes = emptyList(),
    )

    private val wallPushUp = ExerciseText(
        steps = listOf(
            "Stand at a little distance from a wall.",
            "Place the hands at about chest height, shoulder-width apart.",
            "Keep belly and glutes lightly tensed so the body tips towards the wall as one unit.",
            "Bend the elbows diagonally backwards, bring the upper body towards the wall, push back.",
        ),
        easier = "Stand closer to the wall.",
        harderLater = "Push-ups on a fixed high counter, then step by step on a lower surface. " +
            "The surface must reliably carry your weight.",
        notes = emptyList(),
    )

    private val rowBand = ExerciseText(
        steps = listOf(
            "Stand with both feet on the middle of the band and hold the ends or handles.",
            "Bend the knees a little and push the hips back so the upper body leans forward.",
            "Keep the back in a comfortable, stable position.",
            "Pull the elbows back along the body, return the hands with control.",
        ),
        easier = "Less resistance or less weight.",
        harderLater = "A small increase in resistance with the upper body just as still.",
        notes = listOf(
            "Use an intact band that is long enough, and respect its stretch limit.",
            "A short mini band is not suitable.",
            "The band must sit securely under the soles of the shoes.",
        ),
    )

    private val rowDumbbell = ExerciseText(
        steps = listOf(
            "Stand stable, bend the knees slightly, lean the upper body forward from the hips.",
            "Let the light dumbbell hang below the shoulder.",
            "Pull the elbow back without rotating the upper body.",
            "Lower the dumbbell with control. Switch sides after the set.",
        ),
        easier = "Less resistance or less weight.",
        harderLater = "A small increase in resistance with the upper body just as still.",
        notes = listOf("The number of reps is per side."),
    )

    private val gluteBridge = ExerciseText(
        steps = listOf(
            "Lie on the back, feet hip-width apart on the floor, knees bent.",
            "Tense the glutes and lift the pelvis.",
            "Stop when thighs and upper body form roughly one line.",
            "Hold briefly, lower with control. Do not force height through a strong arch in the lower back.",
        ),
        easier = "Lift the pelvis less.",
        harderLater = "Hold a little longer at the top, then a harder variant.",
        notes = emptyList(),
    )

    private val deadBug = ExerciseText(
        steps = listOf(
            "Lie on the back. Lift the legs with hips and knees bent at about a right angle.",
            "The arms point up and stay there for now.",
            "Lower one heel a little towards the floor, bring it back, alternate.",
            "Move the leg only as far as the pelvis stays still and the lower back does not clearly lift off the floor.",
            "Keep breathing and switch sides.",
        ),
        easier = "Shorten the movement. If lifting both legs is too hard: both feet on the floor, " +
            "lift one foot briefly in turn.",
        harderLater = "Move the opposite arm back at the same time, as in the full dead bug.",
        notes = listOf("The number of reps is per side."),
    )

    val oneLegStand = ExerciseText(
        steps = listOf(
            "Stand next to a wall or a fixed counter, hand within reach.",
            "Lift one foot a little and keep the pelvis as still as possible.",
            "The standing leg stays slightly soft, not locked.",
            "Put the foot down as soon as the stance gets uncontrolled.",
        ),
        easier = "Fingertips on the fixed hold, or only 5–10 s at first.",
        harderLater = "Less support, gradually up to 30 s. Train on the floor.",
        notes = emptyList(),
    )

    fun exercise(id: ExerciseId, rowType: RowType?): ExerciseText = when (id) {
        ExerciseId.CHAIR_SQUAT -> chairSquat
        ExerciseId.WALL_PUSH_UP -> wallPushUp
        ExerciseId.ROW -> if (rowType == RowType.DUMBBELL) rowDumbbell else rowBand
        ExerciseId.GLUTE_BRIDGE -> gluteBridge
        ExerciseId.DEAD_BUG -> deadBug
    }

    val planSections: List<Pair<String, List<String>>> = listOf(
        "Starting point and goal" to listOf(
            "I start without real strength training experience.",
            "I get exhausted easily. The start is short and possible at home for that reason.",
            "Everyday and sensory load exhaust me. That does not mean sport has the same effect. " +
                "What counts is how I actually react.",
            "\"Like Aloy\" means: getting stronger, controlling my own body, balancing safely, " +
                "covering longer distances; later climbing, hanging, running.",
            "These eight weeks build the base only.",
            "No specific look and no fixed rate of progress can be promised.",
        ),
        "Weekly rhythm" to listOf(
            "Two full-body sessions a week, at least 48 hours apart.",
            "Two to three walks on other days, 15–20 min each, if well tolerated.",
            "Walks I already do count. I do not add them on top.",
            "If 15–20 min is too much on a day, 10–15 min is still a full walk.",
            "Missed sessions are not made up with double sessions.",
        ),
        "Load rule" to listOf(
            "I end a set while I could still do about two to three clean reps.",
            "The last reps may be work. The movement stays controlled.",
            "This reserve comes before every number in this plan.",
            "Middle of the range not reachable with reserve: stay at the lower end.",
            "Lower end not reachable: easier variant, less resistance, or a smaller comfortable range of motion.",
        ),
        "Progression rule" to listOf(
            "The weeks are orientation windows. I repeat a phase when I need more time.",
            "Raise an exercise by one rep per set first, as long as the reserve stays.",
            "When both sets go well at the upper end twice, make only that exercise a little harder.",
            "Start the harder variant at the lower end of the range again.",
            "Do not raise reps, resistance, number of sets and walking time at the same time.",
            "In the week a second set is added, the reps of that exercise stay the same.",
        ),
        "When sleep or energy are poor" to listOf(
            "Ordinarily tired, otherwise fine: stay at one set or pick an easier variant.",
            "Very exhausted or ill: skip the session. Continue later with the previous volume.",
            "Unusual clear crash on the same or the next day: reduce the load, do not progress further.",
            "Crashes that repeat or last: get medical advice. Do not try to train through them.",
            "Light muscle soreness can happen. It is not a training goal.",
            "Stabbing pain, joint pain, dizziness or feeling unwell: stop the exercise.",
        ),
        "Further path" to listOf(
            "Stepping up and handling terrain: low step-ups on a fixed step with a handrail, then longer hikes.",
            "Climbing and hanging: intro session at a climbing or bouldering gym. Supported hanging on a suitable bar.",
            "Pushing the body up: incline push-ups, later floor push-ups.",
            "Running: a gentle walk-run start once brisk walking is well tolerated.",
            "Jumping and landing safely: small low landing drills with instruction.",
            "Moving safely outdoors: step by step more varied terrain.",
            "None of these is an automatic duty from week nine. After week eight I pick one additional skill first.",
        ),
        "Progress without a max test" to listOf(
            "Compare under the same conditions: same chair height, same push-up surface, same band or weight.",
            "More controlled reps with similar reserve?",
            "Same walking route easier?",
            "Less support needed when balancing?",
            "Training fits regularly into the rest of my life?",
            "Single target numbers are not a pass mark.",
        ),
        "Sources" to listOf(
            "American College of Sports Medicine, 2026: Updated Resistance Training Guidelines",
            "World Health Organization: Physical activity",
            "WHO Guidelines, 2020: Recommendations, NCBI Bookshelf",
            "NHS: Strength exercises; Strength and Flex: How-to videos; Balance exercises",
            "Mayo Clinic: row with band, row with dumbbell",
            "Hybrid Calisthenics: Incline Pushups, Glute Bridges",
            "Hinge Health: How to do a dead bug",
            "NHS: The vegan diet",
        ),
    )
}
