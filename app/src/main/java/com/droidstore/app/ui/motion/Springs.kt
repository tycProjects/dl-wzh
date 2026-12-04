package com.droidstore.app.ui.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import kotlin.math.sqrt

/**
 * Пружины из shared/tokens.css. В токенах записано «жёсткость демпфирование»
 * (например, --dock-lead: 640 38). В Compose задаётся коэффициент демпфирования:
 * ratio = демпфирование / (2 * sqrt(жёсткость)). Так движение совпадает с исходным.
 */
object MotionSprings {
    private fun <T> fromTokens(stiffness: Float, damping: Float): AnimationSpec<T> =
        spring(dampingRatio = damping / (2f * sqrt(stiffness)), stiffness = stiffness)

    /** --spring-follow: 900 50. Держится пальцем, без перелёта. */
    fun <T> follow(): AnimationSpec<T> = fromTokens(900f, 50f)

    /** --spring-settle: 280 22. Отпустили, встаёт на место, один небольшой перелёт. */
    fun <T> settle(): AnimationSpec<T> = fromTokens(280f, 22f)

    /** --spring-soft: 260 24. Большие движения: панели, прогресс. */
    fun <T> soft(): AnimationSpec<T> = fromTokens(260f, 24f)

    /** --dock-lead: 640 38. Край, который ведёт движение. */
    fun <T> lead(): AnimationSpec<T> = fromTokens(640f, 38f)

    /** --dock-trail: 150 16. Край, который отстаёт и создаёт растяжение. */
    fun <T> trail(): AnimationSpec<T> = fromTokens(150f, 16f)

    /** --spring-pop: 520 16. Иконка или число при выборе. */
    fun <T> pop(): AnimationSpec<T> = fromTokens(520f, 16f)

    /** --spring-fade: 420 32. Прозрачность и небольшие сдвиги. */
    fun <T> fade(): AnimationSpec<T> = fromTokens(420f, 32f)

    /** --lens-follow: 180 17. Линза догоняет курсор, немного лениво, как капля. */
    fun <T> lensFollow(): AnimationSpec<T> = fromTokens(180f, 17f)

    /** Прежнее имя, оставлено для совместимости: то же, что settle. */
    fun <T> house(): AnimationSpec<T> = settle()
}
