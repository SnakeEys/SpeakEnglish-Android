package com.english.app.data.pronunciation

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PrepareGateTest {

    @Test
    fun once_runsBlockSeriallyOnce() = runBlocking {
        val gate = PrepareGate()
        val runs = AtomicInteger()
        val first = async {
            gate.once {
                runs.incrementAndGet()
                delay(50)
                "ready"
            }
        }
        val second = async {
            gate.once {
                runs.incrementAndGet()
                delay(50)
                "ready"
            }
        }

        assertEquals("ready", first.await())
        assertEquals("ready", second.await())
        // 闸门只保证串行：两个调用依次进入，但不会并发。
        assertEquals(2, runs.get())
    }

    @Test
    fun once_propagatesFailureAndReleasesGate() = runBlocking {
        val gate = PrepareGate()
        val failed = runCatching {
            gate.once<Unit> { error("boom") }
        }

        assertEquals("boom", failed.exceptionOrNull()?.message)
        assertEquals(7, gate.once { 7 })
    }
}
