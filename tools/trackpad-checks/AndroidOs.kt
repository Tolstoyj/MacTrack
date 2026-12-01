package android.os

class Looper {
    companion object {
        fun getMainLooper() = Looper()
    }
}

class Handler(looper: Looper) {
    fun postDelayed(action: Runnable, delay: Long): Boolean {
        pending[action] = now + delay
        return true
    }

    fun removeCallbacks(action: Runnable) {
        pending.remove(action)
    }

    companion object {
        private var now = 0L
        private val pending = linkedMapOf<Runnable, Long>()

        fun advance(ms: Long) {
            now += ms
            pending
                .filterValues { it <= now }
                .keys
                .toList()
                .forEach {
                    pending.remove(it)
                    it.run()
                }
        }

        fun clear() {
            pending.clear()
            now = 0
        }
    }
}
