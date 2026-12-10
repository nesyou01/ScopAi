package dev.nesyou.scopai.data.models.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ModelDownloadFilesTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun concurrentFinalizersAllRecognizeTheSameCompletedFile() {
        val executor = Executors.newFixedThreadPool(8)
        try {
            repeat(100) { attempt ->
                val files = ModelDownloadFiles(temporary.root)
                val token = "attempt-$attempt"
                files.destination("model", token).writeBytes(byteArrayOf(1, 2, 3, 4))
                val ready = CountDownLatch(8)
                val start = CountDownLatch(1)
                val completions = List(8) {
                    executor.submit<java.io.File?> {
                        val concurrentFiles = ModelDownloadFiles(temporary.root)
                        ready.countDown()
                        check(start.await(5, TimeUnit.SECONDS))
                        concurrentFiles.complete("model", token, 4)
                    }
                }
                assertTrue(ready.await(5, TimeUnit.SECONDS))
                start.countDown()
                val expected = files.completedDestination("model", token)
                completions.forEach { assertEquals(expected, it.get(5, TimeUnit.SECONDS)) }
                assertTrue(files.isCompletedValid("model", token, 4))
            }
        } finally {
            executor.shutdownNow()
        }
    }
}
