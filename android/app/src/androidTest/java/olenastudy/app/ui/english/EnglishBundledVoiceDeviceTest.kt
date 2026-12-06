package olenastudy.app.ui.english

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import olenastudy.app.data.english.SherpaSpeechEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** O modelo que vem dentro do app carrega do AssetManager do aparelho real, sem rede e sem download. */
@RunWith(AndroidJUnit4::class)
class EnglishBundledVoiceDeviceTest {
    @Test fun theBundledModelLoadsFromAssetsAndSilenceTranscribesToNothing() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val engine = SherpaSpeechEngine(context)
        assertTrue("este aparelho precisa ser arm64 ou x86_64", engine.supported)
        val started = System.nanoTime()
        assertTrue(engine.load())
        val ms = (System.nanoTime() - started) / 1_000_000
        Log.i("BundledVoice", "load=$ms ms nativeHeap=${android.os.Debug.getNativeHeapAllocatedSize() / 1_000_000} MB")
        assertTrue(engine.loaded)
        assertEquals("", engine.finish())
        engine.release()
    }
}
