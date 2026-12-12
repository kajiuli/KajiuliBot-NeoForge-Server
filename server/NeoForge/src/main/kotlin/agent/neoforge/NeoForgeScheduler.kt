package agent.neoforge

import agent.tools.Cancelable
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 基于服务端 tick 的调度器（NeoForge 没有 Bukkit 那套 scheduler）。
 *
 * 所有任务都在服务端主线程执行；`submit` 等价于「下一 tick 执行」。
 */
class NeoForgeScheduler {
    private class Task(
        var dueTick: Long,
        val period: Long,
        val runnable: Runnable
    ) {
        @Volatile
        var cancelled = false
    }

    private val tasks = CopyOnWriteArrayList<Task>()
    private var tick = 0L

    /** 由 ServerTickEvent.Post 驱动。 */
    fun onTick() {
        tick++
        for (task in tasks) {
            if (task.cancelled) {
                tasks.remove(task)
                continue
            }
            if (task.dueTick > tick) continue
            if (task.period > 0) {
                task.dueTick = tick + task.period
            } else {
                tasks.remove(task)
            }
            try {
                task.runnable.run()
            } catch (error: Throwable) {
                System.err.println("[KajiuliBot] 调度任务异常: ${error.message}")
            }
        }
    }

    fun submit(task: Runnable): Cancelable = submitLater(0, task)

    fun submitLater(delayTicks: Long, task: Runnable): Cancelable {
        val entry = Task(tick + delayTicks.coerceAtLeast(0), 0, task)
        tasks.add(entry)
        return cancelable(entry)
    }

    fun submitTimer(delayTicks: Long, periodTicks: Long, task: Runnable): Cancelable {
        val entry = Task(tick + delayTicks.coerceAtLeast(0), periodTicks.coerceAtLeast(1), task)
        tasks.add(entry)
        return cancelable(entry)
    }

    fun stop() {
        tasks.forEach { it.cancelled = true }
        tasks.clear()
    }

    private fun cancelable(entry: Task) = object : Cancelable {
        override fun cancel() {
            entry.cancelled = true
            tasks.remove(entry)
        }
    }
}
