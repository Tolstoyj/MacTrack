package android.view

class MotionEvent(
    val actionMasked: Int,
    private val points: List<Pair<Float, Float>>,
    val actionIndex: Int = 0,
) {
    val pointerCount
        get() = points.size

    val x
        get() = points.first().first

    val y
        get() = points.first().second

    fun getX(index: Int) = points[index].first

    fun getY(index: Int) = points[index].second

    companion object {
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1
        const val ACTION_MOVE = 2
        const val ACTION_CANCEL = 3
        const val ACTION_POINTER_DOWN = 5
        const val ACTION_POINTER_UP = 6
    }
}
