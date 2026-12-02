package de.darkatra.bfme2.map.scripting

import de.darkatra.bfme2.PublicApi
import io.goodforgod.graalvm.hint.annotation.ReflectionHint

@ReflectionHint(ReflectionHint.AccessType.ALL_DECLARED_CONSTRUCTORS, ReflectionHint.AccessType.ALL_DECLARED_METHODS)
class Statements<T : Statement> : ArrayList<T>() {

    @PublicApi
    val actions: List<Action>
        get() = filterIsInstance<Action>()

    @PublicApi
    val falseActions: List<ActionFalse>
        get() = filterIsInstance<ActionFalse>()

    @PublicApi
    val conditions: List<Condition>
        get() = filterIsInstance<Condition>()

    @PublicApi
    val orConditions: List<OrCondition>
        get() = filterIsInstance<OrCondition>()
}
